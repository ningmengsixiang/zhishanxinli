#!/usr/bin/env bash
# 全链路 E2E 验证（TK-051）：L3 全量真实持久化集成测试（13 个 IT 类，覆盖 S1~S4 + M2~M11）+ L4 不变量巡检（INV-01~20）。
# 用法: ./scripts/verify-e2e.sh
set -euo pipefail
cd "$(dirname "$0")/.."
./scripts/verify-l3.sh
./scripts/verify-l4.sh
echo "E2E_PASS"