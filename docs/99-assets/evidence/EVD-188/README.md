# EVD-188 · 业务闭环补缺（倾听师入驻 / 服务包 / 支付 / 通话 / 结算）

- 日期：2026-12-31
- 触发：EVD-187 指出 3 个 P0 与多个 P1；猛爷要求“根据业务线所缺，把这个项目做完整，明确每个端、每个用户要做什么并形成闭环”。
- 关联文档：`docs/01-requirements/ROLE-FUNCTION-MATRIX-001.md`

## 修复内容（P0）
1. **服务包管理**：新增倾听师端服务包列表/新建/修改接口、管理端列表与上下架接口、管理端“倾听服务包”页面与菜单；`listening_package` 不再依赖 SQL 手工插入（实测新建 id=5 并可上下架）。
2. **订单结算与履约数据**：`OrderEvaluationService` 在评价提交与评价超时完成时调用 `WalletService.settleOrder`（20% 佣金 / 80% 入账、幂等）并累加 `counselor.service_count`；`WalletService` 区分倾听/咨询流水备注；新增 `ZhishanBackgroundJobs` 注册全部扫描任务（含 `scanSettlement`）。
3. **咨询师/倾听师端客户端**：原生小程序新增倾听师工作台、入驻认证、派单记录、服务包管理 4 个页面，并在“我的”增加“我是倾听师”入口；用户端补齐“倾诉付款”页、语音/视频通话页、会话通话条；修复详情页证书 `[object Object]`。

## 实测证据（真实后端 8080 + 小程序页面逻辑 Node mock wx + 管理端 Playwright）
- 主链路：`listener`（详情证书显示“实名认证 / 倾听师”，CTA ¥30）→ `listen-pay`（语音 30 分钟，¥30）→ 新建订单 990059 → 模拟支付（PENDING_SERVE）→ 工作台（在线、3 单）→ 派单 990055（可接单）→ 接单成功进入会话 19 → 结束服务（PENDING_EVALUATE）→ 订单详情提交评价 → COMPLETED。
- 结算：`wallet_transaction` 新增 `order_id=990059 amount_cent=2400 balance_after=7200 remark=倾听订单-分账收入 idempotency_key=settle:990059:INCOME`；`wallet_account` 余额 7200；`counselor.service_count` 0→1。后台任务在服务重启后已为历史完成单 990057/990058 各结算 2400。
- 管理端：`scripts/check-listening-packages.mjs` 输出 HAS_NEW_PACKAGE/HAS_30MIN/HAS_HEADER/AFTER_OFF_SHELF/AFTER_ON_SALE 均 true，PAGE_ERRORS []；截图 `admin-listening-packages.png`、`admin-listening-packages-after-toggle.png`。
- 后端单测：`mvn -pl ruoyi-admin -am test -Dtest='Listening*Test,CounselorProfileServiceTest,CounselorCertificationServiceTest'` 通过；`mvn -pl ruoyi-admin -am package -DskipTests` 成功。

## 影响文件
- 后端：`ListeningPackageService.java`、`AdminListeningPackageService.java`、`AdminListeningPackageController.java`、`ZhishanBackgroundJobs.java`、`ListenMapper.java`、`ListeningController.java`、`OrderEvaluationService.java`、`WalletService.java`、`CounselorProfileService.java`、`CounselorMapper.java`、`CounselorAccountService.java`、两个 Configuration、两个测试 Fake。
- 管理端：`ListeningPackages.vue`、`routes/core.ts`、`AdminShell.vue`、`api/zhishan-admin.ts`、`scripts/check-listening-packages.mjs`。
- 小程序：`app.json`、`mine`、`listener`、`chat`、新增 6 个页面目录（listen-pay / listen-call / counselor-apply / counselor-workbench / counselor-dispatches / counselor-packages）。

## 尚待后续
- 独立提现客户端页；咨询师端 93 张设计稿逐页像素级复刻；iOS/Android/鸿蒙原生 App 工程；证书真实图片上传（当前演示为链接输入）。
