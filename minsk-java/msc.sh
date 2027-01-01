#!/usr/bin/env bash
# 编译器：./msc.sh samples/hello.ms [-o hello.jar]，然后 java -jar hello.jar
set -euo pipefail
root="$(cd "$(dirname "$0")" && pwd)"
[ -d "$root/out/minsk" ] || "$root/build.sh"
exec java -cp "$root/out" minsk.msc.Program "$@"
