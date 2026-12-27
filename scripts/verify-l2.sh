#!/usr/bin/env bash
# L2 契约层（TK-005）：API 契约一致性脚本 + 枚举字典/错误码契约测试（静态，不依赖外部服务）。
set -euo pipefail
cd "$(dirname "$0")/.."
python3 docs/03-quality/tools/check_api_contract.py
cd backend
mvn -B -q -pl ruoyi-admin -am -Dtest='EnumDictionaryTest,ErrorCodeContractTest' -Dsurefire.failIfNoSpecifiedTests=false test
echo "L2_CONTRACT_PASS"
