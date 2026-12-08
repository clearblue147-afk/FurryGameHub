#!/usr/bin/env bash
# 还原超出 GitHub 单文件 100MB 上限的资源（EXE 兼容插件的 x86_64 rootfs）
# 用法：bash restore-blobs.sh
set -euo pipefail

cd "$(dirname "$0")"

TARGET="app/src/main/assets/rootfs-x86_64.txz"
EXPECT="898d21b47528fde3d846be79f6c70c5ea072756aef00a60c04c45b90a66cedb3"

if [ -f "$TARGET" ]; then
  echo "已存在 $TARGET，先校验"
else
  echo "正在合并分卷 -> $TARGET"
  cat blobs/rootfs-x86_64.txz.part-* > "$TARGET"
fi

ACTUAL=$(sha256sum "$TARGET" | awk '{print $1}')
if [ "$ACTUAL" = "$EXPECT" ]; then
  echo "校验通过：$TARGET"
else
  echo "校验失败：期望 $EXPECT 实际 $ACTUAL" >&2
  exit 1
fi
