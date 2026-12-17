#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""智善心理在线 v2.0 自开发文档体系校验器（标准库）。
用法: python3 docs/verify_selfdev.py [--json]
校验: 文档头、ID 定义、REQ/SC/TC/NFR 覆盖、MATRIX 一致性、状态与未执行事实。
不替代 docs/03-quality/tools/check_matrix.py 的官方矩阵校验，两者互补。
"""
import csv, json, os, re, sys, subprocess

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DOCS = os.path.join(ROOT, 'docs')
BASE_VERSION = '0.2.0'
REQUIRED = [
 '00-governance/PROFILE-001.md','00-governance/PACKAGE-001.md','00-governance/STANDARDS-001.md',
 '00-governance/INV-001.md','00-governance/GAP-001.md','00-governance/MIG-001.md','00-governance/IDREG-001.md',
 '00-governance/SELFCHECK-001.md','00-governance/CONST-001.md','00-governance/CLAR-REG-001.md','00-governance/READINESS-001.md',
 '01-requirements/REQ-001-requirements-register.md','01-requirements/NFR-001-nonfunctional-requirements.md',
 '01-requirements/US-001-stories.md','01-requirements/TK-001-task-register.md',
 '02-design/API-001.openapi.yaml','02-design/DATA-001-data-model.md','02-design/UI-001-design-system.md',
 '03-quality/TC-001-acceptance-cases.md','03-quality/MATRIX-001.md','03-quality/MATRIX.csv','03-quality/DIFF-001.md',
 '03-quality/TEST-001-test-design.md','03-quality/VERIFY-001-verification-goals.md',
 '04-delivery/SUBMIT-001.md','04-delivery/ACCEPT-001.md','04-delivery/REL-001-release-spec.md','04-delivery/OPS-001-operations.md',
]
errors=[]; warnings=[]; stats={}
def err(s): errors.append(s)
def warn(s): warnings.append(s)
def read(p): return open(p, encoding='utf-8').read()
def fmtext(text):
    if not text.startswith('---'): return None
    parts=text.split('---',2)
    return parts[1] if len(parts)>=3 else None

# 1. existence
for r in REQUIRED:
    if not os.path.isfile(os.path.join(DOCS,r)): err('缺必需文档: '+r)

# 2. YAML front matter for all markdown except nav; .feature header; API metadata
exempt={'README.md','CHANGELOG.md'}
md_count=0; fm_ok=0
for root,dirs,files in os.walk(DOCS):
    for f in files:
        if not f.endswith('.md'): continue
        p=os.path.join(root,f); tx=read(p); md_count+=1
        if f in exempt or root==DOCS and f=='README.md': continue
        fm=fmtext(tx)
        if fm is None: err('缺 YAML 头: '+os.path.relpath(p,ROOT)); continue
        miss=[k for k in ['project_id','doc_id','doc_type','spec_version','status','owner','updated_at','changelog'] if (k+':') not in fm]
        if miss: err('YAML 头缺字段 '+','.join(miss)+': '+os.path.relpath(p,ROOT)); continue
        m=re.search(r'^spec_version:\s*(\S+)',fm,re.M)
        if m and m.group(1)!=BASE_VERSION: err('spec_version 不是 0.2.0: '+os.path.relpath(p,ROOT)+' '+m.group(1))
        fm_ok+=1
stats['markdown_total']=md_count; stats['yaml_ok']=fm_ok

# 3. ID collection
def idset(pattern,text): return set(re.findall(pattern,text))
reqdoc=read(os.path.join(DOCS,'01-requirements/REQ-001-requirements-register.md'))
nfrdoc=read(os.path.join(DOCS,'01-requirements/NFR-001-nonfunctional-requirements.md'))
usdoc=read(os.path.join(DOCS,'01-requirements/US-001-stories.md'))
tcdoc=read(os.path.join(DOCS,'03-quality/TC-001-acceptance-cases.md'))
REQS=set(re.findall(r'^\| (REQ-\d{3}) \|',reqdoc,re.M))
NFRS=set(re.findall(r'^\| (NFR-\d{3}) \|',nfrdoc,re.M))
USS=set(re.findall(r'^### (US-\d{3})\b',usdoc,re.M))
TCS=set(re.findall(r'^### (TC-\d{3,4})\b',tcdoc,re.M))
SCS=set(); FEAT=set()
bdddir=os.path.join(DOCS,'03-quality/bdd')
for f in os.listdir(bdddir):
    if f.endswith('.feature'):
        tx=read(os.path.join(bdddir,f)); SCS |= set(x.upper() for x in re.findall(r'@(sc-\d{3,4})\b',tx,re.I)); FEAT |= set(x.upper() for x in re.findall(r'^# legacy_feature: (F-[A-Z0-9-]+)', tx, re.M))
stats.update(reqs=len(REQS),nfrs=len(NFRS),us=len(USS),tcs=len(TCS),scs=len(SCS),features=len(FEAT))
if len(REQS)!=61: err('REQ 定义数应为 61，实际 %d'%len(REQS))
if len(NFRS)!=34: err('NFR 定义数应为 34，实际 %d'%len(NFRS))
if len(USS)!=19: err('US 定义数应为 19，实际 %d'%len(USS))
if len(SCS)!=100: err('SC 定义数应为 100，实际 %d'%len(SCS))
if len(TCS)!=134: err('TC 定义数应为 134，实际 %d'%len(TCS))

# 4. API metadata and x-api-id
api=json.loads(read(os.path.join(DOCS,'02-design/API-001.openapi.yaml')))
apiids=set()
for path,pi in api.get('paths',{}).items():
    for method,op in pi.items():
        if isinstance(op,dict) and 'x-api-id' in op: apiids.add(op['x-api-id'])
stats['api_operations']=sum(len([m for m,v in pi.items() if isinstance(v,dict)]) for pi in api.get('paths',{}).values())
stats['api_ids']=len(apiids)
info=api.get('info',{})
if info.get('x-doc-id')!='API-001' or info.get('x-spec-version')!=BASE_VERSION: err('API-001 info.x-doc-id/x-spec-version 不正确')
if not apiids: err('API-001 无 x-api-id')

# 5. MATRIX
with open(os.path.join(DOCS,'03-quality/MATRIX.csv'),newline='',encoding='utf-8') as f: rows=list(csv.DictReader(f))
need=['req_id','us_id','sc_id','api_id','tc_id','priority','core','result','evd_id','spec_version','executor','executed_at','failure_reason']
if list(rows[0].keys())!=need: err('MATRIX 列不对')
stats['matrix_rows']=len(rows)
from collections import Counter
stats['result']=dict(Counter(r['result'] for r in rows))
stats['core']=dict(Counter(r['core'] for r in rows))
seen=set()
for i,r in enumerate(rows,2):
    for c in ['req_id','tc_id','priority','result','spec_version']:
        if not r.get(c): err('MATRIX 第%d行 %s 空'%(i,c))
    k=(r['req_id'],r['sc_id'],r['tc_id'],r['spec_version'])
    if k in seen: err('MATRIX 同版本重复行: %s'%(k,))
    seen.add(k)
    if r['req_id'] not in REQS and r['req_id'] not in NFRS: err('矩阵 req_id 无定义: '+r['req_id'])
    if r['sc_id'] and r['sc_id'] not in SCS: err('矩阵 sc_id 无定义: '+r['sc_id'])
    if r['tc_id'] not in TCS: err('矩阵 tc_id 无定义: '+r['tc_id'])
    if r['us_id'] and r['us_id'] not in USS: err('矩阵 us_id 无定义: '+r['us_id'])
    if r['api_id'] and any(x.strip() not in apiids for x in r['api_id'].split(';')): err('矩阵 api_id 无定义: '+r['api_id'])
    if r['result'] in ('通过','失败'):
        for c in ('evd_id','executor','executed_at'):
            if not r.get(c): err('结果=%s 缺 %s 第%d行'%(r['result'],c,i))
    if r['result'] in ('失败','阻塞','不适用') and not r['failure_reason']: err('结果=%s 缺 failure_reason 第%d行'%(r['result'],i))
    if r['spec_version']!=BASE_VERSION: err('矩阵行版本不为 0.2.0 第%d行'%i)

# coverage
cur=[r for r in rows if r['spec_version']==BASE_VERSION]
rs={r['req_id'] for r in cur if r['req_id'].startswith('REQ-')}
core={r['req_id'] for r in cur if r['req_id'].startswith('REQ-') and r['core']=='是'}
for x in sorted(REQS-rs): err('REQ 无矩阵行: '+x)
for x in sorted(REQS-core): err('REQ 无 core=是 行: '+x)
for x in sorted(SCS-{r['sc_id'] for r in cur if r['sc_id']}): err('SC 无矩阵行: '+x)
for x in sorted(NFRS-{r['req_id'] for r in cur if r['req_id'].startswith('NFR-')}): err('NFR 无矩阵行: '+x)

# key facts must not be faked
stats['evidence_rows']=sum(1 for r in rows if r.get('evd_id'))
stats['passed_rows']=sum(1 for r in rows if r.get('result')=='通过')
if stats['evidence_rows']==0 and stats['passed_rows']>0: err('没有 EVD 却标通过')
stats['api_rows_filled']=sum(1 for r in rows if r.get('api_id'))
warn('MATRIX.api_id 为空：%d / %d 行（已知 G3 缺口）'%(len(rows)-stats['api_rows_filled'],len(rows))) if stats['api_rows_filled']==0 else None

# 6. no dangling based on matrix ids
for col,defs in [('req_id',REQS|NFRS),('sc_id',SCS),('tc_id',TCS),('us_id',USS)]:
    for r in rows:
        if r[col] and any(x.strip() not in defs for x in r[col].split(';')): err('悬挂 %s: %s'%(col,r[col]))

# 7. official check_matrix preflight via subprocess
cm=os.path.join(DOCS,'03-quality/tools/check_matrix.py')
if os.path.isfile(cm):
    rc=subprocess.call([sys.executable,cm,os.path.join(DOCS,'03-quality/MATRIX.csv'),'--docs',DOCS,'--stage','draft','--version',BASE_VERSION],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    stats['check_matrix_draft_exit']=rc
    if rc!=0: err('check_matrix draft 预检失败')
else: err('缺 check_matrix.py')

out={'ok':not errors,'errors':errors,'warnings':warnings,'stats':stats}
print(json.dumps(out,ensure_ascii=False,indent=1) if '--json' in sys.argv else ('PASS' if not errors else 'FAIL'))
if '--json' not in sys.argv:
    print(json.dumps(stats,ensure_ascii=False,indent=1))
    for w in warnings: print('WARN',w)
    for e in errors: print('ERROR',e)
sys.exit(0 if not errors else 1)