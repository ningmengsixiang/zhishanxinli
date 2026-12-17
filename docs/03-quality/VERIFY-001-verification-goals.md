---
project_id: zhishanxinli-v2
doc_id: VERIFY-001
doc_type: VERIFY-GOALS
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 测试负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 回答“各项验证目标是否齐全”：列 12 类验证目标、逐项齐全性判定、计数快照与未闭合项
---

# VERIFY-001 验证目标总表与齐全性核对

## 0. 一句话结论

- **已验证目标的定义链已成形**：REQ 61 → SC 100 → TC 134 → MATRIX 332 行；NFR 34 全部有阈值 + TC；frozen 规则预演 PASS。
- **1.0.0 改善**：WBS 61/61 有任务；MATRIX.api_id 已回填 294/332（34 NFR 无接口、REQ-001/033 4 行无 API）；API-001 字段级草稿（127 ops / 120 API ID / 31 错误码 enum）；DATA 48 表 490 字段 JSON + PII 候选 39 + 迁移设计；CI docs-check 已定义。
- **但仍不能打勾**：① G3 schema 由 io 摘要推导（未评审/未冻结）且 DATA 缺类型化 DDL；② 0 条执行、0 EVD、无应用代码；③ G2 未获用户冻结确认；④ 已通过 SSH 推送 GitHub main（4a2be5c）。
- 建议结论：**文档级验证目标齐全度 = 结构齐全（待确认）；执行级验证目标齐全度 = 未开始。现阶段不得声称“可以自主验收通过”。**

## 1. 12 类验证目标（VGT）

| 编号 | 验证目标 | 定义 / 阈值 | 规模与证据 | 当前状态 |
| --- | --- | --- | --- | --- |
| VGT-01 | 需求基线完整 | 每条 REQ 可验证、有优先级、来源 PRD；61/61 有 US；NFR 有阈值 | REQ-001–061；NFR-001–034；US-001–019 | ✅ 草稿；待冻结 |
| VGT-02 | 行为场景覆盖 | 每个 REQ ≥1 核心 SC；每个 SC 唯一对应一个 Gherkin Scenario | SC-001–100；39 个 .feature；61/61 REQ 有 SC | ✅ 草稿；15 个新 SC 待确认（CLAR-033） |
| VGT-03 | 验收用例完备 | 每个 SC ≥1 TC；TC 有来源、前置、步骤、预期、证据要求 | TC-001–100（SC）；TC-201–234（NFR） | ✅ 草稿 |
| VGT-04 | 追溯完整性 | 13 列矩阵；无悬挂；每 REQ 至少 1 条 core=是；同版本无重复 | MATRIX.csv 332 行；check_matrix draft/frozen 预演均 PASS | ✅ 结构通过；未冻结 |
| VGT-05 | 非功能阈值 | 34 条 NFR 有可判定阈值、测量方法、来源、TC | NFR-001–034 → TC-201–234 | ✅ 已定义；阈值待 CLAR-031/032 |
| VGT-06 | 不变量与并发 | INV-01–20；并发/幂等/状态机断言 0 违例 | AI 主文档 §6.3；SC-010/012/069；NFR-033 | ⚠️ 原稿有定义；未接入自动化 |
| VGT-07 | 接口契约 | operation 有 x-api-id；请求/响应 schema、错误码穷举；与 SC 一致 | API-001 字段级草稿：127 ops / 120 API ID / 120 x-api-id / 31 错误码 enum / 127 default ErrorResponse；api_id 294/332 | ⚠️ schema 为摘要推导、未冻结；不满足 G3 |
| VGT-08 | 数据与迁移 | schema 版本、字段约束、索引、迁移回滚、PII、保留 | DATA-001-schema.json（48 表/490 字段）；PII 候选 39；migration 草案 | ⚠️ 字段类型 DDL 缺、未执行、未冻结 |
| VGT-09 | UI / 品牌 / 无障碍 | Token 0 diff；PDD §10 走查；触控、字号、对比度；跨端安全区 | UI-001；SC-083–085；NFR-026/027/028 | ⚠️ 未实现未验证；WCAG 目标待 CLAR-032 |
| VGT-10 | 安全与合规 | 隐私前置、脱敏、审计只追加、调阅受控、双人复核、危机干预、留存 | NFR-001–016；SC-041/071–074；INV-13–18 | ⚠️ 规则齐全，法务口径未确认 |
| VGT-11 | 执行与证据 | 每条通过/失败有 EVD、executor、executed_at；可复现；G5–G7 | 当前 result=未执行 332/332；EVD 0 | ❌ 未开始（无应用代码，CI 仅 L0） |
| VGT-12 | 文档一致性门禁 | 版本一致、无悬挂、结构自检、文档变更留痕 | verify_docs 153 PASS；verify_selfdev；check_matrix | ✅ L0 可运行；其他层未接线 |

## 2. 计数快照（1.0.0 草稿，2026-12-17）

| 指标 | 数量 |
| --- | ---: |
| REQ（需求） | 61 |
| NFR（非功能需求） | 34 |
| US（用户故事） | 19 |
| SC（场景） | 100（原 85 + 补 15） |
| TC（验收用例） | 134（100 行为 + 34 NFR） |
| MATRIX 行 | 332（298 REQ 关联行 + 34 NFR 行） |
| MATRIX 中 core=是 / 否 | 298 / 34 |
| MATRIX 中 result=未执行 | 332（通过 0 / 失败 0 / 阻塞 0） |
| EVM / EVD 证据 | 0（尚无 EVD 文件） |
| 原始 BDD Feature / Scenario | 26 / 85 |
| 新规范化 feature 文件 | 39（26 原 + 13 新） |
| 原始 legacy TC | 57（不入新矩阵） |
| WBS 任务 → TK（1.0.0） | 61（53 原 + 3 业务新增 + 5 T-91 专项；含 3 T-90 E2E 专项） |
| REQ 有 WBS 任务 | 61 / 61 |
| MATRIX.api_id 已回填 | 294 / 332（34 NFR + 4 REQ-001/033 行无 API） |
| API 错误码 enum | 31（SDD §11 的 29 + §5 引用的 2） |
| 接口表 100 行 → operations / API ID | 127 / 120 |
| CLAR | 35（28 假设 + 7 未决） |
| 配置键 | 69 |
| 旧 verify_docs 检查 | 153 PASS |

## 3. 齐全性逐项核对（可勾选）

| # | 齐全性条件 | 判定 | 依据 |
| --- | --- | --- | --- |
| 1 | 每条需求有稳定 ID、优先级、来源 | ✅ | REQ-001–061，REQ-001-requirements-register.md |
| 2 | 每条 NFR 有阈值与测量方式 | ✅ | NFR-001–034，NFR-001-nonfunctional-requirements.md |
| 3 | 每个 REQ 有至少 1 条核心 BDD 场景 | ✅ | 100 SC；MATRIX core=是 |
| 4 | 每个 SC 至少 1 条 TC | ✅ | TC-001–100 同尾号；0 无 TC 的 SC |
| 5 | 每条 TC 有前置 / 步骤 / 预期 / 证据要求 | ✅（字段齐全，未执行） | TC-001 |
| 6 | 每个 NFR 有 TC 并注明无 BDD 场景 | ✅ | TC-201–234 均写“无 BDD 场景” |
| 7 | 每条 REQ 有 US | ✅ | US-001–019 |
| 8 | 每个 operation 有 x-api-id 且被矩阵引用 | ✅ 半项（294/332） | x-api-id 120/120 ✅；matrix.api_id 294/332；34 NFR 无接口、4 行 REQ-001/033 无 API |
| 9 | 契约 schema / 错误码穷举 | ⚠️ 部分 | API-001 字段级草稿（127 ops / 31 enum / default ErrorResponse）；schema 推导未评审、逐接口错误码映射未做 |
| 10 | 每个 SC 有可执行测试或明确手工路径 | ⚠️ 仅定义 | Gherkin + TC 已写；无 test runner / 环境 |
| 11 | 每条通过/失败有 EVD、executor、executed_at | ❌ | 0 执行，result 全未执行 |
| 12 | 基线冻结（用户确认） | ❌ | status=草稿；CLAR-030 未决 |
| 13 | 版本一致（文档/矩阵同 spec_version） | ✅（草稿） | 1.0.0，YAML 头与矩阵行一致 |
| 14 | 无悬挂 ID（frozen 规则） | ✅ 预演 | `check_matrix.py --stage frozen --version 1.0.0` → 通过：332 行 0 警告 |
| 15 | 每个 REQ 有 WBS 任务 | ✅ | 61 / 61（GAP-001-11 已闭合） |

## 4. 未闭合项（必须阻断“齐全”声明）

| 项 | 影响 | 责任 | 处理 |
| --- | --- | --- | --- |
| API schema 推导 / 类型 / 必填未评审 | G3 未过 | 架构 + 测试 | 按 SDD §5 与示例定字段、错误码；评审后冻结 |
| DATA 缺类型化 DDL、迁移未执行 | G3 未过 | 架构 + 数据 | 在 M0 生成 DDL、测试库执行并留 EVD |
| 34 NFR 阈值来源需确认 | 验收不可执行 | 产品 + 架构 | CLAR-031、CLAR-032 |
| 0 执行 / 0 EVD / 无应用代码 | G6 未过 | 全体 | M0 后按 TC 执行并写 EVD |
| 冻结未确认 | G2/G4 未过 | 用户 | 回复 CLAR-030 的确认 |
| 2 个错误码语义重叠 | 契约不一致 | 架构 | AUTH_RATE_LIMITED vs COMMON_RATE_LIMITED（GAP-001-24） |

## 5. 怎么跑当前可运行的验证

```bash
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.0.0   # 仅规则预演，不代表已冻结
```

说明：前两条只依赖 Python 标准库，可在当前环境立即运行；frozen 预演通过 ≠ 用户已冻结；必须 user-confirm CLAR-030 后才能改状态为已冻结、升 1.0.0。
