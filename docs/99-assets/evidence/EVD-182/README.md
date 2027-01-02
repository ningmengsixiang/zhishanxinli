---
project_id: zhishanxinli-v2
doc_id: EVD-182
doc_type: EVIDENCE
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
---

# EVD-182 · 小程序登录失败修复：超长 User-Agent 写入 user_login_log.ua 截断

- 日期：2026-12-29
- 现象：微信开发者工具内小程序点「手机号一键登录」失败；后端 `/tmp/zhishan-admin-ui.log` 显示 `POST /api/v1/app/auth/login/miniapp-phone` 抛 `Data truncation: Data too long for column 'ua' at row 1`（HTTP 500 `数据处理失败，请联系管理员`）。
- 根因：`user_login_log.ua` 为 `VARCHAR(255)`，微信开发者工具/小程序请求的 `User-Agent` 超过 255 字符；原 `AppAuthService.appendLog` 未截断直接入库。
- 修复：`AppAuthService.appendLog` 入库前将 `User-Agent` 按字符截断至 255（不改列定义/冻结 schema）；新增回归测试 `AppAuthServiceTest.miniappPhoneLoginTruncatesLongUserAgentForLoginLog`；重建 `ruoyi-admin.jar` 并以原环境变量重启本地 8080 后端。
- 验证（`checks.txt`）：`AppAuthServiceTest` 通过（rc=0）；422 字符 UA 调用小程序登录返回 `code=0` 且有 token；DB 最新 `user_login_log.ua` 长度 255；管理端经 5778 代理登录仍 `code=0`。
- 边界：仅改后端 UA 日志截断与单测；不改冻结文档/数据库结构/接口字段；本地测试库登录日志新增测试记录。