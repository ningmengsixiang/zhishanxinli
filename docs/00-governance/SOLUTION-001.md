---
project_id: zhishanxinli-v2
doc_id: SOLUTION-001
doc_type: SOLUTION-PLAN
spec_version: 1.1.0
status: 草稿
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.1.0 | 2026-12-17 | 针对当前剩余问题给出可执行解决方案：G3 收口、测试层级升级、剩余 TC、G5–G7
---

# SOLUTION-001 剩余问题解决方案

> 当前：MATRIX 通过 60 / 332（TC-001–TC-020 已通过），未执行 272；已建 EVD-001（M0）、EVD-002–EVD-021（TC 级）。通过均为 L1 领域单测级；G3、G5–G7 未闭合。

## 1. 问题与解法（按优先级）

| 问题 | 建议方案 | 完成标准 |
| --- | --- | --- |
| G3-API：`required` 未定、逐 operation 错误码未映射、架构未签 | ① 用 io 摘要的输入字段生成 `required` 候选（缺省字段由架构复核），并写入 `x-required-basis`；② 用代码族（AUTH/ORDER/SESSION/…）给每个 operation 补 `x-error-codes` 列表，通用 4 码 + 族内码；③ 重跑 OpenAPI validator，出 API-001-review 第 2 版并记签名 | `--x-required` 覆盖 66 requestBody；127 ops 都有 `x-error-codes`；validator pass；review 留签署时间/人 |
| G3-DATA：DDL 类型是启发式且有未评审项；PII 39 未签 | ① 逐列对照 SDD §3.3 的 5 个完整 DDL；其余按规则清单复核（金额/ID/时间/枚举/文本）；② PII 按直接标识/准标识/敏感内容三类给处理规则与责任人确认；③ 把 DATA-001-ddl.sql 放入 `sql/base` 入口，保留回滚脚本 | 48 表 DDL 复核表 0 未决；PII 逐项有“确认/待办+期限”；G3 结论写入 GAP |
| 测试只有 L1 领域单测，未覆盖 HTTP/DB/前端 | ① 在 Spring Boot `ruoyi-admin` 加 MockMvc 层（Auth 等 20 个已通过 TC 先补 HTTP contract）；② 测试库用临时 MySQL（可复现 docker compose 或本机 MySQL 8，端口 3307）；③ 前端重要路径用 Vitest + Playwright 冒烟；④ EVD 增加“层级”字段 | 每条通过 TC 有 L1 + L2 证据（或说明为何不适用）；证据可复现 |
| 剩余 272 行 / 80 个 TC 未执行 | 按 BDD Feature 分批推进：TC-021–025（取消与评价）、026–043（倾听/测评/IM/通话/内容安全）、044–085（咨询师、运营、设计）、086–100（补全场景）；每批先领域切 → 单元 → HTTP → E2E | 每批 `verify_selfdev` 通过；EVD id 递增；MATRIX 结果更新；不修改历史版本行 |
| G5–G7：DIFF/ACCEPT/提交门禁未做 | ① 每批完成跑 DIFF-001 对照（P0/P1 清零或书面批准）；② 达到阈值后填 ACCEPT-001（签署人、日期、证据索引）；③ 再 PR → CI → 合并（默认不自动合并） | G5 P0=0；G6 核心全绿 + 证据可复现；G7 PR 模板完整、CI 通过 |

## 2. 我建议的下一步（最小工作量达到可验收）

1. **先关 G3**（不动代码）：做 required / 错误码 / 数据 PII 的补录；这清掉 READINESS 唯一 ⚠️ 的门禁。
2. **给已经通过的 TC-001–020 补 L2 HTTP 证据**：当前 L1 单测不能冒充接口验收；用 MockMvc 至少验证路径、状态码、错误码与必填。
3. **继续按特征分组推进 80 个剩余 TC**，每批 5 个；先 P0 主流程（TC-021–030）。
4. **每批收尾必跑**：`./scripts/verify.sh`、`check_matrix frozen 1.1.0`；更新 MATRIX / EVD / state；不删失败、不编造。

## 3. 关键原则（不再模糊）

- “通过”只指向已复现的 EVD；领域单测通过就写“L1”，不写“G6 通过”。
- 冻结后改动走 CR（1.1.0 为当前 CR-001 版本）；新增 CR-002 起。
- 未确认的 PII 或 required 字段：列 `【待确认】` + 责任人 + 到期日；不擅自标通过。
- G6 结案条件：核心场景 298 行全部通过且 EVD 可复现；当前 60/332。
