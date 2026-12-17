#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""智善心理在线 v2.0 文档族自验证脚本（标准库实现，无第三方依赖）。

用法：python3 docs/verify_docs.py
校验：PRD / PDD / BDD / TDD / SDD / AI 文档存在性、结构、关键约束、交叉引用与流程图/架构图数量。
失败时退出码 1；成功时输出 PASS 与统计信息。
"""
import os, re, sys, json
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DOCS = os.path.join(ROOT, 'docs')
PRD_XML = os.path.join(ROOT, 'PRD', '智善心理在线v2.0_PRD.xml')
AI_XML = os.path.join(ROOT, 'PRD', '智善心理在线v2.0_AI开发自验证自开发文档.xml')
FILES = {
    'PDD': os.path.join(DOCS, '02_PDD_产品详细设计文档_V1.0.md'),
    'BDD': os.path.join(DOCS, '03_BDD_行为驱动开发规范_V1.0.md'),
    'TDD': os.path.join(DOCS, '04_TDD_技术设计文档_V1.0.md'),
    'SDD': os.path.join(DOCS, '05_SDD_系统详细设计文档_V1.0.md'),
    'AI_MD': os.path.join(DOCS, '06_AI自驱动与自验证开发手册_V3.0.md'),
}
errors = []
checks = 0

def check(cond, msg):
    global checks
    checks += 1
    if not cond:
        errors.append(msg)

def read(p):
    return open(p, encoding='utf-8').read()

for p in [PRD_XML, AI_XML] + list(FILES.values()):
    check(os.path.exists(p), f'文件不存在: {p}')

if not errors:
    prd = read(PRD_XML)
    ai = read(AI_XML)
    docs = {k: read(v) for k, v in FILES.items()}

    # XML 可解析
    try:
        prd_root = ET.fromstring('<root>' + prd + '</root>')
        check(True, 'PRD XML 可解析')
    except Exception as e:
        prd_root = None
        check(False, f'PRD XML 解析失败: {e}')
    try:
        ai_root = ET.fromstring('<root>' + ai + '</root>')
        check(True, 'AI XML 可解析')
    except Exception as e:
        ai_root = None
        check(False, f'AI XML 解析失败: {e}')

    # PRD 结构
    check('文档版本：V2.0' in prd, 'PRD 缺少 V2.0 文档版本')
    check('2.4 品牌、设计系统与跨端规范基线' in prd, 'PRD 缺少 2.4 设计系统基线')
    check(prd.count('<h1>') == 12, f'PRD h1 数量应为 12，实际 {prd.count(chr(60)+"h1"+chr(62))}')
    check(prd.count('<whiteboard') == 8, f'PRD 画板数量应为 8，实际 {prd.count("<whiteboard")}')
    check(prd.count('<table') == 16, f'PRD 表格数量应为 16，实际 {prd.count("<table")}')
    for kw in ['运营管理端', 'Token', '四端', '品牌 Token 一致', '运营后台 UI 规范']:
        check(kw in prd, f'PRD 缺少关键内容: {kw}')

    # AI 文档结构
    check('文档版本：V3.0' in ai, 'AI 文档缺少 V3.0 文档版本')
    check('十三、AI 自驱动运行手册' in ai, 'AI 文档缺少第十三章')
    check('十四、文档族联动与全链路追溯' in ai, 'AI 文档缺少第十四章')
    check('十五、执行命令、证据包与人工门禁' in ai, 'AI 文档缺少第十五章')
    check('12.15 PDD / SDD 自验证规则' in ai, 'AI 文档缺少 12.15')
    check(ai.count('<whiteboard') == 3, f'AI 文档画板数量应为 3，实际 {ai.count("<whiteboard")}')
    for kw in ['turing-single-admin', 'design-tokens.json', 'conversation', 'session_id', 'amount_cent']:
        check(kw in ai, f'AI 文档缺少关键约束: {kw}')

    # Markdown 基础检查
    for name, text in docs.items():
        fences = text.count('```')
        check(fences % 2 == 0, f'{name} 代码块围栏未闭合（{fences} 个）')
        check(len(text) > (3000 if name == 'AI_MD' else 5000), f'{name} 内容过短')

    # PDD 检查
    pdd = docs['PDD']
    page_ids = set(re.findall(r'PD-[UCA]-\d{2}', pdd))
    check(len(page_ids) >= 10, f'PDD 页面编号不足：{len(page_ids)}')
    for token in ['#FF883D', '#E6732B', '#FFE3CE', '#FAFAFA', '#1E1F23', '#FF3444', '#34C759']:
        check(token in pdd, f'PDD 缺少 Token 色值 {token}')
    for comp in ['ZSNavBar', 'ZSTabBar', 'ZSPrimaryButton', 'ZSSplitActionBar', 'ZSCounselorCard', 'ZSListenerCard']:
        check(comp in pdd, f'PDD 缺少组件 {comp}')
    for kw in ['base-modal-sm', 'base-form-grid-1/2/3/4', 'BaseStatusTag', '@base/ui-kit', 'antd', 'vxe-table']:
        check(kw in pdd, f'PDD 缺少图灵 UI 约束 {kw}')
    for st in ['加载中', '空数据', '网络异常', '无权限', '只读']:
        check(st in pdd, f'PDD 缺少通用状态 {st}')

    # BDD 检查
    bdd = docs['BDD']
    features = re.findall(r'Feature:\s*([^\n]+)', bdd)
    scenarios = re.findall(r'Scenario:', bdd)
    check(len(features) >= 20, f'BDD Feature 数量不足：{len(features)}')
    check(len(scenarios) >= 35, f'BDD Scenario 数量不足：{len(scenarios)}')
    check('Given' in bdd and 'When' in bdd and 'Then' in bdd, 'BDD 缺少 Gherkin 关键词')
    refs = set(re.findall(r'@PD-[UCA]-\d{2}', bdd))
    for r in refs:
        check(r.lstrip('@') in page_ids, f'BDD 引用的页面编号在 PDD 中不存在: {r}')

    # TDD 检查
    tdd = docs['TDD']
    for kw in ['turing-single-admin', 'Spring Boot', 'RuoYi', 'MySQL', 'Redis', 'Quartz', 'Vben Admin', 'vxe-table',
               '@PreAuthorize', '@Log', 'BaseEntity', 'sql/base', 'sql/full', '禁止代码生成器', 'Spring Security']:
        check(kw in tdd, f'TDD 缺少图灵 / 技术约束: {kw}')
    for kw in ['@core', '@effects', '@vben/common-ui', '@vben-core', 'base-modal-sm', 'BaseSearchTablePage', 'iconMap']:
        check(kw in tdd, f'TDD 缺少前端边界约束: {kw}')
    check('```mermaid' in tdd, 'TDD 缺少架构图')
    check('SwiftUI' in tdd and 'Jetpack Compose' in tdd and 'ArkUI' in tdd and '微信小程序' in tdd, 'TDD 缺少四端技术栈')

    # SDD 检查
    sdd = docs['SDD']
    for kw in ['service_order', 'conversation', 'session_id', 'message', 'call_record', 'extra_time_request',
               'wallet_transaction', 'withdrawal', 'refund_order', 'admin_audit_log', 'conversation_access_request',
               'config_version', 'state_transition_log', 'amount_cent', 'commission_rate_bp']:
        check(kw in sdd, f'SDD 缺少数据模型 / 字段: {kw}')
    check(sdd.count('```mermaid') >= 4, 'SDD 时序图数量不足')
    check(sdd.count('CREATE TABLE') >= 4, 'SDD 关键 DDL 数量不足')
    for st in ['PENDING_PAY', 'PENDING_CONFIRM', 'PENDING_CONSULT', 'PENDING_EVALUATE', 'COMPLETED', 'CANCELED', 'REFUNDED']:
        check(st in sdd, f'SDD 缺少订单状态 {st}')
    check('conversation_id' not in sdd, 'SDD 出现禁用字段 conversation_id')
    check('conversation_id' not in tdd, 'TDD 出现禁用字段 conversation_id')

    # AI 手册 Markdown 检查
    aimd = docs['AI_MD']
    for kw in ['十三、AI 自驱动运行手册', '十四、文档族联动', '十五、执行命令', '自治等级', '人工确认门', 'DCF']:
        check(kw in aimd, f'AI 手册 Markdown 缺少: {kw}')

    # 追溯矩阵：BDD Feature 覆盖矩阵行数
    feature_ids = re.findall(r'^###\s+(F-[A-Z]+-\d+)', bdd, re.M)
    check(len(feature_ids) == len(set(feature_ids)), 'BDD Feature ID 存在重复')
    for fid in feature_ids:
        check(bdd.count(fid) >= 2, f'BDD Feature {fid} 在覆盖矩阵或场景标签中未闭环')

    if errors:
        print('FAIL')
        for e in errors:
            print(' -', e)
        sys.exit(1)
    print('PASS')
    print(json.dumps({
        'checks': checks,
        'prd_h1': prd.count('<h1>'), 'prd_whiteboards': prd.count('<whiteboard'), 'prd_tables': prd.count('<table'),
        'ai_h1': ai.count('<h1>'), 'ai_whiteboards': ai.count('<whiteboard'),
        'pdd_page_ids': len(page_ids), 'bdd_features': len(features), 'bdd_scenarios': len(scenarios),
        'tdd_mermaid': tdd.count('```mermaid'), 'sdd_mermaid': sdd.count('```mermaid'), 'sdd_ddl': sdd.count('CREATE TABLE')
    }, ensure_ascii=False, indent=2))