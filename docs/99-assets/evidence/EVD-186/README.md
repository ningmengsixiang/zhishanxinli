# EVD-186 · 小程序全站按设计图还原（18 个业务页）

- 日期：2026-12-30
- 执行人：AI 开发代理（MainAgent）
- 关联任务卡：`docs/execution/task-miniprogram-design-restore.md`
- 基准：`智善心理/用户端（小程序）/` 页面设计图（750×1624）+ `智善心理在线_设计系统与UI_Kit规范/` v2.3.0 Token / 原生组件

## 证据文件

| 文件 | 内容 | 结果 |
| --- | --- | --- |
| `checks.txt` | `verify-tokens.py`、`verify-design-system.py`、小程序静态校验（19 个注册页面的 JS 语法 / JSON 解析 / WXML 事件处理器 / 组件声明 / 资源存在）、`verify_docs.py`、`verify_selfdev.py`、`check_matrix.py`、包体大小 | 全部 PASS；Token diff=0；checks=517；`MINI_STATIC_PAGES=19 bad=0`；332 行 0 警告；包体 1.5M |
| `api-mapping-smoke.txt` | Node 以真实本地 8080 后端响应跑页面数据映射（content / content-detail / counselor / listener / booking / assessments / assessment-detail / about / guide / profile / orders × 3 类型） | 全部 `loading=false`、`error=''`，字段映射成功 |
| `design-assets-sheet.jpg` | `miniprogram/assets/design/` 46 张裁剪设计资产总览 | 无空白裁剪；`call-orange.jpg` / `call-red.jpg` 已从设计图重裁为真实拨打/忙碌按钮 |

## 范围说明

- 按设计图重做 18 个业务页面（原生 WXML / WXSS / JS，无跨端框架）：
  `home`、`consult`、`listen`、`messages`、`mine`、`login`、`assessments`、`content`、`content-detail`、`counselor`、`listener`、`booking`、`orders`、`order-detail`、`chat`、`assessment-detail`、`profile`、`about`。
- 新增 `miniprogram/utils/design.js`（本地头像兜底与咨询师/倾听师卡片映射）、`miniprogram/assets/design/`（46 个设计图裁剪资产）；`app.wxss` 追加通用设计还原样式。
- 保留既有接口、登录、预约下单、支付/模拟支付、取消订单、评价、聊天轮询、资料保存、账号注销等业务逻辑；`orders?type=ASSESSMENT` / `about?type=guide` / `content?type=COURSE` 入口已打通。
- 未修改：后端 Java / 数据库 / 冻结基线文档 / 26 个 `zs-*` 原生 UIKit 组件；未提交 `miniprogram/project.config.json`、`miniprogram/project.private.config.json`。

## 验证边界

- 未在微信开发者工具内实际编译：该桌面客户端由猛爷打开，AI 不操作其 GUI / CLI；需猛爷重新编译后在模拟器逐页预览确认。
- 设计图裁剪为 750×1624 截图像素裁剪后转 JPEG；因设计图本身为位图，个别卡片文字与真人头像无法从原图拆分为独立可换数据字段，页面以真实接口数据填充、样式按设计图还原。