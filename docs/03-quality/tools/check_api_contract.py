#!/usr/bin/env python3
"""API 契约一致性检查（L2 契约层，TK-003 / TK-005 / GAP-001-24）。

校验四件事：
1. API-001.openapi.yaml：127 个 operation 都有非空 x-error-codes 且全部登记在 info.x-error-codes；
   每个登记错误码至少被一个 operation 引用；x-error-code-aliases 指向已登记错误码；api_id 唯一且数量 120。
2. 后端 ErrorCode.java 枚举与 info.x-error-codes 完全相等（30 个）。
3. 后端业务代码里 new ApiException("CODE"...) / ApiResponse.error("CODE"...) 字面量全部已登记。
4. MATRIX.csv：非空 api_id 全部存在于 API-001；api_id 为空的行必须与 api-blank-waivers.json 精确一致（防新增空白）。

用法：python3 docs/03-quality/tools/check_api_contract.py
"""
import csv
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
DOCS = os.path.join(ROOT, 'docs')
API_FILE = os.path.join(DOCS, '02-design', 'API-001.openapi.yaml')
ERROR_CODE_JAVA = os.path.join(ROOT, 'backend', 'ruoyi-admin', 'src', 'main', 'java', 'com', 'ruoyi', 'zhishan', 'common', 'error', 'ErrorCode.java')
SRC_ROOT = os.path.join(ROOT, 'backend', 'ruoyi-admin', 'src', 'main', 'java', 'com', 'ruoyi', 'zhishan')
MATRIX = os.path.join(DOCS, '03-quality', 'MATRIX.csv')
WAIVERS = os.path.join(DOCS, '03-quality', 'api-blank-waivers.json')
HTTP_METHODS = ('get', 'post', 'put', 'patch', 'delete')

errors = []
notes = []


def err(msg):
    errors.append(msg)


with open(API_FILE, encoding='utf-8') as f:
    api = json.load(f)

info = api.get('info', {})
contract_codes = info.get('x-error-codes') or []
contract_set = set(contract_codes)
if len(contract_codes) != len(contract_set):
    err('info.x-error-codes 存在重复项')
if len(contract_set) != 30:
    err('info.x-error-codes 应为 30 个，实际 %d' % len(contract_set))

aliases = info.get('x-error-code-aliases') or {}
for k, v in aliases.items():
    if v not in contract_set:
        err('别名 %s 指向未登记错误码 %s' % (k, v))

ops = 0
api_ids = []
used_codes = {}
code_set_sizes = []
for path, pi in api.get('paths', {}).items():
    for method, op in pi.items():
        if method not in HTTP_METHODS or not isinstance(op, dict):
            continue
        ops += 1
        where = '%s %s' % (method.upper(), path)
        aid = op.get('x-api-id')
        if not aid:
            err('%s 缺少 x-api-id' % where)
        else:
            api_ids.append(aid)
        codes = op.get('x-error-codes')
        if not isinstance(codes, list) or not codes:
            err('%s 缺少非空 x-error-codes' % where)
            continue
        code_set_sizes.append(len(codes))
        for c in codes:
            if c not in contract_set:
                err('%s 使用未登记错误码 %s' % (where, c))
            used_codes.setdefault(c, 0)
            used_codes[c] += 1

if ops != 127:
    err('API-001 operation 数应为 127，实际 %d' % ops)
if len(set(api_ids)) != 120:
    err('x-api-id 唯一值应为 120，实际 %d' % len(set(api_ids)))
notes.append('x-api-id 127 operations -> 120 unique ids (some admin paths share an api_id by contract)')
for c in sorted(contract_set):
    if c not in used_codes:
        err('错误码 %s 未被任何 operation 引用' % c)

# --- ErrorCode.java ---
with open(ERROR_CODE_JAVA, encoding='utf-8') as f:
    java_src = f.read()
java_codes = set(re.findall(r'^\s{4}([A-Z][A-Z0-9_]+)\(\d{3},\s*"', java_src, re.M))
if java_codes != contract_set:
    err('ErrorCode.java 与 API-001 info.x-error-codes 不一致：仅java=%s 仅契约=%s'
        % (sorted(java_codes - contract_set), sorted(contract_set - java_codes)))
java_status_ok = len(re.findall(r'^\s{4}[A-Z][A-Z0-9_]+\(\d{3},\s*"[^"]+"\)[,;]\s*$', java_src, re.M))
if java_status_ok != len(contract_set):
    err('ErrorCode.java 枚举条目格式/数量异常：解析到 %d / %d' % (java_status_ok, len(contract_set)))

# --- code literals ---
literal_re = re.compile(r'(?:new ApiException\(|ApiResponse\.error\()\s*"([A-Z][A-Z0-9_]+)"')
literals = set()
for dirpath, _, files in os.walk(SRC_ROOT):
    for name in files:
        if not name.endswith('.java'):
            continue
        with open(os.path.join(dirpath, name), encoding='utf-8') as f:
            for m in literal_re.finditer(f.read()):
                literals.add(m.group(1))
                if m.group(1) not in contract_set:
                    err('源码 %s 使用未登记错误码字面量 %s' % (name, m.group(1)))

# --- MATRIX + waivers ---
with open(MATRIX, newline='', encoding='utf-8') as f:
    rows = list(csv.DictReader(f))
if len(rows) != 332:
    err('MATRIX 行数应为 332，实际 %d' % len(rows))
api_id_set = set(api_ids)
filled = 0
matrix_blank = set()
for r in rows:
    aid = (r.get('api_id') or '').strip()
    if not aid:
        matrix_blank.add(r['tc_id'])
        continue
    filled += 1
    for x in [p.strip() for p in aid.split(';') if p.strip()]:
        if x not in api_id_set:
            err('MATRIX %s 的 api_id %s 在 API-001 中不存在' % (r['tc_id'], x))
if filled != 294:
    err('MATRIX api_id 非空行应为 294，实际 %d' % filled)

with open(WAIVERS, encoding='utf-8') as f:
    waiver_doc = json.load(f)
waiver_rows = waiver_doc.get('waivers', [])
waiver_ids = set()
for w in waiver_rows:
    tid = w.get('tc_id')
    if not tid or not w.get('reason') or not w.get('category'):
        err('豁免条目缺字段: %r' % (w,))
        continue
    if w.get('api_id'):
        err('豁免条目 %s 不应带 api_id' % tid)
    waiver_ids.add(tid)
if len(waiver_rows) != waiver_doc.get('total'):
    err('waivers.total 与条目数不一致')
if matrix_blank != waiver_ids:
    err('MATRIX 空白 api_id 行与豁免清单不一致：未登记=%s 多余豁免=%s'
        % (sorted(matrix_blank - waiver_ids), sorted(waiver_ids - matrix_blank)))
if len(waiver_ids) != 38:
    err('空白豁免应为 38 行，实际 %d' % len(waiver_ids))
by_cat = {}
for w in waiver_rows:
    by_cat[w.get('category')] = by_cat.get(w.get('category'), 0) + 1
if by_cat != {'UI_DESIGN_SYSTEM': 3, 'NO_API_IN_CONTRACT': 1, 'NFR_NO_API': 34}:
    err('豁免分类统计异常: %r' % by_cat)
if waiver_doc.get('summary') != {'UI_DESIGN_SYSTEM': 3, 'NO_API_IN_CONTRACT': 1, 'NFR_NO_API': 34}:
    err('waivers.summary 与实际分类不一致')

print('API_CONTRACT_CHECK scope=API-001+ErrorCode+MATRIX+waivers')
print('api_operations=%d api_ids=%d error_codes=%d error_codes_used=%d code_literals=%d'
      % (ops, len(set(api_ids)), len(contract_set), len(used_codes), len(literals)))
if code_set_sizes:
    print('per_operation_error_codes min=%d max=%d avg=%.1f'
          % (min(code_set_sizes), max(code_set_sizes), sum(code_set_sizes) / len(code_set_sizes)))
print('matrix_rows=%d api_rows_filled=%d api_rows_waived=%d waiver_categories=%s'
      % (len(rows), filled, len(waiver_ids), json.dumps(by_cat, ensure_ascii=False, sort_keys=True)))
if errors:
    print('API_CONTRACT_FAIL count=%d' % len(errors))
    for e in errors:
        print('  - ' + e)
    sys.exit(1)
print('API_CONTRACT_PASS')