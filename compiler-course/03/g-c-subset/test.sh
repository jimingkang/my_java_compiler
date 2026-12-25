#!/usr/bin/env bash
# 编译并运行 programs/ 下的每个示例，与 .expected 对比
set -uo pipefail
cd "$(dirname "$0")"
rm -rf out && javac -encoding UTF-8 -d out *.java || exit 1
pass=0; fail=0
for src in programs/*.c; do
  exp="${src%.c}.expected"
  if diff <(java -cp out Main "$src" 2>/dev/null) "$exp" > /dev/null; then
    echo "ok   $src"; pass=$((pass+1))
  else
    echo "FAIL $src"; diff <(java -cp out Main "$src" 2>/dev/null) "$exp" | head -5; fail=$((fail+1))
  fi
done
echo "$pass passed, $fail failed"
[ "$fail" -eq 0 ]
