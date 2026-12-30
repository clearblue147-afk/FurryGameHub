#!/usr/bin/env python3
"""生成 / 读取内置 Gitee 令牌文件（app/src/main/assets/gt.bin）。

分库的人请用自己的账号重新跑一遍：
    python3 tools/make_gt_key.py --owner 你的用户名 --repo 你的仓库 --token 你的令牌
不改这个文件就直接构建也可以，但那会把用户数据写进作者那份仓库，
所以正式发布前务必换掉（README 里也写了这一条）。

文件结构（四层，缺一层都解不出来）：
    magic "FGHK" | ver 0x02 | HMAC-SHA256 前 16 字节 | 载荷
    载荷 = RC4( 字节置换( 明文 ^ 流密钥 ) )
    HMAC 覆盖 magic + ver + 载荷：只要有一个字节被改，校验就不过。
"""
import argparse
import hashlib
import hmac
import os
import sys

MAGIC = b"FGHK"
VER = 2
S1 = b"FGH|L1|ClearBlue|2027"
S2 = b"FGH|L2|ClearBlue|2027"
S3 = b"FGH|L3|ClearBlue|2027"
S4 = b"FGH|L4|ClearBlue|2027"


def _ks1(n):
    out = bytearray()
    i = 0
    while len(out) < n:
        out += hashlib.sha256(S1 + bytes([i & 0xFF])).digest()
        i += 1
    return bytes(out[:n])


def _perm(n):
    """与 Java 端一致的置换：按 sha256(S2 + i) 的前 8 字节排序。"""
    return sorted(range(n), key=lambda i: hashlib.sha256(S2 + bytes([i & 0xFF])).digest()[:8])


def _rc4(key, data):
    s = list(range(256))
    j = 0
    for i in range(256):
        j = (j + s[i] + key[i % len(key)]) & 0xFF
        s[i], s[j] = s[j], s[i]
    i = j = 0
    out = bytearray()
    for ch in data:
        i = (i + 1) & 0xFF
        j = (j + s[i]) & 0xFF
        s[i], s[j] = s[j], s[i]
        out.append(ch ^ s[(s[i] + s[j]) & 0xFF])
    return bytes(out)


def encode(plain: str) -> bytes:
    raw = plain.encode("utf-8")
    a = bytes(x ^ y for x, y in zip(raw, _ks1(len(raw))))
    order = _perm(len(a))
    b = bytes(a[i] for i in order)
    c = _rc4(hashlib.sha256(S3).digest()[:16], b)
    head = MAGIC + bytes([VER])
    tag = hmac.new(S4, head + c, hashlib.sha256).digest()[:16]
    return head + tag + c


def decode(blob: bytes):
    if len(blob) < 21 or blob[:4] != MAGIC or blob[4] != VER:
        raise ValueError("文件头不对：不是这个程序的内置令牌文件")
    tag, body = blob[5:21], blob[21:]
    want = hmac.new(S4, blob[:5] + body, hashlib.sha256).digest()[:16]
    if not hmac.compare_digest(tag, want):
        raise ValueError("校验不过：文件被改过")
    b = _rc4(hashlib.sha256(S3).digest()[:16], body)
    order = _perm(len(b))
    a = bytearray(len(b))
    for pos, src in enumerate(order):
        a[src] = b[pos]
    raw = bytes(x ^ y for x, y in zip(bytes(a), _ks1(len(a))))
    return raw.decode("utf-8")


def build(owner, repo, token) -> bytes:
    return encode("%s\n%s\n%s" % (owner, repo, token))


def load(path, default=None):
    try:
        with open(path, "rb") as f:
            return decode(f.read())
    except FileNotFoundError:
        return default


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--owner")
    ap.add_argument("--repo")
    ap.add_argument("--token")
    ap.add_argument("--out", default=os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "gt.bin"))
    ap.add_argument("--show", action="store_true", help="解密现有文件，看里面是什么")
    a = ap.parse_args()
    if a.show:
        sys.stdout.write(load(os.path.abspath(a.out), "（没有这个文件）") + "\n")
        return
    if not (a.owner and a.repo and a.token):
        ap.error("要同时给 --owner --repo --token，或用 --show 查看现有文件")
    blob = build(a.owner.strip(), a.repo.strip(), a.token.strip())
    out = os.path.abspath(a.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "wb") as f:
        f.write(blob)
    print("已写入 %s（%d 字节）" % (out, len(blob)))
    print("自检：%s" % decode(blob).replace("\n", " / "))


if __name__ == "__main__":
    main()
