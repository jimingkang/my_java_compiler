#!/usr/bin/env bash
# 交互环境（REPL）：./msi.sh，输入 #help 查看命令
set -euo pipefail
root="$(cd "$(dirname "$0")" && pwd)"
[ -d "$root/out/minsk" ] || "$root/build.sh"
exec java -cp "$root/out" minsk.msi.Program "$@"
