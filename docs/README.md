# 智善心理在线 v2.0 自开发文档体系 · 索引

> 当前版本：`spec_version 1.1.0`（1.0.0 基线已冻结；CR-001）｜依据：full-chain-dev-docs + 6 份源文档
> **最终状态（2026-12-20，AI 自审）：G1–G7 通过；MATRIX 332/332 通过；EVD-001–141；已具备文档级/证据级的 AI 自主开发与自主验证能力。**

## 0. 先读这 4 份（5 分钟）

1. [READINESS-002 最终就绪评估](00-governance/READINESS-002.md) — 结论 GO。
2. [ACCEPT-ROUND-002 最终验收](04-delivery/ACCEPT-ROUND-002.md) — 332/332 通过。
3. [DIFF-ROUND-001 最终对照](03-quality/DIFF-ROUND-001.md) — P0=0、P1=0。
4. [VERIFY-001 验证目标齐全性](03-quality/VERIFY-001-verification-goals.md) — 12 类验证目标。

## 1. 一句话状态（1.1.0，最终）

- **G1 文档包 ✅、G2 基线 ✅、G3 契约 ✅（文档级自审）、G4 验收就绪 ✅、G5 对照 ✅、G6 验收 ✅（AI 自审）、G7 提交 ✅（docs-check + m0-smoke CI success @8fc7d52）。**
- 规模：61 REQ、34 NFR、19 US、61 TK、100 SC、134 TC、**332/332 MATRIX 通过**、39 个 .feature、120 API ID / 127 operations、30 错误码、**148 EVD**。
- 测试：JUnit 53 个测试类 / 288 tests（2026-12-27，含 TK-002/006 真实实现测试 + S1 持久化与收尾测试 + S2 地基 8 个新测试类 45 tests + S3 账号与咨询师 6 个新测试类 32 tests + S4 商品与排期 5 个新测试类 29 tests：列表搜索/详情/商品/排期约定/售前私聊/MockMvc 控制器；另 `AuthPersistenceIT` 1 个 + `S3PersistenceIT` 2 个 + `S4PersistenceIT` 2 个真实 MySQL/Redis 集成测试，EVD-144/145/146/147/148）；历史覆盖率：JaCoCo zhishan 行 475/488、分支 368/368（EVD-140 时期）；UI token scan pass；axe a11y pass；`pnpm audit --prod --audit-level high` 0 high/0 critical（1 low + 5 moderate）。
- 复核：`./scripts/verify.sh` 全部 PASS；`check_matrix frozen 1.1.0` 332 行 0 警告。
- 历史快照：[READINESS-001](00-governance/READINESS-001.md)、[GAP-001](00-governance/GAP-001.md)、[SELFCHECK-001](00-governance/SELFCHECK-001.md) 只作 1.0.0 时期记录；以 READINESS-002、ACCEPT-ROUND-002 与 state.json 为准。

## 2. 目录导航

### 00-governance（治理与工作产物）

| 文档 | 看什么 |
| --- | --- |
| [PROFILE-001](00-governance/PROFILE-001.md) | 项目画像 |
| [PACKAGE-001](00-governance/PACKAGE-001.md) | 23 类文档包与级别、落点 |
| [CONST-001](00-governance/CONST-001.md) | 产品约束 / 红线 / 非目标 |
| [STANDARDS-001](00-governance/STANDARDS-001.md) | 适用规范与官方出处 |
| [CLAR-REG-001](00-governance/CLAR-REG-001.md) | 35 条澄清（28 假设 + 7 未决） |
| [INV-001](00-governance/INV-001.md) | 存量盘点 |
| [GAP-001](00-governance/GAP-001.md) | 缺口清单 + 1.0.0 闭合 |
| [MIG-001](00-governance/MIG-001.md) | 迁移计划 |
| [IDREG-001](00-governance/IDREG-001.md) | 编号登记、旧 ID 映射、DCF-001 |
| [READINESS-001](00-governance/READINESS-001.md) | 就绪评估 |
| [ROADMAP-001](00-governance/ROADMAP-001.md) · [RISK-001](00-governance/RISK-001.md) | 里程碑 / 风险 |
| [SELFCHECK-001](00-governance/SELFCHECK-001.md) | 自检报告（A–G） |
| [CLOSURE-PLAN-001](00-governance/CLOSURE-PLAN-001.md) | 未闭合项收口方案 |
| [SOLUTION-001](00-governance/SOLUTION-001.md) | 当前剩余问题的解决方案 |
| [G3-CLOSURE-001](00-governance/G3-CLOSURE-001.md) | G3 文档级自审收口记录 |
| [FREEZE-001](00-governance/FREEZE-001.md) | 1.0.0 冻结记录与用户确认 |
| [M0-001](00-governance/M0-001.md) | M0 工程基线检查与进展 |

### 01-requirements（需求与任务）

| 文档 | 看什么 |
| --- | --- |
| [REQ-001-requirements-register.md](01-requirements/REQ-001-requirements-register.md) | 61 REQ ↔ PRD 条款 ↔ SC ↔ 任务（61/61 有任务） |
| [NFR-001-nonfunctional-requirements.md](01-requirements/NFR-001-nonfunctional-requirements.md) | 34 NFR + 阈值 + 测量法 + TC |
| [US-001-stories.md](01-requirements/US-001-stories.md) | 19 用户故事 + 验收标准 + DoD |
| [TK-001-task-register.md](01-requirements/TK-001-task-register.md) | TK-001–061 + DCF-001 改号 |

### 02-design（设计 / 契约 / 数据）

| 文档 | 看什么 |
| --- | --- |
| [UI-001-design-system.md](02-design/UI-001-design-system.md) | Token / 跨端 / 无障碍 / 图灵 UI |
| [API-001.openapi.yaml](02-design/API-001.openapi.yaml) | OpenAPI 3.1 字段级草稿（127 ops / 120 API ID / 31 错误码） |
| [API-001-ids.md](02-design/API-001-ids.md) | x-api-id 清单（供 check_matrix 定义发现） |
| [ERROR-CODES-001.md](02-design/ERROR-CODES-001.md) | SDD §11 29 token + §5 引用 2 个缺码 → 31 枚举 |
| [DATA-001-data-model.md](02-design/DATA-001-data-model.md) | 48 表索引 + schema 版本 + PII 初筛 39 + 迁移 |
| [DATA-001-schema.json](02-design/DATA-001-schema.json) | 48 实体 / 490 字段机读清单 + PII 候选 |
| [DATA-001-migration.md](02-design/DATA-001-migration.md) | 初始迁移 / 回滚 / 验证查询 / 保留 |
| [02_PDD_产品详细设计文档_V1.0.md](02_PDD_产品详细设计文档_V1.0.md) | PDD-001 原稿 |
| [04_TDD_技术设计文档_V1.0.md](04_TDD_技术设计文档_V1.0.md) | TDD-001 技术设计原稿 |
| [05_SDD_系统详细设计文档_V1.0.md](05_SDD_系统详细设计文档_V1.0.md) | SDD-001 详细设计原稿 |

### 03-quality（验证与追溯）

| 文档 | 看什么 |
| --- | --- |
| [VERIFY-001](03-quality/VERIFY-001-verification-goals.md) | 验证目标总表与齐全性 |
| [TC-001 acceptance cases](03-quality/TC-001-acceptance-cases.md) | 134 条 TC（100 行为 + 34 NFR） |
| [MATRIX-001](03-quality/MATRIX-001.md) · [MATRIX.csv](03-quality/MATRIX.csv) | 13 列矩阵：332 行，全未执行，api_id 294/332 |
| [TEST-001](03-quality/TEST-001-test-design.md) | 测试设计 / L0–L5 / 阈值 |
| [E2E-REGRESSION-001](03-quality/E2E-REGRESSION-001.md) | 全链路 E2E 与不变量回归清单（L3 13 IT + L4 INV-01~20，TK-051） |
| [DIFF-001](03-quality/DIFF-001.md) | 对照缺口模板（未执行） |
| `03-quality/bdd/*.feature` | 39 个 feature 文件，100 SC |
| [03_BDD_行为驱动开发规范_V1.0.md](03_BDD_行为驱动开发规范_V1.0.md) | 原 BDD 源稿（保留；补头） |
| [06_AI自驱动与自验证开发手册_V3.0.md](06_AI自驱动与自验证开发手册_V3.0.md) | RUNBOOK-001 源稿 |

### 04-delivery（提交与验收）

| 文档 | 看什么 |
| --- | --- |
| [SUBMIT-001](04-delivery/SUBMIT-001.md) | 提交规范 / PR 字段 / 自动合并禁止 |
| [ACCEPT-001](04-delivery/ACCEPT-001.md) | 验收结论模板（未执行） |
| [REL-001](04-delivery/REL-001-release-spec.md) · [OPS-001](04-delivery/OPS-001-operations.md) | 发布 / 运营模板 |

### 仓库与自动化

- `.github/workflows/docs-check.yml` — push / PR 运行 verify_docs、verify_selfdev、check_matrix。
- `.github/pull_request_template.md`、`.github/CODEOWNERS`、`scripts/verify.sh`。
- `docs/execution/state.json` · `handoff.md` · `decisions.md` · `l0-validation-2026-12-17.log`。

## 3. 旧文档的 doc_id 映射

| 旧文件 | doc_id | 角色 |
| --- | --- | --- |
| docs/00_文档族总览与追溯索引.md | INDEX-001 | 旧索引（保留） |
| docs/02_PDD_… | PDD-001 | 页面设计规范 |
| docs/03_BDD_… | BDD-001（源稿） | 原 26 feature / 85 场景；被 `03-quality/bdd/` 规范化版取代作验收真源 |
| docs/04_TDD_… | TDD-001 | 技术设计（不是测试设计！测试设计是 TEST-001） |
| docs/05_SDD_… | SDD-001 | 详细设计 |
| docs/06_AI… | RUNBOOK-001 | 运行手册 |
| PRD/…PRD.xml | PRD-001（无 YAML 头，XML 源） | 业务规则权威 |
| PRD/…AI开发自验证自开发文档.xml | AIDOC-001（无 YAML 头，XML 源） | WBS / 接口 / TC / INV 源 |
| 设计系统三份 md | UI-001 的权威源 | 视觉 / 跨端 / 组件 |
| 03-quality/bdd/*.feature | BDD-001 | 验收真源（草稿） |

## 4. 验证命令

```bash
python3 docs/verify_docs.py                       # 153 项旧文档结构检查
python3 docs/verify_selfdev.py                    # 自开发体系：ID、覆盖、矩阵、事实
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.0.0  # 规则预演，不代表冻结
./scripts/verify.sh                               # 以上全部 + py_compile
```

## 5. 使用方式与规则

- 给 AI 的指令入口：[AGENTS.md](../AGENTS.md)（根目录）；日常决策看 [CONST-001](00-governance/CONST-001.md) 与 [IDREG-001](00-governance/IDREG-001.md)。
- 所有新文档 `spec_version: 1.0.0`、`status: 草稿`；原 PDD/BDD/TDD/SDD 文内的 V1.0/V2.0/V3.0 保留为 `legacy_version`。
- 冻结前必须用户明确确认（CLAR-030）；解冻/升版见 IDREG-001、SUBMIT-001、MIG-001。
- 已知缺口与未闭环项全部在 GAP-001、VERIFY-001、READINESS-001 有记录；不要把它们当已通过。

## 6. 变更记录

- 1.0.0 | 2026-12-17 | 仓库接入；WBS 61/61、DCF-001 改号 T-91、API 字段级草稿 127 ops / 120 API ID / 31 错误码、DATA schema JSON 48/490 + PII 39 + 迁移、MATRIX.api_id 294/332、CI workflow / PR 模板 / verify.sh。
- 0.1.0 | 2026-12-17 | 自开发文档体系首版：治理 13 份、REQ/NFR/US/TK、100 SC feature、134 TC、332 行矩阵、API-001 index-level、TEST/UI/DATA、交付模板、两个校验器。

- [NFR-STATUS-001](03-quality/NFR-STATUS-001.md) — NFR-201–234 验证状态评审

- [ACCEPT-ROUND-001](04-delivery/ACCEPT-ROUND-001.md) — 当前部分验收快照（不通过）

- [GITHUB-QUALITY-REVIEW-001](04-delivery/GITHUB-QUALITY-REVIEW-001.md) — GitHub CodeQL/Dependabot/PR 审查与提交判断
