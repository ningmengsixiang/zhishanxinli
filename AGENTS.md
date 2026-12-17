# AGENTS.md — 智善心理在线 v2.0 仓库级 AI 执行约定

本文件是所有 AI 编码代理进入本仓库的第一入口。它与 `docs/README.md`、`docs/00-governance/CONST-001.md`、`docs/00-governance/IDREG-001.md`一起生效。

## 0. 当前基线状态（每次工作前先看）

- `spec_version: 1.0.0`，`status: 已冻结`（2026-12-17，用户「全部按建议」）。
- 当前不要开始业务实现，也不得宣称“验收通过 / 已具备自主验收条件”。
- 已就绪：G1 文档包；G2 基线冻结（1.0.0）；G4 验收就绪（文档级）；L0 文档自检可运行。
- 未就绪：G3 契约（schema 类型/必填评审、类型化 DDL）；G5–G7 无应用实现 / 0 EVD。
- 唯一可立即做的事：文档评审、L0 检查、无业务依赖的 M0 工程基线准备。
- 1.0.0 已闭合：WBS 61/61、DCF-001 改号 T-91、API 字段级草稿、DATA schema / PII 候选 / 迁移、api_id 294/332、CI workflow / PR 模板。
- 当前阻断：GAP-001-13/14 的 schema 评审 / 类型化 DDL；GAP-001-17（无应用代码/无 EVD）。
- 已通过 SSH 推送 GitHub main（4a2be5c）。

## 1. 开工前必读（按顺序）

1. `docs/README.md` — 索引。
2. `docs/00-governance/READINESS-001.md` — 是否可开工的结论。
3. `docs/00-governance/GAP-001.md` — 当前差距和状态。
4. `docs/00-governance/CONST-001.md` — 红线 / 非目标 / 质量底线。
5. `docs/00-governance/IDREG-001.md` — 编号规则与旧 ID 映射。
6. 你的任务涉及的上下文包（见 §3）。

## 2. 权威边界与冲突处理

- 未冻结时的内容权威：业务规则 = PRD V2.0；视觉 = PDD + 设计系统；行为 = `docs/03-quality/bdd/*.feature`；技术 = TDD/SDD；执行 = RUNBOOK-001。
- 冻结后的定位优先级（full-chain-dev-docs）：用户确认的冻结基线 > BDD 场景 > 接口契约 > DATA schema > SDD > PDD/UI > PRD 正文。
- 发生冲突时：**停止实现** → 在 `docs/execution/decisions.md` 登记 DCF → 回到权威文档确认 → 升版本（经用户）→ 再改实现。禁止在代码里私自覆盖或“选一个能用”。
- CLAR-001–035 已按用户 2026-12-17「全部按建议」全部确认；DCF-001 改号 T-91-01–05 已确认。

## 3. 四段自主闭环的“最少上下文包”

| 环节 | 至少读取 | 输出 / 门 |
| --- | --- | --- |
| 开发 | CONST-001 + REQ/NFR + 本任务 SC 全文 + 相关 API 片段 + 任务 DoD + （有界面）PDD 页面与状态 | 任务卡写明范围、非目标、验收命令、证据；未冻结任务不得开工 |
| 对照 | 同 spec_version 的 PRD/BDD/接口/SDD/任务 | DIFF-001 缺口清单；P0 清零，P1 清零或用户书面批准 |
| 验收 | MATRIX + 对应 SC + TC + 证据要求 | 逐条 result / evd_id / executor / executed_at；核心必须全绿 |
| 提交 | 本版本变更 REQ/SC、测试与契约结果、PR 模板字段 | 按 SUBMIT-001；默认只开 PR，不自动合并 |

## 4. 编号与追溯规则（强制）

- ID 格式 `<PREFIX>-<三位序号>`；不复用、不重排、不回收；删除标已废止并保留 ID。号段见 `docs/00-governance/IDREG-001.md`。
- 每个实现任务必须绑定：REQ/NFR → SC → TC → 任务（TK / 原 T-）；缺 ID、版本不符、缺验收命令 → 停下来澄清。
- 禁止编造 ID / 字段 / 错误码 / 证据；禁止用自然语言标题替代 ID。
- 版本规则：所有基线文档共用 `spec_version`；矩阵行记录所属版本；工作产物不参与统一版本检查；升版必须写 changelog。
- 当前 `1.0.0` 已冻结（2026-12-17）；冻结后任何修改必须走 CR（CR-001 起）并升版，不得静默改基线。

## 5. 门禁（G1–G7，full-chain-dev-docs）

| 门禁 | 通过条件 | 当前 |
| --- | --- | --- |
| G1 文档包 | 清单确认、规范表有出处、无未分类文档 | 草稿通过 |
| G2 基线 | PRD/约束冻结确认；澄清已评审；版本记录 | 通过（1.0.0 已冻结） |
| G3 契约 | 接口/数据冻结、与场景一致、SDD 完成 | 未通过 |
| G4 验收就绪 | MATRIX 冻结；每个 REQ ≥1 核心 SC；TC 先于代码 | 通过（文档级） |
| G5 对照 | DIFF-001 P0 清零；P1 清零或用户书面批准 | N/A |
| G6 验收 | 核心场景全绿；EVD 可复现 | 未开始（0 EVD） |
| G7 提交 | 版本一致；CI 通过；PR 模板完整；未触发禁止合并 | 未开始 |

## 6. 开发 / 验证时的硬规则

- 先失败测试再实现。测试失败时先读断言与堆栈，分清实现缺陷、测试缺陷、规则缺口；不得删失败用例、放宽断言、mock 被测逻辑、伪造输出。
- 同因连续 3 轮失败 → 熔断保留 3 轮失败证据并交人工；安全 / 权限 / 资金高危 → 0 次直接升级。
- 所有通过 / 失败必须有 EVD（commit/build、环境、时间、执行人、步骤、预期、实际、证据路径）；EVD 文件放 `docs/99-assets/evidence/`；失败证据同样保留。
- 回归：改完先跑受影响 L1/L2，再跑 L3、L4；不得只跑一条用例就结束。
- 证据通过后才可升任务状态；没有 EVD 就写“未执行”。
- 关键时间用统一注入时钟，禁 sleep；金额整数分（*_cent），佣金基点（*_bp）；会话外键 session_id，禁 conversation_id。

## 7. 禁止事项（违反即停止）

- 未冻结 / 未获确认的范围内开始实现，或超范围实现。
- 修改冻结文档不升版、不改 changelog；改测试让结果变绿；删除失败场景 / 证据；编造 EVD / 命令输出。
- 绕过用户门禁 G1–G6（范围、生产数据、资金规则、合规、发布、标准偏差）；自动合并；生产写操作。
- 泄漏个人敏感数据；在日志 / 埋点 / 响应中输出明文手机号、身份证号、银行卡号。

## 8. 状态外置与交接（AI 手册 §5）

- 每次工作前读：`docs/execution/state.json` → `docs/execution/handoff.md` → 当前任务卡（若有）→ 关联文档片段 → 最近失败日志。
- 每完成 / 阻塞一个任务：更新 `docs/execution/state.json`；任务卡写修改文件、命令、结果、遗留；决策写 `docs/execution/decisions.md`；证据放 `docs/99-assets/evidence/`；交接写 `docs/execution/handoff.md`。
- 上下文压缩前必须先把进度写回上述文件。

## 9. 每次收尾前必须跑

```bash
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
```
若结果是 FAIL 或仍有 P0 缺口，不得声称完成。

## 10. 版本记录

- 0.1.0 | 2026-12-17 | 初版：与 0.1.0 自开发文档体系一同建立（草稿，未冻结）


## 11. 1.0.0 变更

- spec_version 1.0.0 草稿；WBS 61/61；DCF-001 → T-91；API-001 字段级草稿；DATA-001-schema.json 与 PII/迁移；MATRIX.api_id 294/332；.github CI / PR 模板 / scripts/verify.sh。
