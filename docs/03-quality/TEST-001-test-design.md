---
project_id: zhishanxinli-v2
doc_id: TEST-001
doc_type: TDD-TEST-DESIGN
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 测试负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立测试设计：L0–L5 分层、阈值、数据与证据、与 BDD 的分工
---

# TEST-001 测试设计（自主验证）

> 说明：本项目旧称 `TDD` 已用于《技术设计文档》，因此本「测试设计」使用 doc_id TEST-001，对应 full-chain-dev-docs 的 TDD（测试设计）文档类。

## 1. 测试分层（与 AI 主文档 §6.1 对齐）

| 层 | 范围 | 命令（目标） | 通过标准 | 当前可运行？ |
| --- | --- | --- | --- | --- |
| L0 文档 / 契约自检 | 文档结构、ID、追溯、契约；verify_docs / verify_selfdev / check_matrix | `python3 docs/verify_docs.py`; `python3 docs/verify_selfdev.py`; `python3 docs/03-quality/tools/check_matrix.py …` | 0 error；当前 153 项 PASS + verify_selfdev PASS + 预演 PASS | ✅ 可运行 |
| L1 单元 | 状态机、金额、时长、权限辅助 | `pnpm test:unit` / JUnit 5 / XCTest / Jest | 核心模块行覆盖 ≥80%；状态机分支 100% | ❌ 未实现（无代码） |
| L2 契约 / 集成 | 接口 schema、错误码、权限、幂等；MySQL/Redis | `pnpm test:contract`; `pnpm test:integration` | 涉及接口全部通过；无未声明字段；所有 Feature 至少 1 条集成路径 | ❌ |
| L3 行为流程 | SC 的 Gherkin 用例 + TC-001–100；测试时钟与 Mock 适配器 | `pnpm test:e2e` / `pnpm verify:flow` | 关联 SC 的 TC 全过；回归通过 | ❌ |
| L4 不变量 | INV-01–INV-20 数据库与接口断言；越权、并发、安全 | `pnpm verify:invariants`; 安全自检 | 违例数 0；无高危漏洞 | ❌ |
| L5 视觉 / 端到端人工 | 四端 Token、截图、安全区、可访问性 | `pnpm test:visual` + 人工走查 | PDD §10 全勾选；Token 0 diff | ❌ |

## 2. 用例来源与计数（本批）

- BDD 场景：100 个 SC（SC-001–100），配套 100 条行为 TC（TC-001–100）。
- NFR 用例：34 条（TC-201–234），对应 NFR-001–034；无 BDD 场景，TC 内注明“无 BDD 场景”。
- MATRIX.csv：332 行，所有 result=未执行；0 条 PASS；无 EVD。
- 原 AI 文档的 57 条 legacy TC 不入新矩阵，保留为接口级参考（映射见 IDREG-001）。
- 每个 SC 至少对应 1 条 TC；每个 REQ 有至少 1 条 core=是 的行；--stage frozen 规则预演 PASS（不代表已冻结）。

## 3. 测试数据、时钟与 Mock

- 可注入时钟：支付关单、确认超时、接单超时、服务提醒、自动结束、评价期、超时任务均以时钟驱动，禁 `sleep` 等真实时间。
- 测试数据隔离：每测试独立事务 / 命名空间；种子数据见 AI 主文档 §7.1；金额以整数分。
- 外部依赖 Mock：支付、退款、打款、RTC、推送、短信、对象存储、内容安全、OCR 等均通过适配器替身；不 Mock 被测业务逻辑。
- 固定时钟样例、故障注入（回调重复、超时、断线）可复现；test data 和 expected 在 TC 里给出。

## 4. 通过阈值（与 NFR / 原文一致）

- Critical 场景 100% 通过；任何 INV 违例阻断；无高危漏洞；硬门禁与 TEST 一致（见 NFR-028/029）。
- 测试覆盖阈值：核心模块行覆盖率≥80%；状态机分支 100%；每个 BDD Feature 至少 1 条集成路径通过。
- 性能：按 NFR-017–020 的 P95 阈值 / 测试环境回归基线；性能数据不作为线上 SLA。
- 本轮没有实现，任何「已通过」均不成立；当前状态记录为“未执行”。

## 5. 缺陷 / 失败处理

- 先读失败断言与堆栈；先判实现缺陷、测试缺陷还是规则缺口；不得改宽断言、删失败用例或伪造输出。
- 同因连续 3 轮失败 → 熔断保留证据交人工；契约冲突 → 回 SDD/OpenAPI 登记 DCF；安全 / 权限高危 → 0 次直接升级。
- 失败证据同样保留；EVD 命名 EVD-xxx；证据目录 docs/99-assets/evidence/。

## 6. 当前阻断（不得跳过）

- 无应用代码、无测试脚本 / 测试数据 / 运行环境：L1–L5 无法执行；1.0.0 已加 docs-check CI 与 scripts/verify.sh（仅 L0）。
- API 契约已为字段级草稿（API-001，127 ops / 31 错误码 enum），但未作类型/必填评审、无冻结；L2 仍无法开始。
- 用户未确认冻结与 CLAR；G2–G4 未正式通过。
