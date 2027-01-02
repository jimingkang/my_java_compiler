#!/usr/bin/env bash
# 编译并依次运行第 3E 讲 Java 版的 5 个步骤（需要 JDK 17+）
set -euo pipefail
cd "$(dirname "$0")"
for step in 1-parser 2-ast 3-symbols 4-interp 5-ir; do
  (cd "$step" && rm -rf out && javac -encoding UTF-8 -d out $(find . -name '*.java'))
done
run() { local step=$1; pkg=$2; shift 2; echo; echo "===== $step $*"; (cd "$step" && java -cp out "$pkg.Main" "$@"); }
run 1-parser one ../../sample.c -t
run 2-ast two ../../sample.c
run 3-symbols three ../../sample.c
run 3-symbols three ../../errors.c || true
run 4-interp four -t ../../sample.c
run 5-ir five ../../sample.c
