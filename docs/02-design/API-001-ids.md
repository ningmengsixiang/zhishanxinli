---
project_id: zhishanxinli-v2
doc_id: API-001-IDS
doc_type: API-ID-REGISTER
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构 / 测试
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 从 API-001 导出 127 operation 的 x-api-id 清单（供 check_matrix 定义发现）
---

# API-001 ID 清单

> 由 API-001.openapi.yaml 机械导出，共 127 行。用于追溯和 check_matrix 的 API 定义发现；冲突以 API-001 为准。

| x-api-id | METHOD | PATH | 用途 | legacy | task |
| --- | --- | --- | --- | --- | --- |
| x-api-id: API-ADMIN-01 | POST | /admin/auth/login | 管理员登录（账号密码 + 验证码） | ADMIN-01 | T-85-01 |
| x-api-id: API-ADMIN-02-GET | GET | /admin/auth/me | 退出登录；当前管理员、角色与权限菜单 | ADMIN-02 | T-85-01 |
| x-api-id: API-ADMIN-02-POST | POST | /admin/auth/logout | 退出登录；当前管理员、角色与权限菜单 | ADMIN-02 | T-85-01 |
| x-api-id: API-ADMIN-03 | GET | /admin/dashboard | 工作台：待办统计、今日概览指标与快捷入口 | ADMIN-03 | T-85-02 |
| x-api-id: API-ADMIN-04 | GET | /admin/users | 用户列表（脱敏，筛选 / 分页） | ADMIN-04 | T-85-03 |
| x-api-id: API-ADMIN-05 | GET | /admin/users/{id} | 用户详情：资料、订单、测评、评价、登录记录 | ADMIN-05 | T-85-03 |
| x-api-id: API-ADMIN-06 | POST | /admin/users/{id}/status | 冻结 / 解冻用户 | ADMIN-06 | T-85-03 |
| x-api-id: API-ADMIN-07-GET | GET | /admin/counselors | 咨询师列表与详情（认证 / 档案 / 商品 / 订单 / 评价 / 钱包摘要） | ADMIN-07 | T-85-03 |
| x-api-id: API-ADMIN-07-GET | GET | /admin/counselors/{id} | 咨询师列表与详情（认证 / 档案 / 商品 / 订单 / 评价 / 钱包摘要） | ADMIN-07 | T-85-03 |
| x-api-id: API-ADMIN-08 | POST | /admin/counselors/{id}/restrict | 限制接单 / 解除限制 / 冻结账号 | ADMIN-08 | T-85-03 |
| x-api-id: API-ADMIN-09 | GET | /admin/reviews | 审核队列（认证 / 专业信息 / 档案 / 商品 / 内容） | ADMIN-09 | T-85-04 |
| x-api-id: API-ADMIN-10 | GET | /admin/reviews/{id} | 审核详情：申请快照、证明材料、历史审核记录 | ADMIN-10 | T-85-04 |
| x-api-id: API-ADMIN-11 | POST | /admin/reviews/{id}/decision | 审核通过 / 驳回（含商品审核） | ADMIN-11 | T-85-04 |
| x-api-id: API-ADMIN-12 | POST | /admin/products/{id}/force-off-shelf | 强制下架已上架咨询商品 | ADMIN-12 | T-85-05 |
| x-api-id: API-ADMIN-13-GET | GET | /admin/home-slots | 首页运营位查询与更新（排序 / 生效时间 / 上线 / 下线） | ADMIN-13 | T-85-05 |
| x-api-id: API-ADMIN-13-PUT | PUT | /admin/home-slots/{id} | 首页运营位查询与更新（排序 / 生效时间 / 上线 / 下线） | ADMIN-13 | T-85-05 |
| x-api-id: API-ADMIN-14-GET | GET | /admin/contents | 心理百科内容列表与上下架 / 定时发布 | ADMIN-14 | T-85-05 |
| x-api-id: API-ADMIN-14-POST | POST | /admin/contents/{id}/status | 心理百科内容列表与上下架 / 定时发布 | ADMIN-14 | T-85-05 |
| x-api-id: API-ADMIN-15-GET | GET | /admin/assessments | 测评查询与上下架 | ADMIN-15 | T-85-05 |
| x-api-id: API-ADMIN-15-POST | POST | /admin/assessments/{id}/status | 测评查询与上下架 | ADMIN-15 | T-85-05 |
| x-api-id: API-ADMIN-16-GET | GET | /admin/orders | 订单查询与详情（咨询 / 倾听 / 测评） | ADMIN-16 | T-85-06 |
| x-api-id: API-ADMIN-16-GET | GET | /admin/orders/{id} | 订单查询与详情（咨询 / 倾听 / 测评） | ADMIN-16 | T-85-06 |
| x-api-id: API-ADMIN-17 | POST | /admin/refunds | 发起退款 / 仲裁申请 | ADMIN-17 | T-85-06 |
| x-api-id: API-ADMIN-18 | POST | /admin/refunds/{id}/review | 复核退款（通过 / 驳回；达阈值需第二审核人） | ADMIN-18 | T-85-06 |
| x-api-id: API-ADMIN-19 | GET | /admin/dispatch-records | 派单记录查询（等待 / 成功 / 超时失败） | ADMIN-19 | T-85-06 |
| x-api-id: API-ADMIN-20-GET | GET | /admin/tickets | 投诉举报工单列表、处理、结论与回复用户 | ADMIN-20 | T-85-07 |
| x-api-id: API-ADMIN-20-POST | POST | /admin/tickets/{id}/actions | 投诉举报工单列表、处理、结论与回复用户 | ADMIN-20 | T-85-07 |
| x-api-id: API-ADMIN-21 | POST | /admin/conversation-access | 提交会话调阅申请 | ADMIN-21 | T-85-07 |
| x-api-id: API-ADMIN-22 | POST | /admin/conversation-access/{id}/review | 审批会话调阅申请 | ADMIN-22 | T-85-07 |
| x-api-id: API-ADMIN-23 | GET | /admin/conversations/{id}/messages | 获批后只读查看会话消息（水印、限时） | ADMIN-23 | T-85-07 |
| x-api-id: API-ADMIN-24-GET | GET | /admin/withdrawals | 提现列表与详情（脱敏银行卡、余额与流水） | ADMIN-24 | T-85-08 |
| x-api-id: API-ADMIN-24-GET | GET | /admin/withdrawals/{id} | 提现列表与详情（脱敏银行卡、余额与流水） | ADMIN-24 | T-85-08 |
| x-api-id: API-ADMIN-25 | POST | /admin/withdrawals/{id}/review | 提现审核 / 复核（通过 / 驳回） | ADMIN-25 | T-85-08 |
| x-api-id: API-ADMIN-26 | GET | /admin/finance/reconciliation | 财务对账报表（按日 / 月、渠道、差异清单） | ADMIN-26 | T-85-08 |
| x-api-id: API-ADMIN-27 | POST | /admin/exports | 受控导出（看板 / 对账 / 审核统计） | ADMIN-27 | T-85-10 |
| x-api-id: API-ADMIN-28-GET | GET | /admin/configs | 配置读取与保存草稿 | ADMIN-28 | T-85-09 |
| x-api-id: API-ADMIN-28-PUT | PUT | /admin/configs/{id} | 配置读取与保存草稿 | ADMIN-28 | T-85-09 |
| x-api-id: API-ADMIN-29-POST | POST | /admin/configs/{id}/publish | 配置发布、复核与回滚 | ADMIN-29 | T-85-09 |
| x-api-id: API-ADMIN-29-POST | POST | /admin/configs/{id}/rollback | 配置发布、复核与回滚 | ADMIN-29 | T-85-09 |
| x-api-id: API-ADMIN-30 | GET | /admin/audit-logs | 审计日志查询（操作人 / 动作 / 对象 / 时间） | ADMIN-30 | T-85-01 |
| x-api-id: API-ADMIN-31-GET | GET | /admin/admins | 管理员账号列表、新增、禁用、重置密码 | ADMIN-31 | T-85-01 |
| x-api-id: API-ADMIN-31-POST | POST | /admin/admins | 管理员账号列表、新增、禁用、重置密码 | ADMIN-31 | T-85-01 |
| x-api-id: API-ADMIN-31-POST | POST | /admin/admins/{id}/status | 管理员账号列表、新增、禁用、重置密码 | ADMIN-31 | T-85-01 |
| x-api-id: API-ADMIN-32-GET | GET | /admin/roles | 角色与权限矩阵查询、新增、编辑 | ADMIN-32 | T-85-01 |
| x-api-id: API-ADMIN-32-POST | POST | /admin/roles | 角色与权限矩阵查询、新增、编辑 | ADMIN-32 | T-85-01 |
| x-api-id: API-ADMIN-32-PUT | PUT | /admin/roles/{id}/permissions | 角色与权限矩阵查询、新增、编辑 | ADMIN-32 | T-85-01 |
| x-api-id: API-ASSESS-01-GET | GET | /assessments | 测评列表与详情 | ASSESS-01 | T-80-04 |
| x-api-id: API-ASSESS-01-GET | GET | /assessments/{id} | 测评列表与详情 | ASSESS-01 | T-80-04 |
| x-api-id: API-ASSESS-02 | POST | /assessment-orders | 创建测评订单并支付 | ASSESS-02 | T-80-04 |
| x-api-id: API-ASSESS-03 | POST | /assessment-orders/{id}/submit | 提交答案生成报告 | ASSESS-03 | T-80-04 |
| x-api-id: API-AUTH-01 | POST | /auth/sms/send | 发送短信验证码 | AUTH-01 | T-10-01 |
| x-api-id: API-AUTH-02 | POST | /auth/login/sms | 验证码登录；未注册手机号自动注册 | AUTH-02 | T-10-01 |
| x-api-id: API-AUTH-03 | POST | /auth/login/wechat | App 微信登录 | AUTH-03 | T-10-01 |
| x-api-id: API-AUTH-04 | POST | /auth/login/miniapp-phone | 小程序手机号授权登录 | AUTH-04 | T-10-01 |
| x-api-id: API-AUTH-05 | POST | /auth/logout | 退出登录 | AUTH-05 | T-10-01 |
| x-api-id: API-CONTENT-01 | GET | /meditations | 首页与心理百科内容 | CONTENT-01 | T-80-05 |
| x-api-id: API-COUNSELOR-01 | GET | /counselors | 咨询师列表与筛选 | COUNSELOR-01 | T-20-01 |
| x-api-id: API-COUNSELOR-02-GET | GET | /search/counselors | 热门搜索与搜索结果 | COUNSELOR-02 | T-20-01 |
| x-api-id: API-COUNSELOR-02-GET | GET | /search/hot | 热门搜索与搜索结果 | COUNSELOR-02 | T-20-01 |
| x-api-id: API-COUNSELOR-03 | GET | /counselors/{id} | 咨询师详情 | COUNSELOR-03 | T-20-02 |
| x-api-id: API-COUNSELOR-04-DELETE | DELETE | /counselors/{id}/follow | 关注与取消关注 | COUNSELOR-04 | T-20-02 |
| x-api-id: API-COUNSELOR-04-POST | POST | /counselors/{id}/follow | 关注与取消关注 | COUNSELOR-04 | T-20-02 |
| x-api-id: API-COUNSELOR-05 | GET | /counselors/{id}/slots | 用户侧可约时段 | COUNSELOR-05 | T-20-04 |
| x-api-id: API-COUNSELOR-06 | GET | /counselor/workbench | 工作台聚合 | COUNSELOR-06 | T-10-05 |
| x-api-id: API-COUNSELOR-07 | PATCH | /counselor/work-status | 工作状态与分开关 | COUNSELOR-07 | T-10-05 |
| x-api-id: API-COUNSELOR-08 | PATCH | /counselor/chat-settings | 聊天设置 | COUNSELOR-08 | T-10-05 |
| x-api-id: API-COUNSELOR-09 | GET | /counselor/schedule | 日程月历与当日列表 | COUNSELOR-09 | T-20-04 |
| x-api-id: API-COUNSELOR-10-DELETE | DELETE | /counselor/slots | 可约时间管理 | COUNSELOR-10 | T-20-04 |
| x-api-id: API-COUNSELOR-10-GET | GET | /counselor/slots | 可约时间管理 | COUNSELOR-10 | T-20-04 |
| x-api-id: API-COUNSELOR-10-POST | POST | /counselor/slots | 可约时间管理 | COUNSELOR-10 | T-20-04 |
| x-api-id: API-COUNSELOR-11-GET | GET | /counselor/agreements | 特殊约定 | COUNSELOR-11 | T-20-04 |
| x-api-id: API-COUNSELOR-11-PUT | PUT | /counselor/agreements | 特殊约定 | COUNSELOR-11 | T-20-04 |
| x-api-id: API-COUNSELOR-12-GET | GET | /counselor/certifications | 认证查询与提交 | COUNSELOR-12 | T-10-03 |
| x-api-id: API-COUNSELOR-12-POST | POST | /counselor/certifications | 认证查询与提交 | COUNSELOR-12 | T-10-03 |
| x-api-id: API-COUNSELOR-13-GET | GET | /counselor/profile | 专业信息与执业档案 | COUNSELOR-13 | T-10-04 |
| x-api-id: API-COUNSELOR-13-PATCH | PATCH | /counselor/profile | 专业信息与执业档案 | COUNSELOR-13 | T-10-04 |
| x-api-id: API-COUNSELOR-14-DELETE | DELETE | /counselor/albums | 相册管理 | COUNSELOR-14 | T-10-04 |
| x-api-id: API-COUNSELOR-14-GET | GET | /counselor/albums | 相册管理 | COUNSELOR-14 | T-10-04 |
| x-api-id: API-COUNSELOR-14-POST | POST | /counselor/albums | 相册管理 | COUNSELOR-14 | T-10-04 |
| x-api-id: API-COUNSELOR-15-GET | GET | /counselor/products | 咨询商品管理 | COUNSELOR-15 | T-20-03 |
| x-api-id: API-COUNSELOR-15-PATCH | PATCH | /counselor/products | 咨询商品管理 | COUNSELOR-15 | T-20-03 |
| x-api-id: API-COUNSELOR-15-POST | POST | /counselor/products | 咨询商品管理 | COUNSELOR-15 | T-20-03 |
| x-api-id: API-COUNSELOR-16 | GET | /counselor/visitors | 来访管理列表与主页 | COUNSELOR-16 | T-30-07 |
| x-api-id: API-LISTEN-01 | GET | /listening/counselors | 倾诉列表与筛选 | LISTEN-01 | T-70-01 |
| x-api-id: API-LISTEN-02 | GET | /listening/counselors/{id} | 倾诉师详情与服务包 | LISTEN-02 | T-70-01 |
| x-api-id: API-LISTEN-03 | POST | /listening-orders | 发起倾诉 | LISTEN-03 | T-70-02 |
| x-api-id: API-LISTEN-04 | GET | /counselor/dispatch-records | 倾听师派单记录 | LISTEN-04 | T-70-03 |
| x-api-id: API-LISTEN-05 | POST | /dispatch/{id}/accept | 接单 | LISTEN-05 | T-70-03 |
| x-api-id: API-MEDIA-01 | POST | /media/upload | 上传图片 / 语音消息 | MEDIA-01 | T-40-02 |
| x-api-id: API-NOTIFY-01 | GET | /notifications | 通知列表与已读 | NOTIFY-01 | T-80-03 |
| x-api-id: API-ORDER-01 | POST | /consult-orders | 创建咨询订单 | ORDER-01 | T-30-01 |
| x-api-id: API-ORDER-02 | POST | /orders/{id}/pay | 获取收银台支付参数 | ORDER-02 | T-30-02 |
| x-api-id: API-ORDER-03 | GET | /orders | 订单列表 | ORDER-03 | T-30-04 |
| x-api-id: API-ORDER-04 | GET | /orders/{id} | 订单详情 | ORDER-04 | T-30-04 |
| x-api-id: API-ORDER-05 | POST | /orders/{id}/cancel | 取消订单 | ORDER-05 | T-30-05 |
| x-api-id: API-ORDER-06 | POST | /consult-orders/{id}/confirm | 咨询师确认接单 | ORDER-06 | T-30-03 |
| x-api-id: API-ORDER-07 | POST | /consult-orders/{id}/reject | 咨询师拒单 | ORDER-07 | T-30-03 |
| x-api-id: API-ORDER-08 | POST | /consult-orders/{id}/appointments | 多次订单预约下一场 | ORDER-08 | T-30-06 |
| x-api-id: API-ORDER-09 | POST | /consult-orders/{id}/records | 提交咨询记录 | ORDER-09 | T-60-03 |
| x-api-id: API-ORDER-10 | GET | /orders/{id}/records | 查看咨询记录 | ORDER-10 | T-60-03 |
| x-api-id: API-ORDER-11 | POST | /orders/{id}/evaluation | 提交评价 | ORDER-11 | T-60-04 |
| x-api-id: API-ORDER-12 | POST | /evaluations/{id}/reply | 咨询师回复评价 | ORDER-12 | T-60-04 |
| x-api-id: API-ORDER-13 | GET | /counselors/{id}/evaluations | 咨询师评价列表 | ORDER-13 | T-60-04 |
| x-api-id: API-PAY-01 | POST | /payments/callback/{channel} | 支付与退款回调 | PAY-01 | T-30-02 |
| x-api-id: API-PRESALE-01 | POST | /counselors/{id}/presale-session | 获取或创建售前会话 | PRESALE-01 | T-20-05 |
| x-api-id: API-PRODUCT-01 | GET | /counselors/{id}/products | 服务主题 / 商品列表 | PRODUCT-01 | T-20-03 |
| x-api-id: API-PRODUCT-02 | GET | /products/{id} | 服务详情 | PRODUCT-02 | T-20-03 |
| x-api-id: API-SESSION-01 | GET | /sessions | 会话列表与未读数 | SESSION-01 | T-40-03 |
| x-api-id: API-SESSION-02 | GET | /sessions/{id} | 会话详情与状态 | SESSION-02 | T-40-04 |
| x-api-id: API-SESSION-03 | GET | /sessions/{id}/messages | 消息列表 | SESSION-03 | T-40-02 |
| x-api-id: API-SESSION-04 | POST | /sessions/{id}/messages | 发送消息 | SESSION-04 | T-40-02 |
| x-api-id: API-SESSION-05 | POST | /messages/{id}/recall | 撤回消息 | SESSION-05 | T-40-03 |
| x-api-id: API-SESSION-06 | POST | /sessions/{id}/read | 标记已读 | SESSION-06 | T-40-03 |
| x-api-id: API-SESSION-07 | POST | /sessions/{id}/calls | 发起语音 / 视频通话 | SESSION-07 | T-50-01 |
| x-api-id: API-SESSION-08 | POST | /hangup | 接听 / 拒绝 / 挂断 | SESSION-08 | T-50-02 |
| x-api-id: API-SESSION-09 | GET | /sessions/{id}/calls | 通话记录 | SESSION-09 | T-50-02 |
| x-api-id: API-SESSION-10 | POST | /sessions/{id}/extra-time | 发起加时申请 | SESSION-10 | T-60-02 |
| x-api-id: API-SESSION-11 | POST | /extra-time/{id}/respond | 同意或拒绝加时 | SESSION-11 | T-60-02 |
| x-api-id: API-SESSION-12 | POST | /sessions/{id}/end | 结束服务 | SESSION-12 | T-60-03 |
| x-api-id: API-SESSION-13 | POST | /sessions/{id}/complaints | 投诉 / 举报 | SESSION-13 | T-40-05 |
| x-api-id: API-USER-01-GET | GET | /users/me | 个人资料读取与修改 | USER-01 | T-10-02 |
| x-api-id: API-USER-01-PATCH | PATCH | /users/me | 个人资料读取与修改 | USER-01 | T-10-02 |
| x-api-id: API-USER-02 | POST | /users/me/cancel | 注销账号申请 | USER-02 | T-10-02 |
| x-api-id: API-WALLET-01 | GET | /wallet | 钱包总览 | WALLET-01 | T-80-01 |
| x-api-id: API-WALLET-02 | POST | /wallet/withdrawals | 提现申请 | WALLET-02 | T-80-02 |
| x-api-id: API-WALLET-03 | GET | /wallet/transactions | 收支明细 | WALLET-03 | T-80-01 |
| x-api-id: API-WALLET-04 | GET | /wallet/withdrawals | 提现记录 | WALLET-04 | T-80-02 |
