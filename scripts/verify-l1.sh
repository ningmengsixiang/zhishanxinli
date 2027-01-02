#!/usr/bin/env bash
# L1 单元层（TK-005）：全量后端 JUnit（ruoyi-admin + 依赖模块）。不依赖 MySQL/Redis。
set -euo pipefail
cd "$(dirname "$0")/../backend"
mvn -B -pl ruoyi-admin -am test
echo "L1_UNIT_PASS"
