---
project_id: zhishanxinli-v2
doc_id: PLAN-NEXT-2026-12-27
doc_type: PLAN
spec_version: 1.1.0
status: 已确认
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 基于 TK-002/TK-006 完成后现状，给出后续 4 个迭代的建议方案与 3 项待拍板决策
  - 1.1.0 | 2026-12-27 | 用户确认：DCF-002 以 API-001 为唯一事实源；按 S1→S4 顺序推进
---

# 智善心理 v2.0 · 后续开发建议方案（2026-12-27）

> **用户确认（2026-12-27）**：DCF-002 以 API-001 为唯一事实源并收口；按本方案顺序（先发 PR → S1 → S2 → S3 → S4）直接推进。

## 0. 现状盘点（事实）

| 维度 | 现状 |
| --- | --- |
| 规格 | 1.1.0 已冻结，MATRIX 332/332，G1–G7 文档级通过 |
| 任务 | TK 61 项：完成 0、进行中 2（TK-002 两批 + TK-006 第一批）、未开始 59 |
| 代码 | 后端 17 个 zhishan 业务包已存在（auth / counselor / product / order / wallet / im / session / listen / evaluation / assessment / cert / admin / supplement / archive / nfr / safety / common），均为**内存实现切片** |
| 数据库 | `DATA-001-ddl.sql` 已设计 48 张表；`docker-compose.dev.yml` 有 MySQL 8.0 + Redis 7；**未接 Flyway，未写 Mapper，未真正建表** |
| 测试 | 后端 31 类 171 tests 全绿；前端 token scan + axe a11y 通过 |
| 缺口 | API 矩阵空白 38 行（API_ROWS_BLANK=38）；错误码 31 个但未逐 operation 映射（GAP-001-24） |

**结论：规格和测试框架已经够用，真正的瓶颈是"所有业务都还活在内存在"，一旦并行铺业务就会大面积返工。**

---

## 1. 三项待拍板决策（建议值已给出）

### 决策一 · DCF-002 登录路径收口

- 事实：SDD §5.1 写 `/api/v1/app/auth/login`，API-001 写 `/auth/login/sms`，字段名也不一致。
- **建议**：以 API-001 为唯一事实源，`/login/sms` 为主路径，`/login` 标注 `deprecated` 保留到 M2 结束；SDD §5.1 加一行"以 API-001 为准"的注记。**不动冻结版本号，只走 CR 记录。**
- 理由：前端还没联调，只有我们自己的 Mock 在用旧路径，现在收口零成本；升版会触发全量 MATRIX 复核，收益不匹配。
- 不做选择：每多一个端接旧路径，后面就多一处兼容债。

### 决策二 · 开发顺序：持久化优先

- **建议**：在铺任何新业务前，先花一个迭代做"S1 持久化基线"。
- 理由：TK-007 之后的所有模块（资料、咨询师认证、商品、排期、订单、钱包）都要读写真实表，都要做资源归属校验。内存 store 写得越多，S1 就要改得越多。而且内存版 token 撤销在多实例部署下直接失效（用户退出登录，另一台机器仍认这个 token），这是安全问题，不是体验问题。
- 替代方案（不推荐）：先按内存版把 M1 功能全部跑通再统一换持久化——表面快，实际等于所有 Service 写两遍。

### 决策三 · 合并策略

- **建议**：`feat/REQ-002-auth-login` 发 PR 合入 main，走 docs-check + m0-smoke + CodeQL 三重门禁，不直接推 main。
- 理由：SUBMIT-001 已约束"不直推 main"；且这一笔改动动了 `SecurityConfig`，属于安全面变更，需要 CI 留痕。

---

## 2. 四个迭代的建议切分

### S1 · 持久化基线（建议先做，约 1 个迭代）

| 内容 | 说明 |
| --- | --- |
| Flyway 接入 | `ruoyi-admin` 加 flyway-core，`db/migration/V1_1_0__zhishan_base.sql` 起手 |
| 建表分批 | 第 1 批（9 张，本轮必须）：`user`、`user_login_log`、`consent_record`、`counselor`、`counselor_cert`、`counselor_product`、`schedule_slot`、`service_order`、`state_transition_log`；其余 39 张按业务迭代分批，不一次性铺 |
| Mapper 替换 | `UserStore` / `LoginLogStore` / `ConsentStore` 三个接口不动，只换实现（`MybatisUserStore` 等），当前内存实现保留为测试替身 |
| Token 撤销外部化 | `AppTokenService` 的 revoked 集合换 Redis（`zhishan:token:revoked:<jti>`，TTL=令牌剩余有效期） |
| 字段对齐表 | 先出 `AppUser ↔ user 表` 字段映射表（DDL 的 user 表字段比现在的 record 多，属已知风险） |
| 验收 | 真实 MySQL 上跑通登录链路：发码→登录→查库看到 user/user_login_log/consent_record 三张表有数据、日志里无明文手机号；退出后 token 在 Redis 黑名单中；全量测试仍 171+ 全绿 |
| 证据 | EVD-144（含 `SHOW CREATE TABLE` 截图/输出 + 库内查询结果 + 测试报告） |

### S2 · 地基补强（与 S1 可部分并行，约 0.5–1 个迭代）

- TK-003 枚举 / 状态机库 / 金额与时长工具（订单、会议、计时器全依赖，晚做必散）
- TK-004 可注入时钟与调度：支付关单、确认超时、接单超时、服务提醒、自动结束、评价期到期
- TK-005 测试脚手架与 verify 命令（L1/L2/L3 三层可一键跑）
- 顺带补齐：API 矩阵 38 行空白 + 错误码逐 operation 映射（GAP-001-24）
- 理由：这三项是"被全部 TC 覆盖"的地基，必须在订单（TK-016）之前完成，否则订单状态机会被迫重写。

### S3 · 账号与咨询师（M1 主体）

- TK-007 资料/账号设置/注销申请（SC-005、SC-006 从"领域切片证据"升级为真实实现）
- TK-008 咨询师登录、实名认证、5 类职业认证与审核
- TK-009 专业信息、执业档案、受训/个人体验/督导、相册
- TK-010 工作台聚合、工作状态与三开关、聊天设置
- 依赖：S1 持久化 + `AccessGuard` 资源归属校验接入（本迭代统一给所有"我的 xxx"接口挂 `requireOwner`）

### S4 · 商品与排期（M1 收口）

- TK-011/012 咨询师列表与详情（筛选、排序、搜索、关注）
- TK-013 咨询商品（多咨询方式、时长价格、上下架与审核）
- TK-014 可约时间单日/批量维护、特殊约定
- TK-015 售前私聊（先聊聊、条数限制）
- 出口：M1 验收 = 用户能注册登录 → 看到咨询师 → 约到时段 → 进入售前私聊

**M2 及以后**（本方案不展开）：订单/支付/退款（TK-016–021）→ IM（TK-022–025）→ RTC（TK-026–027）→ 计时与加时（TK-028–029）。

---

## 3. 风险清单（按影响排序）

| # | 风险 | 影响 | 应对 |
| --- | --- | --- | --- |
| R1 | 内存 store 与 DDL 字段口径不一致（如 user 表字段更多、状态枚举未定） | S1 返工 | S1 第一步先出字段映射表并复核 TK-003 枚举 |
| R2 | 内存版 token 撤销在多实例失效 | 安全（退出无效） | S1 必做 Redis 黑名单，不留到 M2 |
| R3 | 三方适配器全是 Mock（短信/微信/小程序/支付） | 真机联调时才暴露 | 增加 `zhishan.adapter.mode=mock|real` 开关 + 启动日志明示，避免"以为接了" |
| R4 | 38 行 API 空白 + 错误码未逐 operation 映射 | 前端联调反复对字段 | S2 内补齐，前端联调前必须为 0 |
| R5 | 前端三端（H5 / 小程序 / 管理端）与后端并行推进 | 集成期集中爆雷 | 每迭代末做一次 L3 流程联调，不留到 M1 末 |

---

## 4. 建议的下一步动作

1. 你确认决策一（DCF-002 收口方式）与决策二（持久化优先）——这两条决定 S1 的具体写法。
2. 我按 S1 开工：先把 `feat/REQ-002-auth-login` 发 PR 走 CI，再起 `feat/S1-persistence` 分支做 Flyway + 9 张表 + 三个 Store 换实现 + Redis 黑名单。
3. S1 完成即出 EVD-144，并同步 state.json / dev-log / handoff / TK 登记。

> 如果你希望改顺序（例如先做 S4 商品排期让演示更完整、持久化压到 M2），告诉我，我按你的顺序重排，但 R2（token 撤销）建议无论如何在 M1 内解决。
