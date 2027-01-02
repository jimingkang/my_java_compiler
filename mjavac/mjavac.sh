#!/usr/bin/env bash
# 用法和 javac 一样：./mjavac.sh -d 目录 文件.java ...
here="$(cd "$(dirname "$0")" && pwd)"
[ -d "$here/out" ] || "$here/build.sh"
exec java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "$here/out" mjavac.Main "$@"
