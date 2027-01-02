#!/usr/bin/env bash
# 以真 javac 为标准答案的测试，需要 JDK（不能只有 JRE）。
#   ./test.sh                 全部测试
#   ./test.sh 文件.java ...   只拿这些文件对比：两边都编译运行，输出要相同
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
"$here/build.sh"
javac --release 17 -encoding UTF-8 -cp "$here/out" -d "$here/out/test" "$here/tests/Compare.java"
compare() { java -Dstdout.encoding=UTF-8 -Xverify:all -cp "$here/out:$here/out/test" Compare "$@"; }
if [ $# -gt 0 ]; then compare run "$@"; exit; fi
cd "$here"
compare run tests/run/*.java examples/Animals.java
compare errors tests/errors/*.java examples/Broken.java
compare mutate 600 "${SEED:-1}" tests/run/*.java examples/Animals.java
