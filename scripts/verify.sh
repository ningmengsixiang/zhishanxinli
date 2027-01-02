#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 -c "import sys; [compile(open(f, encoding='utf-8').read(), f, 'exec') for f in sys.argv[1:]]" docs/verify_docs.py docs/verify_selfdev.py docs/03-quality/tools/check_matrix.py docs/03-quality/tools/check_api_contract.py scripts/verify-tokens.py
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.1.0
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.1.0
python3 scripts/verify-tokens.py
echo ALL_DOC_CHECKS_PASS
