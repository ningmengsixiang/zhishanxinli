---
project_id: zhishanxinli-v2
doc_id: TASK-MINIPROGRAM-DESIGN-RESTORE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-30
changelog:
  - 1.1.0 | 2026-12-30 | 建立小程序全站按设计图还原任务卡（EVD-186）
---

# 任务卡 · 小程序全站按设计图还原（原生 WXML / WXSS / JS）

- 任务号：EVD-186（小程序设计还原批次）
- 日期：2026-12-30
- 依据：`智善心理/用户端（小程序）/` 71 张设计图 + `智善心理在线_设计系统与UI_Kit规范/` v2.3.0
- 范围：仅 `miniprogram/` 与 `docs/99-assets/evidence/EVD-186/`；不变更后端接口、数据库、冻结基线、`zs-*` 原生 UIKit 组件

## 范围

1. 按设计图逐页重做 18 个业务页面（原生小程序，非 uni-app/Taro）：
   `home`、`consult`、`listen`、`messages`、`mine`、`login`、`assessments`、`content`、`content-detail`、`counselor`、`listener`、`booking`、`orders`、`order-detail`、`chat`、`assessment-detail`、`profile`、`about`。
2. 资产：`miniprogram/assets/design/` 46 个设计图裁剪 JPEG；重裁 `call-orange.jpg` / `call-red.jpg` / `wiki-tab-*.jpg` 修正空白与文字残留。
3. 逻辑：保留既有登录、预约下单、倾诉下单、测评提交、模拟支付、订单取消/评价、会话轮询与发送、资料保存、账号注销、反馈等业务；新增 `utils/design.js` 本地头像兜底与卡片映射。
4. 文档：`docs/99-assets/evidence/EVD-186/{README.md,checks.txt,api-mapping-smoke.txt,design-assets-sheet.jpg}`；更新 `state.json`、`handoff.md` 与本任务卡。

## 非目标

- 不改后端 Java、数据库 DDL/DML、管理端、冻结基线 REQ/SC/MATRIX、设计系统文档 01–06。
- 不提交 `miniprogram/project.config.json`、`miniprogram/project.private.config.json`（本机开发者工具配置）。

## 验收命令与结果

| 命令 | 结果 |
| --- | --- |
| `python3 scripts/verify-tokens.py` | `TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS` |
| `python3 scripts/verify-design-system.py` | `DESIGN_SYSTEM_VERIFY_PASS: checks=517 docs=6 logos=3 icons=16 mini_components=26` |
| 小程序静态校验（`app.json` 19 页：js/json/wxml/wxss 存在、`node --check`、JSON 解析、WXML 事件处理器、`zs-*` 组件声明） | `MINI_STATIC_PAGES=19 bad=0` |
| `python3 docs/verify_docs.py` | exit 0 |
| `python3 docs/verify_selfdev.py` | exit 0 |
| `python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0` | `通过：332 行，0 个警告` |
| `node /tmp/zs_harness.js`（mock wx + 本地 8080 真实接口） | 12 个页面/模式加载成功：`loading=false`、`error=""`；订单三类均正常（当前账号无订单，count=0） |

## 修改文件

- 页面：`miniprogram/pages/{home,consult,listen,messages,mine,login,assessments,content,content-detail,counselor,listener,booking,orders,order-detail,chat,assessment-detail,profile,about}/*`（js/json/wxml/wxss，login 仅 json/wxml/wxss）
- 全局：`miniprogram/app.wxss`
- 工具：`miniprogram/utils/design.js`、`miniprogram/utils/format.js`
- 资产：`miniprogram/assets/design/`（新增/重裁）
- 证据与文档：`docs/99-assets/evidence/EVD-186/*`、`docs/execution/state.json`、`docs/execution/handoff.md`、本任务卡

## 遗留 / 未验证

- 未在微信开发者工具内实际编译预览（桌面客户端无法由 AI 操作）；需猛爷手动「编译」后逐页核对设计图并反馈截图差异。
- `orders?type=ASSESSMENT` 后端当前返回空列表，页面用空态 CTA「去做测评」衔接，未伪造订单数据。
- 设计图为位图，真人头像与卡片文案无法拆出独立原始素材，页面以真实 API 数据 + 本地裁剪图兜底还原版式。