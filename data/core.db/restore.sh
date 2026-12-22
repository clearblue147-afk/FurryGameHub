#!/usr/bin/env bash
# 合并四卷分卷、校验、解压 core.db
set -e
cd "$(dirname "$0")"

cat core.db.xz.part-0 core.db.xz.part-1 core.db.xz.part-2 core.db.xz.part-3 > core.db.xz
echo "已合并为 core.db.xz"

have=$(sha256sum core.db.xz | cut -d' ' -f1)
want=1106ee18bfe88c2cd677599f4e15439b8540d5e1692febdce9d77c4071df0775
if [ "$have" != "$want" ]; then
  echo "校验失败：$have"; exit 1
fi
echo "SHA-256 校验通过"

xz -d -k -f core.db.xz
echo "已解压 core.db：$(stat -c %s core.db) 字节"
echo "size.txt 应写：$(stat -c %s core.db)"
echo "version.txt 应写：$(python3 -c 'import time;print(int(time.time())-1700000000)' 2>/dev/null || echo '(当前Unix时间戳-1700000000)')"
