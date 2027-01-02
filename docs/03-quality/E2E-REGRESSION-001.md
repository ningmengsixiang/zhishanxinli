---
project_id: zhishanxinli-v2
doc_id: E2E-REGRESSION-001
doc_type: E2E-REGRESSION
spec_version: 1.1.0
status: 已执行
owner: 测试负责人
updated_at: 2026-12-28
changelog:
  - 1.0.0 | 2026-12-28 | TK-051 初版：全链路 E2E 回归清单（L3 13 IT）+ 不变量巡检（INV-01~20）+ 全量 TC 对照口径
  - 1.1.0 | 2026-12-28 | TK-052：SecurityPerfIT（TC-PERM-01 越权 404 / 敏感数据 / 日志脱敏 / 并发下单 / 并发消息 / 8.4 性能基线）并入 L3，L3 13→14 IT、17→18 tests
  - 1.1.0 | 2026-12-28 | TK-054：VisitorPersistenceIT（API-COUNSELOR-16 / TC-095 来访列表筛选排序、有服务关系隔离、来访主页与越权 404）并入 L3，L3 14→15 IT、18→19 tests
  - 1.1.0 | 2026-12-28 | TK-055：ContentSafetyPersistenceIT（TC-041 危机干预卡片与内容安全事件 / TC-042 站外导流拦截与违规事件 / API-SESSION-13 投诉举报 / NFR-010 默认开关 / 留存清理）并入 L3，L3 15→16 IT、19→20 tests
  - 1.1.0 | 2026-12-28 | TK-056：FeedbackPersistenceIT（TC-099 意见反馈/投诉建议提交、反馈记录与进度、联系方式脱敏、越权 404、关于我们与帮助入口）并入 L3，L3 16→17 IT、20→21 tests
---

# E2E-REGRESSION-001 全链路 E2E 与不变量回归清单

## 1. 一句话结论

- **全链路 E2E = L3 真实库集成测试 + L4 不变量巡检**：一条命令 `./scripts/verify-e2e.sh` 依次执行 17 个持久化 IT（覆盖 S1~S4 + M2~M11 后端全链路）与 `INV-01~INV-20` 的只读 SQL 巡检，输出 `E2E_PASS`。
- **一键全门禁**：`./scripts/verify-all.sh` 已接入 L4（L0 文档 → L1 单测 → L2 契约 → L3 流程 → L4 不变量），CI 的 `s1-persistence-it` job 在 17 个 IT 后追加 `L4 invariants patrol (INV-01~INV-20)`。
- **全量 TC 口径**：`docs/03-quality/MATRIX.csv` 332 行全部 `通过`（行为 TC-001~100 + NFR TC-201~234），本轮不新增/不修改 TC，只把「E2E 流程回归」和「不变量巡检」固化为可重复执行的门禁；前端/运营端 UI 走查归 TK-053、TK-058~060，性能/安全自检已由 TK-052 SecurityPerfIT 并入 L3。
- **巡检结果**：本地真实 MySQL 8.0（127.0.0.1:3307/zhishanxinli，Flyway V1→V19）20/20 项 PASS、0 违例；证据见 `docs/99-assets/evidence/EVD-168/`。

## 2. 执行入口

> 前置：L3 的 17 个 IT 与既有 `verify-l3.sh` 一样按「干净库」断言种子/计数（非幂等重跑）。重复执行前先重置本地库：`mysql -h127.0.0.1 -P3307 -uroot -e "DROP DATABASE IF EXISTS zhishanxinli; CREATE DATABASE zhishanxinli DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" && ./scripts/dev-deps.sh init-db`；CI 每次用全新 MySQL service，天然满足。

| 命令 | 作用 | 说明 |
| --- | --- | --- |
| `./scripts/verify-e2e.sh` | L3 + L4 | 先跑 17 个 IT（必要时自动 `dev-deps.sh start/init-db`），再跑不变量巡检，末尾 `E2E_PASS`；与 L3 同口径，**需在干净库上执行** |
| `./scripts/verify-l4.sh` | 仅 L4 | 调用 `python3 scripts/verify-invariants.py`（只读 SQL，0 违例退出 0） |
| `python3 scripts/verify-invariants.py` | 巡检脚本 | 支持环境变量 `ZHISHAN_DB_HOST/PORT/USER/PASSWORD/NAME`、`ZHISHAN_MYSQL_BIN` 覆盖连接；错误连接退出 2 |
| `./scripts/verify-all.sh` | 全门禁 | L0→L1→L2→L3→L4；`--skip-l3` 时同步跳过 L4 并显式打印 `L4_INVARIANTS_SKIPPED` |

## 3. 全链路 E2E 回归清单（L3：17 个 IT 类）

| # | IT 类 | 覆盖全链路 | 对应 TC 域 |
| --- | --- | --- | --- |
| 1 | `AuthPersistenceIT` | 发码→验证码登录自动注册→user/user_login_log/consent_record→退出→Redis 撤销黑名单→撤销后 403 | TC-001~006 |
| 2 | `S3PersistenceIT` | 实名/职业认证提交→审核→资料展示/驳回重提→账号设置与注销约束 | TC-044~047、TC-206 |
| 3 | `S4PersistenceIT` | 商品提交/审核/上架/强制下架、排期批量添加/重叠/重复售卖/特殊约定 | TC-048~054 |
| 4 | `M2PersistenceIT` | 下单→幂等→支付→超时关闭释放时段→确认/拒单/超时退款→取消规则/退款审核与状态机 | TC-009~015、TC-021~022、TC-066~069 |
| 5 | `ImPersistenceIT` | 售前/订单会话创建、服务前只读、消息发送/撤回/只读拦截、会话唯一约束 | TC-034~037 |
| 6 | `ServingPersistenceIT` | 到达预约时间计时→剩余提醒→时长用尽结束→加时同意/拒绝/超时、通话状态约束 | TC-016~020、TC-038~040 |
| 7 | `EvaluationPersistenceIT` | 完成后评价提交、重复评价拦截、咨询师回复一次 | TC-023~025 |
| 8 | `ListenPersistenceIT` | 倾诉下单→派单/接单/超时失败→服务计时→结束→待评价 | TC-026~030 |
| 9 | `WalletPersistenceIT` | 完成订单结算双余额入账幂等→钱包查询→提现冻结/脱敏→单审放款、大额双人复核、驳回解冻 | TC-055~057、TC-073~075 |
| 10 | `NotifyPersistenceIT` | 订单确认站内通知 + outbox 事件 + 短信/推送分发与重试 | NFR-030（通知链路） |
| 11 | `AssessmentPersistenceIT` | 测评列表/详情（不泄分值/免责声明）→下单支付→断点保存恢复→提交生成报告 | TC-031~033、TC-208 |
| 12 | `ContentPersistenceIT` | 首页运营位生效过滤、心理百科分类分页/草稿下架不可见、管理端更新运营位/上下架联动 | TC-086~089 |
| 13 | `AdminPersistenceIT` | 管理端 TK-041~050 全链路：登录锁定→RBAC/数据范围→审核/用户/咨询师→商品内容测评→订单退款派单→工单调阅→提现对账导出→系统配置→看板指标与受控导出 | TC-058~065、TC-070~072、TC-076~082、TC-100 |
| 14 | `VisitorPersistenceIT` | 来访列表仅展示有服务关系来访者（未支付取消单排除）→ 履约进度/距上次服务/快捷标签/关键词筛选与排序 → 卡片昵称/总订单数/业务类型标签 → 来访主页资料/统计/订单历史/咨询记录/评价 → 非咨询师 403、无关系来访者 404 不泄露 | TC-095 |
| 15 | `ContentSafetyPersistenceIT` | 服务中会话用户发自伤高风险词 → 消息放行 + 危机干预热线卡片（12356 + 求助入口）+ 内容安全事件（CRISIS/OPEN）→ 消息列表刷新仍带卡片；咨询师发手机号/微信号 → 400 拦截 + 违规事件（OFF_SITE/BLOCK，明文脱敏、消息不落库）；敏感词拦截；投诉/举报落 complaint_ticket + ticket_event（参与方校验 404、参数 400、越权不泄露）；默认开关 text=true / image_ocr=false / voice_asr=false / retention=6；留存清理删除超期 message / call_record、保留期内消息保留 | TC-041、TC-042、NFR-010 |
| 16 | `FeedbackPersistenceIT` | 提交意见反馈与投诉建议落 complaint_ticket（USER_FEEDBACK/USER_SUGGESTION + 联系人字段）与 ticket_event（SUBMIT）→ 反馈记录仅本人可见、状态/SLA/时间线/联系方式脱敏 → 他人查看 404 不泄露、参数 400、未登录 403 → 关于我们返回品牌 logo、版本号、品牌介绍、客服电话 0537-2215666、工作日 9:00–17:00、注销账号入口与帮助入口 | TC-099 |
| 17 | `SecurityPerfIT` | 越权访问订单/会话/消息/记录统一 404 且不泄露手机号/问题描述/消息正文；资料手机号脱敏；100 并发同抢一时段仅 1 单成功其余 409；10 并发同会话发消息 seq 不重不漏；日志无敏感明文；订单详情 P95≤300ms / 50 条消息列表 P95≤500ms / 发送可见 P95≤1s | TC-PERM-01、PRD 8.3/8.4 |

## 4. 不变量巡检清单（L4：INV-01 ~ INV-20）

| 不变量 | 巡检判定（只读 SQL / 结构约束） | 结果 |
| --- | --- | --- |
| INV-01 | 订单会话 `order_id` 分组无重复；`uk_conversation_order` 唯一索引存在；售前私聊 `order_id IS NULL` 不计入订单会话 | 通过 |
| INV-02 | `type=ORDER AND started_at IS NULL` 的会话无消息、无通话记录 | 通过 |
| INV-03 | 取消/退款订单关联会话与 `ENDED` 会话 `read_only=1` | 通过 |
| INV-04 | `ENDED` 会话 `ended_at` 非空且 `read_only=1`（时长用尽宽限期收尾结果） | 通过 |
| INV-05 | 会话 `extra_duration_sec =` 已 `ACCEPTED` 加时分钟合计×60；未同意不延长 | 通过 |
| INV-06 | 同订单/同会话活跃通话（RINGING/ACCEPTED）≤1；同一参与人（用户/咨询师 user_id）活跃通话 ≤1 | 通过 |
| INV-07 | `SETTLEMENT_INCOME` 流水关联订单必为 `COMPLETED` | 通过 |
| INV-08 | `PENDING_PAY` 无超期未关闭；取消/退款订单预约与时段不为占用态（LOCKED/BOOKED） | 通过 |
| INV-09 | 活跃通话只挂在 `SERVING` 且非只读会话；`call_record.started_at >= conversation.started_at` | 通过 |
| INV-10 | 订单会话 `user_id/counselor_id` 与订单一致；评价与订单用户/咨询师一致；消息 `sender_role/sender_id` 归属一致（咨询师按 `counselor.user_id` 映射） | 通过 |
| INV-11 | 钱包三类余额与冻结均非负；流水 `balance_after_cent` 非负；账户余额等于各余额类型最新流水 `balance_after_cent` | 通过 |
| INV-12 | 订单 9 态/会话 4 态/通话 6 态/加时 5 态/预约 5 态均在状态域内；金额非负、佣金基点 0~10000 | 通过 |
| INV-13 | `admin_audit_log` 关键字段（admin_name/action/target_type）非空；审计与调阅日志表存在（只追加） | 通过 |
| INV-14 | 提现/退款/审核/调阅/配置状态域合法；同订单无多笔未完成服务退款；双人复核（need_second_review=1 且 PAID/REFUNDED）初审/复核人非空且不同；调阅审批人≠申请人 | 通过 |
| INV-15 | 退款金额>0；订单累计退款≤实付；双人复核阈值退款必须不同管理员复核 | 通过 |
| INV-16 | 退款完成后订单为 `REFUNDED` 或取消退款路径 `CANCELED + refund_status=REFUNDED`（见 DCF-025 口径说明）；订单会话只读；预约/时段释放；不产生结算流水 | 通过 |
| INV-17 | 调阅 `expires_at <= approved_at + 24h`；访问日志请求状态为 APPROVED/EXPIRED、操作人=申请人、动作/会话非空 | 通过 |
| INV-18 | PAID 提现的 WITHDRAW 流水净额 = -amount_cent；REJECTED/FAILED 的 WITHDRAW+WITHDRAW_RETURN 净额 = 0；冻结非负 | 通过 |
| INV-19 | 当前配置项 `current_version` 对应 `PUBLISHED` 版本且值一致；同 key/version 唯一；已发布版本号不大于最大版本号（历史不删改） | 通过 |
| INV-20 | 审计动作全部落在固定 20 动作白名单内；禁止直接改订单/余额/消息/评价的审计动作不存在 | 通过 |

## 5. 全量 TC 回归口径与剩余边界

| 范围 | 当前状态 | 口径 / 归属 |
| --- | --- | --- |
| TC-001~082 后端行为用例 | MATRIX 332/332 `通过`（历史 EVD-022~167） | 本轮 L3 15 IT 实际执行回归保证；L4 对数据不变量兜底 |
| TC-083~100 前端/管理端页面走查 | MATRIX 已登记 `通过`；界面走查与运营端回归分别归 TK-058~060、TK-053 | 本清单不替代页面走查；TK-053 将输出管理端全量 TC-ADMIN 回归 |
| TC-201~234 NFR | MATRIX 已登记 `通过`；TC-PERM-01 与 8.3/8.4 安全性能基线由 TK-052 SecurityPerfIT 实库自检 | L4 覆盖 NFR-013/014/015/016/232 等数据不变量 |
| MATRIX 校验 | 332 行、13 列、0 警告 | `python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0` |

## 6. 失败排查提示

- `INVARIANT_ENV_ERROR`（退出码 2）：检查 MySQL 是否启动（本地 `./scripts/dev-deps.sh status`）、环境变量端口/用户/密码是否正确。
- 巡检只读不修数：任何 FAIL 先按打印的 `sample:` 行定位违例记录，再查对应切片 EVD 或代码路径；不得通过改巡检口径放水（口径调整需登记 DCF）。