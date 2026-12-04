"""테스트용 최소 Unreal .pak(v3, 비압축) 파일을 만듭니다.

실제 게임 데이터 없이 Unreal 헬퍼의 마운트/원본 파일 추출/암호화 건너뜀 경로를 확인하기 위한 것입니다.
"""

from __future__ import annotations

import hashlib
import struct
import sys
from pathlib import Path

MAGIC = 0x5A6F12E1


def fstring(s: str) -> bytes:
    b = s.encode("ascii") + b"\0"
    return struct.pack("<i", len(b)) + b


def entry(offset: int, data: bytes) -> bytes:
    return (
        struct.pack("<qqqi", offset, len(data), len(data), 0)
        + hashlib.sha1(data).digest()
        + struct.pack("<BI", 0, 0)
    )


def make_pak(path: Path, files: dict[str, bytes], encrypted_index: bool = False) -> None:
    body = bytearray()
    index_entries = []
    for name, data in files.items():
        off = len(body)
        body += entry(off, data) + data
        index_entries.append((name, entry(off, data)))
    index = bytearray(fstring("../../../TestGame/Content/"))
    index += struct.pack("<i", len(index_entries))
    for name, e in index_entries:
        index += fstring(name) + e
    if encrypted_index:
        # 임의의 키로 실제 AES-256-ECB 암호화 (키는 버림 → 헬퍼가 '암호화됨'으로 건너뛰어야 함)
        import os

        from cryptography.hazmat.primitives.ciphers import Cipher, algorithms, modes

        index += b"\0" * ((16 - len(index) % 16) % 16)
        enc = Cipher(algorithms.AES(os.urandom(32)), modes.ECB()).encryptor()
        index = bytearray(enc.update(bytes(index)) + enc.finalize())
    index_offset = len(body)
    footer = struct.pack("<BIiqq", 1 if encrypted_index else 0, MAGIC, 3, index_offset, len(index)) + hashlib.sha1(index).digest()
    path.write_bytes(bytes(body) + bytes(index) + footer)


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    png = bytes.fromhex(
        "89504e470d0a1a0a0000000d4948445200000001000000010806000000"
        "1f15c4890000000d49444154789c6360f8cf00000301010018dd8db00000000049454e44ae426082"
    )
    make_pak(out / "TestGame-WindowsNoEditor.pak", {"UI/Icon.png": png, "Movies/Intro.bk2": b"BIK2" + b"\0" * 60, "Config/x.ini": b"[a]"})
    make_pak(out / "Secret-WindowsNoEditor.pak", {"UI/Hidden.png": png}, encrypted_index=True)
    print("ok")
