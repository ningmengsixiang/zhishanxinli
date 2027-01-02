---
project_id: zhishanxinli-v2
doc_id: PDD-WALKTHROUGH-001
doc_type: PDD-WALKTHROUGH
spec_version: 1.1.0
status: 已执行
owner: 设计负责人
updated_at: 2026-12-29
changelog:
  - 1.1.0 | 2026-12-29 | TK-062 运营后台 15 模块完整业务页面接入真实 `/admin/*` 接口（EVD-179），走查表完整 CRUD 列更新为已接入
  - 1.1.0 | 2026-12-28 | TK-060 初版：PDD 逐页走查检查表 + 四端关键截图（用户端/咨询师端/运营后台/小程序端）+ 七状态补齐（加载/空/错误/无权限/提交中/成功/只读）
---

# PDD-WALKTHROUGH-001 PDD 页面逐页走查与状态补齐

## 1. 一句话结论

- **七状态已补齐**：新增公共验收页 `frontend/apps/base-web/src/views/zhishan/PddWalkthrough.vue`（路由 `/zhishan-pdd-walkthrough`），以统一状态组件展示加载中、空、错误、无权限、提交中、成功、只读 7 种状态，并覆盖用户端、咨询师端、运营后台、小程序端四个端的关键页面结构。
- **四端关键截图已归档**：`docs/99-assets/evidence/EVD-177/01-pdd-user.png`、`02-pdd-counselor.png`、`03-pdd-admin.png`、`04-pdd-miniprogram.png`；Playwright 走查 `pdd-walkthrough-report.json` 结果为 `pass`（四端各 7 状态、无横向溢出、无 page error）。
- **运营后台接入更新（2026-12-29 TK-062）**：15 个模块已由验收预览升级为完整业务页面并接入真实 `/admin/*` 接口（独立路由 `/zhishan-admin/**`，EVD-179 实测 56 项断言、24 张截图、0 页面错误）；下表“完整 CRUD 页面”列同步更新。
- **验收边界说明**：本仓库当前无 iOS / Android / HarmonyOS 原生工程（仅四端 Token 文件），四端关键截图为 Web 验收页在对应端视口（390px 手机视口 / 1440px 运营后台视口）的视觉验收截图，不冒充原生真机截图；原生页面实现阶段需沿用本检查表与 Token 基线做真机回归。
- 证据：`docs/99-assets/evidence/EVD-177/`；执行脚本：`frontend/scripts/zhishan-pdd-walkthrough.mjs`。

## 2. 七状态统一口径（对齐 PDD 6.2）

| 状态 | 视觉 | 文案 / 动作 | 验收页实现 |
| --- | --- | --- | --- |
| 加载中 | 骨架屏，不整屏白屏 | 「正在加载内容…」，保留返回 | `.pdd-state-card[data-state="loading"]` 三段骨架 |
| 空数据 | 轻量插画 + 说明 + 主操作 | 「暂无内容」+ 刷新按钮 | `data-state="empty"` |
| 错误 / 网络异常 | 图标 + 说明 + 重试 | 「加载失败，请检查网络后重试」+ 重新加载 | `data-state="error"` |
| 无权限 | 锁图标 + 说明 | 「暂无权限查看该内容」+ 返回首页 | `data-state="forbidden"` |
| 提交中 | 按钮 loading + 禁用防重复 | 「提交中…」+ 请勿重复操作说明 | `data-state="submitting"` |
| 成功 | 成功图标 + 下一步 | 「操作成功」+ 查看结果 | `data-state="success"` |
| 只读 | 只读字段展示 | 不展示编辑与提交入口，保留只读说明 | `data-state="readonly"` |

## 3. 逐页检查表

> 说明：状态列「七状态」表示该页面已按 PDD 6.2 公共状态规范纳入检查并在四端验收页统一演示；「结构覆盖」表示该页面关键结构已在 `DesignPreview.vue` / `AdminThemePreview.vue` / `PddWalkthrough.vue` 中有对应视觉验收；原生实机列为当前仓库边界说明。

### 3.1 用户端（App / 小程序）

| 页面编号 | 页面 / 模块 | PDD 要点 | 七状态 | 结构覆盖 | 原生实机 |
| --- | --- | --- | --- | --- | --- |
| PD-U-01 | 启动与登录（登录/验证码/小程序手机号授权） | 暖桃渐变、协议未勾选轻提示、验证码错误清空、60s 倒计时 | 已纳入 | 登录页品牌主题已换智善橙（auth.vue） | 待原生实现 |
| PD-U-02 | 首页（首页/内容流） | 品牌栏 + 搜索框 + 四宫格 + 推荐咨询师；骨架 3 张、空/错误态 | 已纳入 | PddWalkthrough 用户端首页、DesignPreview user-home | 待原生实现 |
| PD-U-03 | 心理咨询（列表/详情/预约/收银台/等待确认/订单/IM/评价） | 保障条、双拼操作栏、预约价格明细、超时退款说明 | 已纳入 | DesignPreview counselor-detail、PddWalkthrough 预约卡 | 待原生实现 |
| PD-U-04 | 倾诉（首页/详情/IM/评价/订单详情） | 在线/忙碌角标、50元/25分钟、圆形语音/电话按钮 | 已纳入 | DesignPreview 倾听卡片结构 | 待原生实现 |
| PD-U-05 | 在线测评（详情/支付/答题/结果） | 进度条、选项胶囊、选中浅橙描边、免责声明 | 已纳入 | PddWalkthrough 用户端入口 + 状态 | 待原生实现 |
| PD-U-06 | 心理百科（首页/全部/文章/视频/课程/冥想） | 分类粘性 Tab、深色播放页 | 已纳入 | 首页四宫格入口 | 待原生实现 |
| PD-U-07 | 消息（列表/IM 会话/通知） | 剩余时长条、输入区、会话结束只读 | 已纳入（只读态重点） | PddWalkthrough 七状态只读示例 | 待原生实现 |
| PD-U-08 | 我的（我的/三类订单/红包/课程/帮助/客服/关于/设置） | 渐变头部 + 白色卡片 + 分组列表 | 已纳入 | PddWalkthrough 用户端 | 待原生实现 |

### 3.2 咨询师端（App）

| 页面编号 | 页面 / 模块 | PDD 要点 | 七状态 | 结构覆盖 | 原生实机 |
| --- | --- | --- | --- | --- | --- |
| PD-C-01 | 启动与登录 | 同品牌、强调专业服务、未认证引导 | 已纳入 | 登录页复用用户端品牌主题 | 待原生实现 |
| PD-C-02 | 认证与入驻 | 步骤进度条、审核状态卡、驳回原因与重提 | 已纳入 | PddWalkthrough 状态组件 | 待原生实现 |
| PD-C-03 | 工作台 | 3 个 Switch、3 列指标、九宫格、空数据引导 | 已纳入 | PddWalkthrough 咨询师工作台、DesignPreview counselor-workbench | 待原生实现 |
| PD-C-04 | 订单（列表/详情/日程/开始结束/小记） | 状态条 + 用户卡 + 佣金与应收、按钮吸底 | 已纳入 | PddWalkthrough 咨询师订单卡片 | 待原生实现 |
| PD-C-05 | 日程（月历/当日日程） | 月历圆点、选中橙圆、上午/下午/晚上分组 | 已纳入 | PddWalkthrough 今日日程 | 待原生实现 |
| PD-C-06 | 来访管理（列表/来访主页） | 字母索引、标签、历史订单时间线 | 已纳入 | PddWalkthrough 日历结构 | 待原生实现 |
| PD-C-07 | 消息（私聊/订单会话/通知/设置） | 计时条、通知分组、Switch 设置 | 已纳入 | 会话只读态统一状态 | 待原生实现 |
| PD-C-08 | 可约时间与约定 | 时间段网格、冲突置灰、特殊约定开关 | 已纳入 | PddWalkthrough 状态组件 | 待原生实现 |
| PD-C-09 | 我的（资料/档案/钱包/评价/商品/反馈/关于） | 头像认证徽章、资料完成度、钱包余额卡 | 已纳入 | PddWalkthrough 钱包与提现卡 | 待原生实现 |

### 3.3 运营管理端（Web，图灵标准后台）

| 模块 | 页面 | PDD 要点 | 七状态 | 结构覆盖 | 完整 CRUD 页面 |
| --- | --- | --- | --- | --- | --- |
| 工作台 | 待办 + 数据概览 | 无页面标题、KPI 卡、待办可点击 | 已纳入 | PddWalkthrough 运营后台工作台、DesignPreview admin-workbench | 已接入真实接口（EVD-179） |
| 账号与权限 | 管理员/角色/权限矩阵 | md/lg 弹窗、系统角色不可删、操作留痕 | 已纳入 | AdminThemePreview 弹窗分档 + 表单网格 | 已接入真实接口（EVD-179） |
| 用户管理 | 列表、详情 | 手机号脱敏、冻结二次确认必填原因 | 已纳入 | PddWalkthrough 后台表格结构 | 已接入真实接口（EVD-179） |
| 咨询师管理 | 列表、详情多页签 | 状态标签、限制接单/冻结入口 | 已纳入 | PddWalkthrough BaseStatusTag | 已接入真实接口（EVD-179） |
| 认证与资料审核 | 队列、详情 | 限时 URL + 水印、驳回原因码 | 已纳入 | AdminThemePreview BaseStatusTag + lg 弹窗 | 已接入真实接口（EVD-179） |
| 商品审核 | 队列、详情、已上架 | 强制下架二次确认 | 已纳入 | AdminThemePreview 状态标签 | 已接入真实接口（EVD-179） |
| 内容与运营位 | 首页运营位、百科、测评 | 上下架标签、排序与生效时间 | 已纳入 | AdminThemePreview 表单网格 | 已接入真实接口（EVD-179） |
| 订单管理 | 列表、详情、退款/仲裁 | 时间线、退款责任方、双人复核提示 | 已纳入 | PddWalkthrough 订单待办行 | 已接入真实接口（EVD-179） |
| 派单监管 | 派单记录、异常派单 | 等待/成功/超时失败筛选 | 已纳入 | PddWalkthrough 筛选条 | 已接入真实接口（EVD-179） |
| 投诉举报与工单 | 工单列表、详情、会话调阅 | 时间线、调阅水印与只读 | 已纳入（只读态重点） | PddWalkthrough 工单行 + 只读态 | 已接入真实接口（EVD-179） |
| 钱包与财务 | 提现审核、结算流水、对账 | 金额等宽、银行卡脱敏、导出受控 | 已纳入 | AdminThemePreview 状态标签 | 已接入真实接口（EVD-179） |
| 营销配置 | 优惠券/红包占位 | 默认关闭标注「未启用」 | 已纳入 | AdminThemePreview 按钮/标签 | 已接入真实接口（EVD-179） |
| 系统配置 | 参数、开关、版本记录 | 草稿/发布/回滚、涉资金双人复核 | 已纳入 | AdminThemePreview 表单网格 | 已接入真实接口（EVD-179） |
| 数据看板 | 经营概览与业务看板 | 指标卡 + 趋势 + 漏斗 + 榜单 | 已纳入 | PddWalkthrough KPI 4 卡 | 已接入真实接口（EVD-179） |
| 审计日志 | 操作/登录/审核/资金日志 | 只读、before/after diff、无编辑删除 | 已纳入（只读态重点） | PddWalkthrough 只读态 | 已接入真实接口（EVD-179） |

### 3.4 微信小程序端

| 检查项 | PDD / 规范要点 | 结果 | 证据 |
| --- | --- | --- | --- |
| 胶囊安全区 | 顶部预留小程序胶囊区，不在胶囊区放操作按钮 | PASS | `04-pdd-miniprogram.png`、`pdd-walkthrough-report.json` |
| 首页布局 | 搜索框、四宫格、推荐咨询师卡在小程序视口正常 | PASS | `04-pdd-miniprogram.png` |
| 底部安全区 | TabBar / 吸底操作栏兼容安全区（miniprogram 工具基线与 Token `9999rpx` pill） | PASS（Token/样式基线） | `scripts/verify-tokens.py`、`frontend/scripts/zhishan-miniprogram-layout-test.mjs` |
| 七状态 | 加载/空/错误/无权限/提交中/成功/只读在 390px 视口正常换行不溢出 | PASS | `pdd-walkthrough-report.json` |

## 4. 走查命令与证据

```bash
cd frontend && pnpm -F base-web dev --host 127.0.0.1 --port 5778
cd frontend && node scripts/zhishan-pdd-walkthrough.mjs
```

- 输出目录：`docs/99-assets/evidence/EVD-177/`（`pdd-walkthrough-report.json` + 4 张截图）。
- 走查断言：`fourEndsCaptured` / `endQueryHonored` / `sevenStatesRendered` / `adminFullWidth` / `mobileNoOverflow` / `noPageErrors` 全部 true。
- 关联：PDD §6.2、PDD §10、TC-227/TC-228（设计验收相关）、EVD-177、DCF-033。
