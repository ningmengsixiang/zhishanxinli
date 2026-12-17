---
project_id: zhishanxinli-v2
doc_id: READINESS-001
doc_type: READINESS
spec_version: 0.2.0
status: 草稿
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 0.2.0 | 2026-12-17 | 第二轮重新评估：WBS 缺口、T-90 冲突、api_id、G3 字段级契约/数据、CI 已改善；仍未冻结、未执行
  - 0.1.0 | 2026-12-17 | 首次评估 AI 自主开发 / 自主验证条件
---

# READINESS-001 AI 自主开发 / 自主验证条件评估（0.2.0）

> 评估对象：智善心理在线 v2.0 文档基线 `spec_version 0.2.0`（草稿）。评估日：2026-12-17。依据：full-chain-dev-docs 严格档自检 + 机器校验。

## 0. 结论（直接回答）

**问：现在是否具备 AI 自己开发、AI 自己验证的条件？**

**答：还不能无条件说“具备”。** 但比 0.1.0 前进了：WBS 缺口与 T-90 编号冲突已闭合；API 契约升到字段级草稿（127 ops / 120 API ID / 31 错误码）；DATA 有 48 表 490 字段机读清单、PII 候选 39 与迁移设计；MATRIX.api_id 已回填 294/332；仓库已有 CI / PR 模板 / verify.sh。

**仍不能进入全量开发或以“自主验收通过”自居的前置：**
1. **用户冻结**：CLAR-030 未确认；当前是 0.2.0 草稿。
2. **G3 契约仍不是可冻结契约**：字段 schema 由 io 摘要推导，字段类型 / 必填 / 每个 operation 的错误码映射未评审；DATA 只给字段清单没有 SQL 类型化 DDL；迁移未执行。
3. **执行证据仍为 0**：无应用代码；本地 git commit 0a84132 已建（已 push main 4a2be5c）；npm/pnpm 测试脚本未落地；MATRIX 332 行全 `未执行`、0 EVD。
4. ✅ 已解决：通过 SSH（GitHub 用户 ningmengsixiang）推送 main 成功：4a2be5c。

**可以现在做**：文档评审；L0 自检（verify_docs + verify_selfdev + check_matrix 预演）；无业务依赖的 M0 工程基线：建 git 仓库 / 落地 CI 与测试骨架。**不要在 G2 / G3 / G4 冻结前放行业务实现或写“通过”。**

## 1. 0.2.0 相比 0.1.0 的闭合

| 项 | 0.2.0 | 0.2.0 |
| --- | --- | --- |
| WBS 无任务的 REQ | 8 条 | 0（新增 T-30-07 / T-40-05 / T-80-06；补挂 3 个已有任务） |
| T-90-01~03 编号冲突 | 未决（DCF-001） | 按建议改号：§13.7 → T-91-01–05；T-90 归还 E2E；TK-001–061 |
| 任务总数 / 优先级 | TK-001–061，P0 50/P1 11 REQ | TK-001–061，REQ 优先级 P0 56/P1 5 |
| API 契约 | 索引级，无 schema | 字段级草稿：127 ops / 120 API ID / 120 x-api-id / 31 error-code enum / 127 default ErrorResponse / 66 requestBody / 56 200 schema 属性 |
| MATRIX.api_id | 0 / 332 | 294 / 332（34 NFR 无接口 + REQ-001/033 4 行无 API） |
| DATA | 只有索引 | DATA-001-schema.json 48 表/490 字段；PII 候选 39；迁移/回滚/验证查询草案 |
| 错误码 | 未核对 | ERROR-CODES-001：SDD §11 29 token + SDD §5 引用的 2 码 = 31 枚举；2 个待确认 |
| CI / 仓库 | 无 | .github/workflows/docs-check.yml、PR 模板、CODEOWNERS、scripts/verify.sh；已 push main；GitHub Actions docs-check 已跑通（run 49998828480 success） |

## 2. 门禁评估（full-chain-dev-docs G1–G7）

| 门禁 | 0.2.0 | 0.2.0 | 结论依据 |
| --- | --- | --- | --- |
| G1 文档包 | ✅ 草稿 | ✅ 草稿 | 9 类必出 + 6 类画像触发 + 工作产物齐全 |
| G2 基线 | ⚠️ | ⚠️ 未通过 | 统一 spec_version 0.2.0 草稿；CLAR-030 未确认 |
| G3 契约 | ⚠️ | ⚠️ 未通过 | 字段级草稿 / DATA 清单 / 31 错误码；schema 推导未评审；类型化 DDL 缺；未冻结 |
| G4 验收就绪 | ⚠️ | ⚠️ 结构就绪、未冻结 | 61 REQ 全有 SC/TC/US/core 行、61/61 有 WBS 任务；frozen 预演 PASS（332 行 0 警告）；未冻结 |
| G5 对照 | N/A | N/A | 无实现、DIFF-001 未执行 |
| G6 验收 | N/A | N/A | result=未执行 332/332，EVD 0 |
| G7 提交 | ❌ | ⚠️ 未验证 | CI/PR 模板已落；本地 commit 0a84132 已建；已 push main；GitHub Actions docs-check 已跑通（run 49998828480 success）；G7 其他条件仍未验证 |

## 3. 「AI 自己开发」条件逐项判定

| 条件 | 判定 | 证据 / 缺口 |
| --- | --- | --- |
| 可发现、可索引的文档体系 | ✅ | README / docs/README / AGENTS / PACKAGE-001 |
| 需求基线（REQ/NFR/US） | ✅ 草稿 | 61 REQ、34 NFR、19 US；61/61 有 US 和 SC |
| 场景 → 用例 → 矩阵 | ✅ 草稿 | 100 SC / 134 TC / 332 MATRIX；check_matrix frozen 预演 PASS |
| 任务可委派 | ✅ 草稿 | 61/61 REQ 有 WBS 任务；TK-001–061；DCF-001 已按建议解决 |
| 契约与数据可实现 | ⚠️ 部分 | API 字段级草稿、DATA schema JSON + PII 候选 + 迁移设计；仍缺类型化 DDL、schema 评审、冻结 |
| 执行约定 / 停止规则 / 反作弊 | ✅ | AGENTS.md、CONST-001、SUBMIT-001、RUNBOOK-001 |
| 工具与环境可运行 | ⚠️ 部分 | python3/Node/pnpm/Java 17 可用；L0 可跑；无可运行应用测试/DB |
| 基线冻结与争议关闭 | ❌ | CLAR-030 未确认；7 条 CLAR 未决（029 暂按建议执行）；35 条 CLAR 未全确认 |

## 4. 「AI 自己验证」条件逐项判定

| 条件 | 判定 | 证据 / 缺口 |
| --- | --- | --- |
| L0 文档自检可运行 | ✅ | verify_docs 153 PASS；verify_selfdev PASS；check_matrix draft/frozen 预演 PASS |
| 验收口径 | ✅ | 100 SC 的 Then；TC-001–134 |
| NFR 阈值 | ⚠️ 已定义待确认 | 34 条；阈值来源 TDD 假设（CLAR-031）、WCAG（CLAR-032） |
| 测试数据 / 时钟 / Mock | ✅ 设计 | TEST-001、RUNBOOK §7；未实现 |
| 测试代码 / 运行器 / CI | ❌ | 无应用代码；CI workflow 只跑文档校验 |
| 证据链（EVD/executor/executed_at） | ❌ | 0 条执行，0 EVD |
| 独立验证角色、反作弊 | ✅ | RUNBOOK §3.1 / §6.4；CONST-001 |
| 可据此宣称验收通过 | ❌ | 核心场景未全绿，G6 未开始，无签署 |

## 5. Go / No-Go（0.2.0）

| 范围 | 判定 | 条件 |
| --- | --- | --- |
| 文档评审 / L0 分析 | ✅ GO | 现在即可 |
| M0 工程基线 | 🟡 有条件 GO | 建 git / 落 CI / 测试骨架；无业务实现 |
| M1+ 业务开发 | ⛔ NO-GO | 用户确认冻结 + G3 评审补完 |
| 宣称“具备自主验收通过能力” | ⛔ NO-GO | 0 EVD；须真实执行 |

## 6. 下一步最短路径

1. 用户回复 CLAR-030：确认或拒绝将 0.2.0 冻结为 1.0.0；确认 CLAR-029 改号（本轮已按建议执行）。
2. 补 G3：为 API 字段 schema 定类型 / 必填 / 错误码逐接口映射；为 DATA 生成类型化 DDL 并在测试库执行；补 schema 评审。
3. 建 git 仓库并提交（需要 GitHub 认证凭据）；让 CI docs-check 实际跑通；落 M0 测试脚手架。
4. 之后才按 TK-001 开始业务任务、写 EVD、回填 MATRIX、出 ACCEPT-001。

评估局限：这是文档级就绪评估，不包含任何代码质量 / 性能实测；没有 EVD 不能写“通过”。
