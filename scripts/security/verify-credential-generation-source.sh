#!/usr/bin/env bash
# 显式使用相邻 spark-iam 源码 reactor 验证宿主；不安装、发布 SNAPSHOT 或修改默认依赖解析。
set -euo pipefail
host_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd -P)"
cd "$host_root"
mvn -o -Plocal-framework-source -pl authorization-server -am "$@"
