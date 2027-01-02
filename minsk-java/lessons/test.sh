#!/usr/bin/env bash
# 编译每一课，运行 examples.txt，和 expected.txt 对比
set -uo pipefail
cd "$(dirname "$0")"
fail=0
for lesson in lesson-*/; do
  rm -rf "$lesson/out"
  if (cd "$lesson" && javac -encoding UTF-8 -d out *.java) &&
     java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "$lesson/out" Main < "$lesson/examples.txt" | diff - "$lesson/expected.txt"; then
    echo "ok   $lesson"
  else
    echo "FAIL $lesson"; fail=1
  fi
done
exit $fail
