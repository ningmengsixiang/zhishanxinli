#!/usr/bin/env bash
# 一键四层验证（TK-005 / TK-051）：L0 文档门禁 → L1 单测 → L2 契约 → L3 流程 → L4 不变量巡检。
# 用法: scripts/verify-all.sh [--skip-l3]
set -euo pipefail
cd "$(dirname "$0")/.."
SKIP_L3=0
[[ "${1:-}" == "--skip-l3" ]] && SKIP_L3=1
./scripts/verify.sh
./scripts/verify-l1.sh
./scripts/verify-l2.sh
if [[ "$SKIP_L3" == "1" ]]; then
  echo "L3_INTEGRATION_SKIPPED (--skip-l3)"
  echo "L4_INVARIANTS_SKIPPED (--skip-l3)"
else
  ./scripts/verify-l3.sh
  ./scripts/verify-l4.sh
fi
echo "VERIFY_ALL_PASS"
