#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把「云盘备用下载地址」写进仓库的 v/backup.json（Gitee + GitHub 各一份）。

    python3 set_backup.py "https://pan.xxx.com/s/abcd" [版本名] [versionCode] [提取码]
    python3 set_backup.py --clear          # 取消备用地址（写 {"url":""}）

软件检测更新时读这份文件；文件里填的地址只在「更新锁里手动设的那条」为空时才用。
换地址只跑这一个脚本，不用重新打包、不用重新发版。
"""
import sys, os, json, base64, subprocess, urllib.request, urllib.error, time

REPO = "clearblue147-afk/fgh-cards"
GT_REPO = "clearbluefgh/furrygamehubyouju"
GT_TOKEN = os.environ.get("GT_TOKEN") or "a9c46dc8cb623eaffee1e235cd8c17fe"
PATH = "v/backup.json"

args = [a for a in sys.argv[1:] if a.strip()]
clear = "--clear" in args
pwd = ""
if "--pwd" in args:
    i = args.index("--pwd")
    if i + 1 < len(args):
        pwd = args[i + 1].strip()
    args = args[:i] + args[i + 2:]
args = [a for a in args if not a.startswith("--")]

if not clear and not args:
    print(__doc__)
    sys.exit(2)

url = "" if clear else args[0].strip()
if url and not (url.startswith("https://") or url.startswith("http://")):
    print("地址必须是 http(s) 开头")
    sys.exit(2)

doc = {"url": url,
       "pwd": pwd,
       "name": args[1].strip() if len(args) > 1 else "",
       "code": int(args[2]) if len(args) > 2 and args[2].strip().isdigit() else 0,
       "at": int(time.time() * 1000)}
body = json.dumps(doc, ensure_ascii=False)
enc = base64.b64encode(body.encode()).decode()
msg = "backup " + (doc["name"] or ("clear" if clear else "link"))


def gitee(method, path, payload=None, query=""):
    u = "https://gitee.com/api/v5/repos/%s/contents/%s%s" % (GT_REPO, path, query)
    data = json.dumps(payload).encode() if payload else None
    req = urllib.request.Request(u, data=data, method=method,
                                 headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=30) as f:
            return f.status, json.load(f)
    except urllib.error.HTTPError as e:
        return e.code, {}


ok = 0
st, o = gitee("GET", PATH, query="?access_token=%s&ref=master" % GT_TOKEN)
gsha = o.get("sha") if (st == 200 and isinstance(o, dict)) else None
payload = {"access_token": GT_TOKEN, "content": enc, "message": msg, "branch": "master"}
if gsha:
    payload["sha"] = gsha
st, _ = gitee("PUT" if gsha else "POST", PATH, payload)
if st in (200, 201):
    print("✓ Gitee v/backup.json：" + (url or "（已清空）") + (" · 提取码 " + pwd if pwd else ""))
    ok += 1
else:
    print("✗ Gitee 写入失败 HTTP %s" % st)

try:
    gh_sha = subprocess.check_output(
        ["gh", "api", "repos/%s/contents/%s" % (REPO, PATH), "--jq", ".sha"],
        stderr=subprocess.DEVNULL).decode().strip()
except Exception:
    gh_sha = ""
gp = {"message": msg, "content": enc}
if gh_sha:
    gp["sha"] = gh_sha
with open("/tmp/fgh-backup.json", "w") as f:
    f.write(json.dumps(gp))
try:
    subprocess.check_call(["gh", "api", "-X", "PUT", "repos/%s/contents/%s" % (REPO, PATH),
                           "--input", "/tmp/fgh-backup.json"],
                          stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print("✓ GitHub v/backup.json")
    ok += 1
except Exception:
    print("✗ GitHub 写入失败")

sys.exit(0 if ok else 1)
