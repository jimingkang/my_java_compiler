#!/usr/bin/env bash
# 逐章编译 compiler-course 下的所有代码，任何一章编译失败就退出
set -euo pipefail
cd "$(dirname "$0")/compiler-course"
for dir in $(find . -name '*.java' -printf '%h\n' | sort -u); do
  echo "== $dir"
  (cd "$dir" && rm -rf out && javac -encoding UTF-8 -d out *.java)
done
echo "== ./03/e-functions (C++20)"
make -s -C 03/e-functions
echo "all chapters compiled"
