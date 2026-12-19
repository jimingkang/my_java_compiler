#!/usr/bin/env bash
# 编译并依次运行第 3E 讲 Java 版的 5 个步骤（需要 JDK 17+）
set -euo pipefail
cd "$(dirname "$0")"
for step in 1-parser 2-ast 3-symbols 4-interp 5-ir; do
  (cd "$step" && rm -rf out && javac -encoding UTF-8 -d out *.java)
done
run() { local step=$1; shift; echo; echo "===== $step $*"; (cd "$step" && java -cp out Main "$@"); }
run 1-parser ../../sample.c
run 2-ast ../../sample.c
run 3-symbols ../../sample.c
run 3-symbols ../../errors.c || true
run 4-interp -t ../../sample.c
run 5-ir ../../sample.c
