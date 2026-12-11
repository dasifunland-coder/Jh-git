#!/usr/bin/env python3
"""작업 목록(JSON)을 받아 Claude API로 SVG·JSON을 대량 생성한다.

  ANTHROPIC_API_KEY=... python3 tools/gen_batch.py jobs.json --budget 30 --workers 16

jobs.json 은 [{"path": 저장 경로, "prompt": ..., "max_tokens": N, "kind": "svg"|"json", "model": 모델 ID,
"need": [꼭 들어 있어야 하는 문자열...]}] 형태다. 이미 있는 파일은 건너뛰므로 다시 돌리면 이어서 한다.
누적 비용(아래 PRICE 기준)이 --budget 에 닿으면 새 요청을 멈춘다. 걸러진 응답은 _rejected/ 에 남긴다.
"""
import argparse, json, os, re, sys, threading, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor

PRICE = {"claude-opus-5-5": (4, 20), "claude-fable-5-2": (8, 40), "claude-sonnet-5-5": (2, 10)}  # 100만 토큰당 달러
BAD = re.compile(r"<script|<image|<foreignObject|href=[\"'](?!#)|\son[a-z]+\s*=\s*[\"']", re.I)
lock = threading.Lock()
state = {"cost": 0.0, "done": 0, "rejected": 0, "failed": 0}


def ask(model, prompt, max_tokens):
    body = json.dumps({"model": model, "max_tokens": max_tokens,
                       "messages": [{"role": "user", "content": prompt}]}).encode()
    for attempt in range(6):
        req = urllib.request.Request("https://api.anthropic.com/v1/messages", data=body, headers={
            "x-api-key": os.environ["ANTHROPIC_API_KEY"], "anthropic-version": "2023-06-01",
            "content-type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=600) as r:
                d = json.load(r)
            break
        except urllib.error.HTTPError as e:
            if e.code in (429, 500, 502, 503, 529) and attempt < 5:
                time.sleep(8 * (attempt + 1))
                continue
            raise
    pi, po = PRICE[model]
    with lock:
        state["cost"] += d["usage"]["input_tokens"] / 1e6 * pi + d["usage"]["output_tokens"] / 1e6 * po
    return "".join(b.get("text", "") for b in d["content"]), d.get("stop_reason")


def run(j, budget, root):
    path = j["path"]
    if os.path.exists(path):
        return
    with lock:
        if state["cost"] >= budget:
            return
    try:
        out, stop = ask(j["model"], j["prompt"], j["max_tokens"])
    except Exception as e:
        with lock:
            state["failed"] += 1
        print(f"실패 {path}: {e}", file=sys.stderr, flush=True)
        return
    why = None
    if j["kind"] == "svg":
        m = re.search(r"<svg.*</svg>", out, re.S)
        if not m:
            why = f"SVG 없음({stop})"
        elif BAD.search(m.group(0)):
            why = "금지 요소: " + BAD.search(m.group(0)).group(0)
        elif any(n not in m.group(0) for n in j.get("need", [])):
            why = "필수 그룹 없음"
        else:
            out = m.group(0)
    else:
        m = re.search(r"[\[{].*[\]}]", out, re.S)
        try:
            out = json.dumps(json.loads(m.group(0)), ensure_ascii=False, indent=1)
        except Exception:
            why = f"JSON 아님({stop})"
    if why:
        rej = os.path.join(root, "_rejected")
        os.makedirs(rej, exist_ok=True)
        open(os.path.join(rej, os.path.basename(path) + ".txt"), "w", encoding="utf-8").write(out)
        with lock:
            state["rejected"] += 1
        print(f"버림 {path}: {why}", file=sys.stderr, flush=True)
        return
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w", encoding="utf-8").write(out)
    with lock:
        state["done"] += 1
        n, c = state["done"], state["cost"]
    if n % 10 == 0:
        print(f"{n}건 완료, 누적 ${c:.2f}", flush=True)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("jobs")
    p.add_argument("--budget", type=float, required=True)
    p.add_argument("--workers", type=int, default=12)
    a = p.parse_args()
    jobs = json.load(open(a.jobs, encoding="utf-8"))
    root = os.path.dirname(os.path.abspath(a.jobs))
    todo = [j for j in jobs if not os.path.exists(j["path"])]
    print(f"전체 {len(jobs)}건 중 남은 {len(todo)}건, 상한 ${a.budget}", flush=True)
    with ThreadPoolExecutor(a.workers) as ex:
        for j in todo:
            ex.submit(run, j, a.budget, root)
    print(f"끝. 완료 {state['done']}, 버림 {state['rejected']}, 실패 {state['failed']}, 계산 비용 ${state['cost']:.2f}", flush=True)


if __name__ == "__main__":
    main()
