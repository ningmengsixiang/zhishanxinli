# EVD-189 · 咨询师/倾听师小程序入驻与原生页面设计还原

- 日期：2027-01-02
- 触发：猛爷要求「咨询师和倾听师可以在小程序里入驻；咨询师端/倾听师端小程序原生页面遵循现有设计规范与品牌设计系统，并按咨询师端设计稿优化」。
- 关联：DCF-042、`docs/execution/task-counselor-cert-onboarding-ui.md`
- 环境：MacBook Pro（`client:582478:1748680405720644`），backend 8080（PID `/tmp/zhishan-backend.pid`）、admin 5778（`/tmp/zhishan-admin.pid`）、MySQL 3307、Redis 6380。

## 本轮落地
1. **小程序入驻（咨询师 / 倾听师共用六类认证）**
   - `pages/counselor-apply` 重写为「我的认证」：实名认证、公益解答师、倾听师、心理咨询师、督导师、精神科医师六类，已认证/审核中/去认证/重新认证状态胶囊；认证齐全展示「进入工作台」。
   - 新增 `pages/counselor-cert-form`（已注册 `app.json`，共 26 页）：实名认证上传身份证正反 + 姓名/证件号/有效期；专业认证上传执业证书 + 证书编号 + 发证时间（日期选择）+ 拍摄要求弹窗；审核中 / 审核通过 / 驳回状态页。
   - `utils/request.js` 新增 `upload()`（`wx.uploadFile` + Bearer），调用后端 `POST /api/v1/app/files`。
2. **后端认证材料上传**
   - `AppFileController`：JPG/PNG/WEBP、≤5MB，落盘 `${java.io.tmpdir}/zhishan-uploads`，返回 `{url,name,size}`；未登录拒绝。
   - `ZhishanUploadConfiguration`：`/uploads/**` 静态映射；`SecurityConfig` 放行 GET `/uploads/**`。
3. **咨询师端设计还原（设计稿 → WXML/WXSS，Token 化，无裸色值）**
   - `counselor-workbench`（工作台）、`counselor-dispatches`（派单记录）、`counselor-packages`（咨询商品/销售中-待上架 + 编辑弹层）、`counselor-apply`、`counselor-cert-form`。
   - `zs-data-card` 重做为工作台「浅色标题条 + 白色指标区」，小程序与设计系统副本同步。
   - `listen-pay`、`listen-call`、`mine` 同步 token 化（去 emoji 图标 / 去裸 hex）。
   - 新增 7 个 96×96 认证/相机图标：`miniprogram/assets/icons/`。

## 实测证据
- **后端构建**：`mvn -q -pl ruoyi-admin -am -DskipTests package` → EXIT=0，jar 重建成功；重启后 `Started RuoYiApplication in 5.68s`，`GET /` HTTP 200。
- **上传接口**：`POST /api/v1/app/files`（Bearer 测试用户 154，PNG 553B）→ `code=0`，`url=http://127.0.0.1:8080/uploads/c5e4f1095a0440f28b4e102cb0e8c703.png`；匿名 GET 该 URL → HTTP 200 `image/png` 553B；无 Token 调用 → `AUTH_FORBIDDEN` 拒绝。见 `api-upload-response.json`。
- **认证提交 → 审核通过闭环**：用户 154 提交 `COUNSELOR`（`certNo=ZS-TEST-COUNSELOR-001, issueDate=2025-06-01, certImages=[上传返回 URL]`）→ `status=PENDING recordId=33`；管理端 `GET /admin/reviews?status=PENDING` 出现 `CERT-33 · 测试倾听师 · 心理咨询师认证`；`POST /admin/reviews/CERT-33/decision {"decision":"APPROVE"}` → `APPROVED`；小程序查询 `GET /api/v1/app/counselor/certifications?type=COUNSELOR` → `COUNSELOR APPROVED`，`summary.verifiedTypes=[REAL_NAME, LISTENER, COUNSELOR]`、`canListProduct=true`、`canReceiveDispatch=true`。见 `api-certifications-counselor-after.json`、`api-admin-review-cert33.txt`。
- **接口与页面字段对齐**：`GET /counselor/workbench`（entries / commonFunctions / switches / certification）、`GET /counselor/listening-packages`（items/packageId/status ON_SALE）、`GET /counselor/dispatch-records`（items/dispatchId/packageName/serviceModeLabel/priceCent）与页面 JS 读取字段核对一致。
- **静态校验**：改动 JS 全部 `node --check` 通过；改动 WXSS 裸 hex 计数 0；26 页 `STATIC_PAGE_CHECK_PASS`（页面文件齐全、WXML 事件处理函数存在、跳转页面已注册、`/assets` 路径存在、组件路径可解析）。
- **设计系统门禁**：`TOKEN_CONSISTENCY_PASS diff=0`；`DESIGN_SYSTEM_VERIFY_PASS checks=517 docs=6 logos=3 icons=16 mini_components=26`。
- **文档门禁**：`docs/verify_docs.py` RC=0；`docs/verify_selfdev.py` RC=0（332/332）；`check_matrix.py draft --version 1.0.0` PASS 332 行 0 警告。
- **服务状态**：backend 8080、admin `http://127.0.0.1:5778/zhishan-admin/login`（HTTP 200）在线。

## 未验证 / 边界
- 本轮未能在微信开发者工具内编译截图：devtools CLI 服务端口关闭，未做模拟器/真机视觉验收；新页面按设计稿静态还原与字段核对，需猛爷在开发者工具重新编译后走查。
- 仅本轮涉及的 8 个页面 + `zs-data-card` 完成 token 化；其余老页面仍存在历史裸色值（未在本轮全站替换）。
- 工作台工具区的「我的钱包 / 时间设置 / 服务评价 / 聊天设置 / 消息设置 / 特殊约定」仍为「即将开放」提示，未新建对应页面。
- 未修改 `miniprogram/project.config.json` / `project.private.config.json`（本地 IDE 配置，不提交）。
