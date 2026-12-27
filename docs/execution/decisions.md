---
project_id: zhishanxinli-v2
doc_id: DECISIONS-001
doc_type: EXECUTION-LOG
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 建立执行日志文件
---
# decisions.md · DCF / ADR 登记

> 来源：AI 主文档 V3.0 §14.4（DCF）与 TDD §11（ADR）。本批无已批准 ADR；新增 DCF 必须先登记，状态未决的不得自行裁决。

## DCF-001 · T-90-01~03 一号两义（1.0.0 已按建议解决，待用户追认）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-001 |
| 日期 | 2026-12-17 |
| 类型 | id-conflict |
| 发现 | AI 主文档 §5.2 的 WBS 任务 T-90-01/02/03 与 §13.7「文档 / 设计专项任务」的 T-90-01/02/03 内容不同；T-90-04/05 只在 §13.7 出现 |
| 证据 | AI 主文档 XML：两处任务表；docs/06_AI自驱动与自验证开发手册_V3.0.md §9 采用 §13.7 版本 |
| 影响 | TK 登记、任务卡、PR 的 Ref、验收证据归属 |
| 建议 | 把 §13.7 五个文档/设计专项改号为 T-91-01–T-91-05（待确认）；WBS 的 T-90-01~03 保留 |
| 状态 | 已解决（1.0.0）：按建议执行；待用户追认（CLAR-029） |
| 负责人 | 技术负责人 |
| 结论 | 采纳：§13.7 五个文档/设计专项改号为 T-91-01–T-91-05；§5.2 的 T-90-01–03 恢复唯一 E2E 语义；如用户不同意可回退 |

## 其他记录

- 本轮没有修改已有架构决策（ADR）。
- 原 SDD 中提到 DCR 与主文档 DCF 用词不一致；本轮统一用 DCF（冲突）与 CR（变更）两类，不新增 DCF。


## 1.0.0 处置

- 用户 2026-12-17「继续完善全部不完整的」视为授权按建议推进 DCF-001；记录待追认。
- TK 重排为 TK-001–061；REQ 全量 WBS 任务关联（61/61）已写下。

## DCF-002 · 登录接口路径 SDD §5.1 与 API-001 不一致（2026-12-27 用户确认：以 API-001 为唯一事实源）

| 字段 | 内容 |
| --- | --- |
| dcf_id | DCF-002 |
| 日期 | 2026-12-27 |
| 类型 | contract-conflict |
| 发现 | SDD §5.1 写 `POST /api/v1/app/auth/login`，响应 `token + expiresIn + user`；API-001 的 API-AUTH-02 为 `POST /auth/login/sms`，响应字段 `accessToken + user`；旧 L2 HTTP 切片（EVD-022–025，`ZhishanAuthController`）按 SDD 使用 `/login` |
| 证据 | docs/05_SDD_系统详细设计文档_V1.0.md:352；docs/02-design/API-001.openapi.yaml:194；docs/02-design/API-001-ids.md:72 |
| 影响 | API-AUTH-02 的路径与响应字段名；TK-006 真实实现；TC-002 的 HTTP 断言 |
| 建议 | 以 API-001 为准：主路径 `/api/v1/app/auth/login/sms`，保留 `/api/v1/app/auth/login` 作为同一处理器的别名；响应 data 同时带 `token`、`accessToken`、`expiresIn`、`user` 等字段，兼容两处写法 |
| 状态 | **已确认（2026-12-27 猛爷拍板）**：以 API-001 为唯一事实源；`/login/sms` 为唯一主路径，`/login` 标注 deprecated（`@Deprecated` + SDD 注记）仅保留兼容至 M2 结束；SDD §5.1 已加口径注记；不升冻结版本号，走 CR 记录（本表） |
| 负责人 | 技术负责人 |
| 结论 | 已收口：API-001 主路径 `/api/v1/app/auth/login/sms`；兼容别名 `/api/v1/app/auth/login`（deprecated，M2 结束移除）；响应 `data` 含 `token`/`accessToken`（同值）、`expiresIn`、`isNew`、`home`、`profileGuide`、`loginLogCount`、`user{id,nickname,isNew}` |
