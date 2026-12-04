"""배포본에 넣을 오픈소스 라이선스 고지(THIRD_PARTY_NOTICES.txt)를 만듭니다.

- Python 패키지: requirements.txt에서 시작해 의존성을 따라가며, 설치된 패키지의 라이선스 파일을 그대로 옮깁니다.
- .NET 패키지: ue_helper/obj/project.assets.json(복원 결과)과 NuGet 캐시의 .nuspec에서 라이선스를 읽습니다.
- 표준 라이선스 전문(LGPL/GPL/Apache/MIT/BSD)은 licenses/ 폴더에 있습니다.

사용: python tools/collect_licenses.py [출력 파일]   (먼저 `dotnet restore ue_helper` 필요)
"""

from __future__ import annotations

import importlib.metadata as md
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LICENSE_DIR = ROOT / "licenses"
LICENSE_FILE_RE = re.compile(r"(LICEN[CS]E|COPYING|NOTICE)", re.I)
SEP = "=" * 78

# 라이선스 파일을 함께 배포하지 않는 패키지 → 표준 전문 파일
EXPRESSION_FILES = {
    "MIT": "MIT.txt", "Apache-2.0": "Apache-2.0.txt", "BSD-2-Clause": "BSD-2-Clause.txt",
    "LGPL-3.0-only": "LGPL-3.0.txt", "GPL-3.0": "GPL-3.0.txt",
}

HEADER = """Asset Extractor — 오픈소스 라이선스 고지 (Third-Party Notices)

이 프로그램은 아래 오픈소스 소프트웨어를 포함하거나 사용합니다.
각 소프트웨어의 저작권은 해당 저작권자에게 있으며, 각 라이선스 조건에 따라 배포됩니다.
표준 라이선스 전문은 함께 배포되는 licenses/ 폴더에 있습니다.

This program includes or uses the open-source software listed below.
Each component is distributed under the terms of its own license.
"""

SPECIAL = """
------------------------------------------------------------------------------
Qt for Python (PySide6, Shiboken6) / Qt — LGPL-3.0
------------------------------------------------------------------------------
이 프로그램은 Qt와 PySide6를 LGPL-3.0 조건으로 사용합니다. Qt·PySide6 라이브러리는 프로그램 폴더
(_internal/PySide6, _internal/shiboken6) 안에 별도 파일로 동적 링크되어 있으므로, 사용자는 호환되는 다른
버전으로 교체할 수 있습니다. 소스 코드: https://download.qt.io/official_releases/ ,
https://code.qt.io/cgit/pyside/pyside-setup.git/  라이선스 전문: licenses/LGPL-3.0.txt, licenses/GPL-3.0.txt

------------------------------------------------------------------------------
FMOD Engine — Firelight Technologies Pty Ltd (독점 라이선스)
------------------------------------------------------------------------------
Unity 오디오 디코딩에 fmod_toolkit 패키지가 포함한 FMOD 라이브러리를 사용합니다.
FMOD Engine © Firelight Technologies Pty Ltd. FMOD는 오픈소스가 아니며 FMOD 최종 사용자 라이선스(EULA)를
따릅니다: https://www.fmod.com/legal  배포 전에 해당 조건을 확인하세요.

------------------------------------------------------------------------------
Python — PSF License
------------------------------------------------------------------------------
이 프로그램은 Python 런타임을 포함합니다. Copyright (c) Python Software Foundation.
전문: https://docs.python.org/3/license.html

------------------------------------------------------------------------------
.NET Runtime — MIT
------------------------------------------------------------------------------
Unreal 헬퍼(ue_helper)는 .NET 런타임을 자체 포함합니다. Copyright (c) .NET Foundation and Contributors.
https://github.com/dotnet/runtime/blob/main/LICENSE.TXT
"""


def _norm(name: str) -> str:
    return re.sub(r"[-_.]+", "-", name).lower()


def python_packages() -> list[md.Distribution]:
    roots = []
    req = ROOT / "requirements.txt"
    for line in req.read_text(encoding="utf-8").splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            roots.append(re.split(r"[ ;<>=!\[(~]", line, maxsplit=1)[0])
    seen: dict[str, md.Distribution] = {}

    def visit(name: str) -> None:
        key = _norm(name)
        if key in seen:
            return
        try:
            d = md.distribution(name)
        except md.PackageNotFoundError:
            return
        seen[key] = d
        for r in d.requires or []:
            if "extra ==" in r:
                continue
            marker_ok = True
            if ";" in r:
                try:
                    from packaging.markers import Marker  # 있으면 플랫폼 조건까지 정확히 평가

                    marker_ok = Marker(r.split(";", 1)[1]).evaluate()
                except Exception:
                    marker_ok = True
            if marker_ok:
                visit(re.split(r"[ ;<>=!\[(~]", r, maxsplit=1)[0])

    for r in roots:
        visit(r)
    return sorted(seen.values(), key=lambda d: d.metadata["Name"].lower())


def python_section() -> list[str]:
    out = []
    for d in python_packages():
        meta = d.metadata
        name, version = meta["Name"], d.version
        lic = meta.get("License-Expression") or ""
        if not lic:
            raw = (meta.get("License") or "").strip()
            lic = raw.splitlines()[0] if raw and len(raw) < 200 else ""
        if not lic:
            classifiers = [c.split("::")[-1].strip() for c in meta.get_all("Classifier") or [] if c.startswith("License ::")]
            lic = ", ".join(classifiers)
        url = meta.get("Home-page") or next(
            (u.split(",", 1)[1].strip() for u in meta.get_all("Project-URL") or [] if "," in u), "")
        out += [SEP, f"{name} {version}  —  {lic or '라이선스 정보 없음'}", url, SEP]
        texts = []
        for f in d.files or []:
            if LICENSE_FILE_RE.search(Path(str(f)).name) and ".dist-info" in str(f):
                try:
                    texts.append(Path(d.locate_file(f)).read_text(encoding="utf-8", errors="replace").strip())
                except OSError:
                    pass
        if texts:
            out += texts
        elif "LGPL-3.0" in lic:
            out.append("LGPL-3.0 — 전문은 licenses/LGPL-3.0.txt 참고 (위 'Qt for Python' 항목도 참고)")
        out.append("")
    return out


def nuget_root() -> Path:
    env = os.environ.get("NUGET_PACKAGES")
    return Path(env) if env else Path.home() / ".nuget" / "packages"


def dotnet_section() -> list[str]:
    assets = ROOT / "ue_helper" / "obj" / "project.assets.json"
    if not assets.exists():
        return [SEP, ".NET 패키지 정보를 찾지 못했습니다. 먼저 `dotnet restore ue_helper`를 실행하세요.", SEP]
    libs = json.loads(assets.read_text(encoding="utf-8"))["libraries"]
    out = []
    for key, info in sorted(libs.items(), key=lambda kv: kv[0].lower()):
        if info.get("type") != "package":
            continue
        pid, ver = key.split("/", 1)
        pkg_dir = nuget_root() / info.get("path", f"{pid.lower()}/{ver}")
        nuspec = next(iter(pkg_dir.glob("*.nuspec")), None)
        lic, lic_type, url, copyright_ = "", "", "", ""
        if nuspec:
            meta = ET.parse(nuspec).getroot()
            ns = {"n": meta.tag.split("}")[0].strip("{")} if "}" in meta.tag else {}
            m = meta.find("n:metadata", ns) if ns else meta.find("metadata")

            def get(tag):
                el = m.find(f"n:{tag}", ns) if ns else m.find(tag)
                return el

            el = get("license")
            if el is not None:
                lic, lic_type = (el.text or "").strip(), el.get("type", "")
            if not lic and get("licenseUrl") is not None:
                lic, lic_type = (get("licenseUrl").text or "").strip(), "url"
            url = (get("projectUrl").text or "").strip() if get("projectUrl") is not None else ""
            copyright_ = (get("copyright").text or "").strip() if get("copyright") is not None else ""
        label = lic if lic_type != "file" else "라이선스 파일 포함"
        out += [SEP, f"{pid} {ver}  —  {label or '라이선스 정보 없음'}", url, SEP]
        if copyright_:
            out.append(copyright_)
        if lic_type == "file" and (pkg_dir / lic).exists():
            out.append((pkg_dir / lic).read_text(encoding="utf-8", errors="replace").strip())
        elif lic_type == "expression":
            files = [EXPRESSION_FILES[p] for p in re.split(r"\s+(?:OR|AND)\s+", lic) if p in EXPRESSION_FILES]
            if files:
                out.append("라이선스 전문: " + ", ".join(f"licenses/{f}" for f in files))
        elif lic_type == "url":
            out.append(f"라이선스: {lic}")
        out.append("")
    return out


def build(path: Path) -> Path:
    lines = [HEADER, SPECIAL, "", "# Python 패키지 (GUI · Unity 추출)", ""]
    lines += python_section()
    lines += ["", "# .NET 패키지 (Unreal 헬퍼)", ""]
    lines += dotnet_section()
    path.write_text("\n".join(lines).rstrip() + "\n", encoding="utf-8")
    return path


if __name__ == "__main__":
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "THIRD_PARTY_NOTICES.txt"
    print(build(target))
