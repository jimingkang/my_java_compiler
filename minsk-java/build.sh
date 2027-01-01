#!/usr/bin/env bash
# 编译到 out/（只需要 JDK 17 或更高版本）
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out
javac --release 17 -parameters -encoding UTF-8 -d out $(find src -name '*.java')
