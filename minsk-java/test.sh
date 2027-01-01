#!/usr/bin/env bash
# 编译并运行全部测试
set -euo pipefail
cd "$(dirname "$0")"
./build.sh
javac --release 17 -encoding UTF-8 -cp out -d out/test test/minsk/tests/*.java
java -cp out:out/test minsk.tests.TestRunner
