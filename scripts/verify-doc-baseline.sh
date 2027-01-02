#!/usr/bin/env bash
# TK-057：文档族基线 CI 校验（文档头/编号/追溯/契约/Token）。
# 本地与 GitHub Actions docs-check 共用；任何一项失败即非 0 退出。
set -euo pipefail
cd "$(dirname "$0")/.."

python3 - <<'PY'
import sys
files = [
    'docs/verify_docs.py',
    'docs/verify_selfdev.py',
    'docs/03-quality/tools/check_matrix.py',
    'docs/03-quality/tools/check_api_contract.py',
    'scripts/verify-tokens.py',
]
for f in files:
    compile(open(f, encoding='utf-8').read(), f, 'exec')
print('BASELINE_SYNTAX_PASS', len(files))
PY

python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.1.0
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.1.0
python3 docs/03-quality/tools/check_api_contract.py
python3 scripts/verify-tokens.py
echo "DOC_BASELINE_PASS"
