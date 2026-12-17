---
project_id: zhishanxinli-v2
doc_id: CLOSURE-PLAN-001
doc_type: CLOSURE-PLAN
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 针对 0.2.0 未闭合项给出可执行方案：决策、G3 收口、M0→M8 验证闭环与优先级
---

# CLOSURE-PLAN-001 未闭合项收口方案

> 对应基线：spec_version 1.0.0（草稿）；依据：READINESS-001（1.0.0）、GAP-001 §4、VERIFY-001 §4、CLAR-REG-001。
> 原则：不伪造证据，不把推导草稿写成已评审契约；先做可验证的最小闭环。

## 0. 尚未闭合项一览（按依赖排序）

| 编号 | 未闭合项 | 当前状态 | 为什么卡住 | 方案 |
| --- | --- | --- | --- | --- |
| U-01 | G2 用户冻结（CLAR-030） | 1.0.0 草稿；未确认 | 只能用户明确确认；AI 不得自动冻结 | 用户一次回复确认 → 升 1.0.0 并冻结（WP-0） |
| U-02 | G3-API 契约评审 | 字段级草稿；io 摘要推导；31 错误码 enum | 字段类型/必填/逐接口错误码未评审；2 个错误码重叠 | WP-1：API 评审 + schema 契约测试 + 错误码定稿 |
| U-03 | G3-DATA 类型化 schema / 迁移 | 48 表 490 字段 JSON；PII 候选 39；迁移未执行 | SDD 3.2 无 SQL 类型；未连数据库；PII 未法务确认 | WP-2：补类型化 DDL → 测试库执行 → 验证查询 → PII 确认 |
| U-04 | 0 条执行 / 0 EVD / 无应用代码（G5–G7） | MATRIX 332 行全未执行 | 尚未建应用工程、测试环境与用例实现 | WP-3：M0 工程基线 → 垂直切片 → 逐条 EVD → 回填 MATRIX → ACCEPT |
| U-05 | CLAR-031 NFR 阈值是否作为验收基线 | 未决 | TDD §8 原文是“设计假设，需压测校准” | 先按原文阈值立为验收目标；压测后走 CR 修订（WP-0 默认采纳） |
| U-06 | CLAR-032 WCAG 2.2 AA 是否采用 | 未决 | PDD §8 未引用 WCAG | 建议采用 AA + 指定页面范围/工具（WP-0 默认采纳） |
| U-07 | CLAR-033/034 补 15 SC 与 @req 映射 | 未决 | 需产品/测试确认语义 | 建议确认；否则 14 个 REQ 无场景、G4 不通（WP-0） |
| U-08 | CLAR-029 / DCF-001 追认 | 已按建议改号 T-91-01–05；待追认 | 文档未把 CLAR 状态回写为已解决 | 用户追认；同时把 CLAR 状态及写回状态改正（WP-0） |
| U-09 | GAP-001-24 两个错误码语义重叠 | AUTH_RATE_LIMITED vs COMMON_RATE_LIMITED | SDD §5 与 §11 两处写法不同 | 保留 §11 的 COMMON_RATE_LIMITED；AUTH_RATE_LIMITED 标 deprecated 别名，后端统一签发前者（WP-1） |
| U-10 | GAP-001-08 旧 57 条 legacy TC 未闭环 | 57 条 legacy 只作参考 | 43 条未被 BDD 引用；6 条未被任务引用 | 在 docs/03-quality/LEGACY-TC-MAP-001.md 给旧 TC 建 → SC/TC 的弃用或映射表；不进入新 MATRIX tc_id（WP-1，P1） |
| U-11 | 4 行 api_id 为空 | 294/332 已填；REQ-001 3 行 + REQ-033 1 行 | 设计/反馈类任务没有 API | 确认 4 行为 N/A 并在 MATRIX-001 列说明；34 NFR 行本来无 api_id；不强行编造（WP-1） |
| U-12 | CLAR-035 表述过期 | 仍写“API-001 仅为索引级” | 1.0.0 已升字段级草稿 | 改写为“是否接受字段级草稿作为冻结候选”（WP-0） |

## 1. 先给用户的 1 次确认（最省事的入口）

建议你一次回复以下 6 项（默认值都已写好在括号里，可直接说“全部按建议”）：
1. **CLAR-030**：是否把 spec_version 1.0.0 冻结为 1.0.0（并发布 tag）？
2. **CLAR-029**：追认 T-91-01–05 改号（默认：追认）。
3. **CLAR-033/034**：接受 15 个补全 SC 与 @req 语义映射（默认：接受）。
4. **CLAR-031**：采用 TDD §8 的 P95/容量为验收阈值，压测后可走 CR 修订（默认：采用）。
5. **CLAR-032**：采用 WCAG 2.2 AA（默认：采用；范围=用户端/咨询师端核心页 + 运营后台关键表单）。
6. **错误码**：保留 COMMON_RATE_LIMITED 为规范码、AUTH_RATE_LIMITED 标 deprecated（默认：这样合并）。

如果你只确认第 1 项：就可以进入 1.0.0 冻结，但仍只能做 M0，不能宣称验收通过；其余项按默认值写入，并在下一次 CR 前可用于评审。

## 2. 工作包与验收出口（按依赖顺序）

### WP-0 冻结与决策回写（0.5–1 天，主要等用户确认）
- 输入：用户对 §1 的回复。
- 步骤：① 把 CLAR-029/030/031/032/033/034/035 状态 / 写回状态更新；② spec_version 全量 1.0.0→1.0.0、status→已冻结、写入冻结日期；③ 重跑 verify_docs / verify_selfdev / check_matrix --stage frozen --version 1.0.0；④ 打 git tag v1.0.0-docs，push。
- 出口：G2 通过（用户确认 + 冻结记录）；G4 冻结；变更从此刻起走 CR。
- 产出：变更后的 README / IDREG / SELFCHECK / GAP / CHANGELOG / version tag。

### WP-1 G3-API 契约定稿（2–3 天，架构主导）
- 输入：API-001（127 ops / 120 API ID / 31 错误码）、SDD §5 的 13 个示例段落、SDD §11、ERROR-CODES-001。
- 步骤：
  1. **字段定稿**：为 127 个 operation 逐项确定 request/response 的字段名、类型、必填、枚举、分页结构；与 SDD §5 示例对齐；不确定时登记 CLAR，不猜。
  2. **错误码定稿**：逐 operation 列出可返回错误码；合并 AUTH_RATE_LIMITED（deprecated 别名）→ COMMON_RATE_LIMITED；补 AUTH_ACCOUNT_CANCELED 至 §11 来源注记；更新 ErrorCode enum 与 ERROR-CODES-001。
  3. **验证接入**：接 OpenAPI 校验器（OpenAPI 3.1 validator）+ schema 样例；在 CI 增加 openapi-lint。
  4. **api_id 空白**：确认 REQ-001 的 3 行与 REQ-033 的 1 行为 N/A（设计 / 反馈类），在 MATRIX-001 记录；34 行 NFR 原本无 api_id。
  5. **旧 TC 归档**：LEGACY-TC-MAP 每一条 legacy TC 标 “mapped / deprecated / superseded”，不修改新 MATRIX 的 tc_id。
- 出口：G3-API 通过（评审记录 + OpenAPI validator 0 error；schema 可作为 1.0.0 冻结附件）。
- 产出：API-001 v1.0 候选、ERROR-CODES-001 修订、LEGACY-TC-MAP-001、评审签名（在 GAP-001 写回）。

### WP-2 G3-DATA 类型化 DDL 与迁移演练（2–3 天，架构 / 数据主导）
- 输入：DATA-001-schema.json（48 表 490 字段）、SDD §3.1–3.3、DATA-001-migration.md、PII 候选 39。
- 步骤：
  1. 为 48 表生成类型化 DDL（每列 type / null / default / 索引 / 唯一约束；使用 SDD 的通用约定：BIGINT、VARCHAR、DATETIME(3)、*_cent 整数等）。
  2. 在临时 MySQL 8（docker）建库执行 sql/base → sql/full；保存 SQL、退出码、表数 48、关键唯一索引查询结果。
  3. 回滚演练：按 DATA-001-migration 的回滚路径执行一次；保存日志。
  4. PII 39 逐项给安全/法务确认：加密方式、脱敏展示、访问审计、保留期限；未确认的标注保留。
  5. 更新 schema JSON（字段类型）、DATA-001 docs → 记录 EVD-001（或先执行记录）。
- 出口：G3-DATA 通过：DDL 在测试库执行成功、回滚可重复、PII 复核清单有结论。
- 产出：migration SQL 文件、执行日志 / EVD、schema v0.2.1 或 v1.0.0。

### WP-3 M0 工程基线 → 第一条垂直切片（3–5 天到首条 EVD）
1. **M0 工程基线**：从 turing-single-admin 派生后端 / 前端结构；建 MySQL/Redis dev compose；装 JUnit/Vitest/Playwright；CI 加实际测试 job。
2. **首个垂直切片**：从 M1 的 SC-001…SC-006（登录/注销）或 SC-009（下单）取小切片，运行 TC-001…，产出真实 EVD-001。
3. **执行回填**：把 EVD 写进 MATRIX 的 evd_id / executor / executed_at / result；保留失败原样（若失败，写 failure_reason + DIFF-001 行）。
4. **DIFF-001 对照**：有实现后执行差集，P0 清零；再把 G6 的 ACCEPT-001 用于签署。
- 出口里程碑：M0 exit gate → M1 的第一条核心 TC 通过并得到 EVD。
- 之后按 ROADMAP M1→M8、AI 主文档 §8.2 Gate 继续；每阶段必须回填 EVD，才是真正的“AI 自主验证”。

## 3. 依赖顺序（关键路径）

用户确认（CLAR-030 等 6 项）→ WP-0 冻结 1.0.0（G2 通过）→ WP-1 API 定稿 ∥ WP-2 DATA 类型化 & 迁移 → G3 通过 → G4 冻结 → WP-3 M0 工程基线 → M1 首条 TC 执行 + EVD-001 → DIFF-001 → ACCEPT-001（G5–G7）。

## 4. 时间与优先级建议

| 阶段 | 内容 | 依赖 | 估时 | 建议优先级 |
| --- | --- | --- | --- | --- |
| P0 | WP-0 用户确认 / 冻结 1.0.0 | 用户回复 | 0.5–1 天 | 最先 |
| P0 | WP-1 API 契约定稿 | WP-0 | 2–3 天 | 并行开始 |
| P0 | WP-2 DATA 类型化 DDL + 迁移演练 | WP-0 | 2–3 天 | 并行开始 |
| P0 | WP-3 M0 工程基线 + 首条 EVD | G3 基本通过 | 3–5 天 | 接着做 |
| P1 | 旧 TC 映射、错误码别名清理、4 行 api_id N/A | WP-1 | 0.5 天 | 与 WP-1 同做 |
| P1 | 之后按 ROADMAP M1→M8 | WP-3 | 迭代 | 按 Gate |

## 5. 每个未闭合项对应谁、完成标准

| 未闭合项 | 负责角色 | 需要谁 | 完成标准 |
| --- | --- | --- | --- |
| U-01 冻结 | 项目负责人 | 用户 | CLAR-030 已确认；status 已冻结；1.0.0 tag |
| U-02 API 契约 | 架构 | 架构 + 测试 | OpenAPI validator 0 error；127 ops 有类型 / 必填 / 错误码；专家签署 |
| U-03 DATA | 数据架构 | 架构 + 安全 / 法务 | 48 表类型化 DDL 执行成功、回滚演练通过、PII 复核完成 |
| U-04 执行 / EVD | 全体 | 技术负责人 | 首个 TC 有 EVD-001；MATRIX 有真实 result；DIFF P0 清零 |
| U-05 NFR 阈值 | 架构 / 测试 | 产品 | CLAR-031 确认或 CR 修订 |
| U-06 WCAG | 设计 | 产品 / 设计 | CLAR-032 确认；检查清单与工具确定 |
| U-07 补 SC / 映射 | 产品 / 测试 | 产品 | CLAR-033/034 已确认，写入 1.0.0 基线 |
| U-08 改号追认 | 技术管理 | 用户 | CLAR-029 已确认；DCF-001 关闭 |
| U-09 错误码重叠 | 架构 | 架构 / 后端 | 保留 COMMON_RATE_LIMITED；AUTH_RATE_LIMITED deprecated；CLAR 回写 |
| U-10 legacy TC | 测试 | 测试 | LEGACY-TC-MAP-001 每条有 mapped/deprecated/superseded |
| U-11 4 行 api_id 空 | 测试 / 架构 | 测试 | MATRIX-001 记录 4 行为 N/A；不编造 API |

## 6. 明确不做 / 不再追求的事项

- 不再为“填满”matrix 的 api_id 而编造不存在的 API：34 NFR + 4 行 N/A 就保持空，并在 MATRIX 说明。
- 不用假证据填充 0 EVD；没有实际运行前，result 保持未执行。
- 不自动冻结、不自动合并、不在未确认前宣称可验收通过。

## 7. 下一步（给用户）

只需要回复一句：**“全部按建议，确认冻结 1.0.0”**（或逐项选择）。之后按 WP-0 → WP-1/WP-2 → WP-3 执行，第一步是把 1.0.0 冻结为 1.0.0 并打 tag。
