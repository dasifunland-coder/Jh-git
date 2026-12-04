"""Unity 번들 사이의 참조를 풀기 위한 색인.

모바일 게임(특히 Addressables)은 리소스를 여러 번들로 나누고, 스프라이트가 다른 번들의 텍스처를 가리키는 식으로
서로 참조합니다. 번들 안의 파일 이름(CAB-xxxx)과 번들 파일 이름이 달라서 UnityPy가 혼자서는 찾지 못합니다.

UnityPy는 번들을 열 때 데이터 전체를 압축 해제하므로, 색인은 번들 머리말(디렉터리 정보)만 직접 읽어서 빠르게 만듭니다.
실제 번들은 다른 번들이 참조할 때에만 열고, 최근에 연 몇 개는 캐시에 둡니다.
"""

from __future__ import annotations

import os
import struct
from collections import OrderedDict
from pathlib import Path

from . import protocol

HEAD_SCAN = 64 * 1024


def _read_cstr(buf: bytes, pos: int) -> tuple[str, int]:
    end = buf.index(b"\0", pos)
    return buf[pos:end].decode("utf-8", "replace"), end + 1


def _engine_tuple(engine: str) -> tuple[int, ...]:
    nums = []
    for part in engine.replace("f", ".").replace("p", ".").replace("a", ".").replace("b", ".").split(".")[:3]:
        nums.append(int(part) if part.isdigit() else 0)
    return tuple(nums)


def bundle_entries(path: Path) -> list[str]:
    """UnityFS 번들 안의 파일(노드) 이름 목록. 번들이 아니거나 읽을 수 없으면 빈 목록."""
    from UnityPy.helpers.CompressionHelper import decompress_lz4, decompress_lzma

    try:
        size = path.stat().st_size
        with open(path, "rb") as f:
            head = f.read(HEAD_SCAN)
            base = head.find(b"UnityFS\0")
            if base < 0:
                return []
            pos = base + 8
            version = struct.unpack_from(">I", head, pos)[0]
            pos += 4
            _, pos = _read_cstr(head, pos)  # 5.x.x
            engine, pos = _read_cstr(head, pos)  # 2021.3.5f1
            _total, csize, usize, flags = struct.unpack_from(">qIII", head, pos)
            pos += 20
            if version >= 7 or _engine_tuple(engine) >= (2019, 4, 15):
                rel = pos - base
                pos = base + (rel + 15) // 16 * 16  # 헤더 뒤 16바이트 정렬
            if flags & 0x80:  # 블록 정보가 파일 끝에 있음
                f.seek(size - csize)
                info = f.read(csize)
            else:
                f.seek(pos)
                info = f.read(csize)
        comp = flags & 0x3F
        if comp == 0:
            data = info
        elif comp == 1:
            data = decompress_lzma(info)
        elif comp in (2, 3):
            data = decompress_lz4(info, usize)
        else:
            return []
        p = 16
        blocks = struct.unpack_from(">i", data, p)[0]
        p += 4 + blocks * 10
        nodes = struct.unpack_from(">i", data, p)[0]
        p += 4
        names = []
        for _ in range(nodes):
            p += 20  # offset(8) size(8) flags(4)
            name, p = _read_cstr(data, p)
            names.append(name)
        return names
    except Exception:
        return []  # 암호화·손상·다른 형식


class BundleIndex:
    """CAB 이름 → 번들 파일 경로 색인과, 참조된 번들을 여는 캐시."""

    def __init__(self, cache_size: int = 6):
        self.by_cab: dict[str, Path] = {}
        self.cache: OrderedDict[str, object] = OrderedDict()
        self.cache_size = cache_size
        self.attached = 0

    @staticmethod
    def simplify(name: str) -> str:
        from UnityPy.environment import simplify_name

        return simplify_name(name)

    def build(self, files: list[Path]) -> int:
        for f in files:
            for entry in bundle_entries(f):
                self.by_cab.setdefault(self.simplify(entry), f)
        return len(self.by_cab)

    def _open(self, path: Path):
        import UnityPy

        key = str(path)
        if key in self.cache:
            self.cache.move_to_end(key)
            return self.cache[key]
        env = UnityPy.load(key)
        self.cache[key] = env
        while len(self.cache) > self.cache_size:
            self.cache.popitem(last=False)
        return env

    def attach(self, env, own_path: Path) -> None:
        """env가 다른 번들의 CAB를 찾을 때 색인으로 해당 번들을 열어 연결하도록 합니다."""
        index = self
        original = env.find_file

        def find_file(name: str, is_dependency: bool = True):
            simple = index.simplify(name)
            cab = env.get_cab(simple)
            if cab is not None:
                return cab
            target = index.by_cab.get(simple)
            if target is not None and target != own_path:
                try:
                    dep = index._open(target)
                    for cab_name, item in dep.cabs.items():
                        if env.get_cab(cab_name) is None:
                            env.register_cab(cab_name, item)
                    index.attached += 1
                except Exception as e:  # 참조 번들이 깨졌거나 암호화됨
                    protocol.log(f"참조 번들을 열지 못함 ({os.path.basename(str(target))}): {e}", "warn")
                cab = env.get_cab(simple)
                if cab is not None:
                    return cab
            return original(name, is_dependency)

        env.find_file = find_file
