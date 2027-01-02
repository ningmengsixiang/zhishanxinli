# EVD-190 · 小程序咨询师端按设计稿还原（2027-01-02）

## 任务
猛爷验收指出「咨询师端没有按照设计图来」。本轮对照 `智善心理/咨询师端/` 设计稿重做小程序咨询师端核心页面，并补齐工作台/「我的」/钱包可达的完整闭环。

## 改动范围（全部在原生小程序 `miniprogram/`）
1. **工作台** `pages/counselor-workbench/*`：按 `心理咨询首页-2.png` / `首页-3.png` 全量重写为白底自定义头、头像+Hi 问候+三状态胶囊、右侧工作状态绿开关与收起/展开、白色三开关面板、浅蓝咨询数据/浅橙今日预计收益 zs-data-card（含排名行）、7 张独立快捷卡片、4+3 常用功能图标、底部四 Tab（工作台/消息/日程/我的）。
2. **咨询商品** `pages/counselor-packages/*`：改用真实接口 `GET/POST/PATCH /api/v1/app/counselor/products`，销售中/待上架 tabs、咨询方式/咨询单价/更新时间、排序+编辑、重新上架/提交审核、底部发布新商品弹层。
3. **我的** `pages/counselor-mine/*`（新增）：按 `心理咨询我的-2.png` 实现暖桃渐变头、头像/昵称/浏览、个人头衔与擅长方向橙卡、专业信息/执业档案卡、四数据（服务时长/专业受训/督导时长/个人体验）、五个菜单行（身份认证/我的相册/联系客服/意见反馈/关于我们）、底部四 Tab（我的激活）。
4. **我的钱包** `pages/counselor-wallet/*`（新增）：按 `心理咨询我的钱包.png` 实现暖桃渐变、总余额、平台余额/微信收付通余额双卡与提现按钮、提现记录/提现规则/收支明细/联系财务四行；直连 `GET /api/v1/app/wallet`。
5. **钱包子页**（新增）：
   - `pages/counselor-withdraw/*`：提现申请（金额、银行卡四要素），提交 `POST /api/v1/app/wallet/withdrawals`（带 Idempotency-Key）。
   - `pages/counselor-withdrawals/*`：提现记录列表，`GET /api/v1/app/wallet/withdrawals`，游标分页。
   - `pages/counselor-wallet-txns/*`：收支明细，`GET /api/v1/app/wallet/transactions`，Platform/WECHAT 筛选 + 游标分页。
6. **认证与派单细节还原**：
   - `counselor-apply`：去认证胶囊改为亮橙 `--zs-brand-primary`。
   - `counselor-cert-form`：实名页补「上传身份证 / 拍摄要求 / 仅用于实名认证」标题与提示，上传卡 288rpx；证书页按 `心理咨询证书认证.png` 使用暖桃渐变与 292rpx 上传卡；公益解答师页白底与「上传公益解答师证书」标题；提交按钮去掉 accessible 改亮橙，文案区分「提交 / 提交审核」；审核中/审核通过页对齐设计稿（导航标题、文案、按钮「去完善个人信息 / 进入首页」、橙色文档+金徽章插图）。
   - `counselor-dispatches`：等待接单文字/失败原因/接单按钮改为亮橙。
7. **组件与素材**：`zs-data-card` 新增 `icon-image`、排名行，三列居中指标；与设计系统副本 `智善心理在线_设计系统与UI_Kit规范/tokens_and_code/MiniProgram/components/zs-data-card/*` 同步；`miniprogram/assets/counselor/` 从设计稿裁出 35 个图标（工作台 20 + 我的/钱包/底部 Tab 15）+ 默认头像，共 36 个文件。
8. `app.json` 注册新增 5 页，现共 31 页。

## 验证
- `node --check` 全部改动 JS PASS。
- `TOKEN_CONSISTENCY_PASS diff=0`（五端 token 一致）。
- `DESIGN_SYSTEM_VERIFY_PASS checks=517 docs=6 logos=3 icons=16 mini_components=26`。
- `verify_docs PASS`、`verify_selfdev PASS`、`check_matrix 通过 332 行 0 警告`。
- 静态审计：`PAGES=31 MISSING_PAGE_FILES=0 MISSING_ASSETS=0 MISSING_HANDLERS=0`；咨询师端 WXSS 裸 hex=0。
- 钱包接口实测（用户 154）：`GET /wallet` 返回 wechatBalanceCent=7200、wechatWithdrawableCent=7200；`GET /wallet/transactions` 返回结算流水（2400 分入账，余额 7200 分）；`GET /wallet/withdrawals` 返回空列表（尚未提交提现）。
- 输出留档：`verify-output.txt`。

## 未验证 / 遗留
- 微信开发者工具 CLI 服务端口关闭，本轮未做模拟器截图/真机走查，需猛爷在微信开发者工具重新编译查看。
- 工作台 7 个常用功能中仅「咨询商品」「我的钱包」已落地；时间设置、服务评价、聊天设置、消息设置、特殊约定仍为「即将开放」。
- 「我的」页专业信息/执业档案、我的相册、联系客服、意见反馈等二级页尚未建设；粉丝数暂为 0，浏览数取工作台今日主页访客。
- 设计稿全套约 70 张，本轮聚焦工作台/我的/钱包/认证/派单/咨询商品，其余（日程、消息、来访管理、订单详情、时间设置、服务评价、特殊约定、专业信息、执业档案、相册等）仍待后续逐页复刻。
- `counselor-mine` 的「专业信息/执业档案」点击与「来访管理」「日程」等入口目前为 toast 占位；提现仅校验与提交接口，未在真机走完审核打款全流程。
