#!/usr/bin/env bash
# L4 不变量层（TK-051）：对真实 MySQL 库巡检 INV-01 ~ INV-20（只读 SQL，0 违例通过）。
# 本地默认 127.0.0.1:3307/zhishanxinli；CI 用 ZHISHAN_DB_HOST/PORT/USER/PASSWORD/NAME 覆盖。
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/verify-invariants.py