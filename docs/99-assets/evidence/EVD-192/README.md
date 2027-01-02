# EVD-192 · 咨询师端独立二级子页还原（专业信息 6 维 / 执业档案 5 子页 / 相册交互）（2027-01-02）

## 任务
猛爷在 EVD-191 后要求「继续」。本轮继续按 `智善心理/咨询师端/` 拆分出的独立 PNG 设计稿，把专业信息 6 个擅长维度、执业档案 5 个独立子页、相册预览/修改封面/上传/分享等二级页面逐张做成独立原生页面，并接通真实后端。

## 新增 6 个原生页面（均 `navigationStyle:custom`、四件套齐全、Token 化）
| 页面 | 对应设计稿 | 功能 / 接口 |
| --- | --- | --- |
| `counselor-specialty-tags` | `专业信息/擅长方向.png`、`擅长群体.png`、`咨询风格.png`、`擅长的服务.png`、`咨询流派.png`、`语言能力.png` | 一个页按 `?dimension=specialties\|audience\|styles\|services\|schools\|languages` 复用 6 套维度：顶部搜索；已选胶囊（橙框，可 × 删除，最多 12 个）；`specialties` 为左侧 9 分类栏（亲子教育/情绪压力/恋爱情感/婚姻家庭/个人成长/人际关系/职场发展/心理健康/性心理）+ 右侧标签组，其余为单组/分组标签；底部保存 → 读取 `GET /counselor/profile` 的 `SPECIALTY` payload 合并 `payload[dimension]` 后 `PATCH /counselor/profile {category:'SPECIALTY'}`（保留已有 `specialties`） |
| `counselor-archive-intro` | `执业档案/个人介绍.png`、`咨询师寄语.png` | `?type=intro\|message` 复用：灰底大白卡 textarea + `n/500` 字数 + 「看看别人怎么写」示例选择填入 + 底部 清空/保存；读取 `PRACTICE_INTRO` payload 合并后 `PATCH /counselor/profile` |
| `counselor-archive-basic` | `执业档案/基本信息.png` | 姓名 / 实名认证 / 性别 / 生日 / 婚姻状况 / 民族 / 微信号 / 邮箱 / 所在地；实名认证跳 `counselor-apply` 并读取 `GET /counselor/certifications` 的 `REAL_NAME` 状态；性别/婚姻/民族/生日/所在地用 picker（region 拼接省市区）；保留既有 payload 中未展示的 `education/yearsExp/ageRange` 后合并提交 `PRACTICE_BASIC`；前端校验姓名≥2、性别必选、邮箱格式；提交后提示已提交审核返回执业档案 |
| `counselor-archive-titles` | `心理咨询我的/个人头衔.png` | 头衔输入卡（请添加个人头衔 + 添加，支持键盘完成）；已添加头衔标签 `(n/3)` 可 ×；清空/提交审核；读取 `PRACTICE_TITLES` payload（无则回退 `counselor.titleTags`），校验 1–3 个、每个≤20 字、去重，合并 PATCH `PRACTICE_TITLES` |
| `counselor-archive-venue` | `执业档案/咨询场地.png` | 咨询场地 picker（机构提供/个人工作室/医院/学校/线上/其他）、所在地区 region picker、详细地址 input；读取并合并 `PRACTICE_INTRO` payload 后保存 |
| `counselor-homepage-preview` | `心理咨询我的/个人主页.png`、`心理咨询相册/预览.png`、`预览/修改封面.png` | 个人主页预览：封面、交易保障条、姓名/审核标/价格、头衔标签、服务经验 4 指标（服务时长、从业年限取 `basic.yearsExp`、培训段数、好评率）、可约提示/地区、5 个 Tab（个人介绍/擅长方向/个人专栏/咨询感受/可约时间）；读取 profile + `/counselors/{id}/evaluations` + `/counselor/albums` + `/counselors/{id}/products` + 当月/次月 `/counselor/schedule`；底部 分享/修改封面；修改封面弹层（拍照/从相册获取/取消）→ 上传 `/api/v1/app/files` → 相册 add → 按 imageUrl 找 id → setCover → reload；分享弹层（微信/朋友圈/QQ/微博/取消）带 `onShareAppMessage` |

## 改造与接线
- `counselor-profile-info`：6 行擅长维度改为 `data-key` 传递，点击跳对应 `counselor-specialty-tags?dimension=...`；右上 `+` 默认进 `specialties`。
- `counselor-archive`：个人介绍 → `archive-intro?type=intro`；咨询师寄语 → `?type=message`；基本信息 → `archive-basic`；个人头衔 → `archive-titles`；咨询场地 → `archive-venue`。缓存 `PRACTICE_INTRO` payload，更换头像 PATCH 时用 `Object.assign({}, payload, {avatar})` 合并，修复只传 `avatar` 会覆盖同条目其他字段的 bug。
- `counselor-album`：底部「预览」改跳 `counselor-homepage-preview`；「分享」打开设计稿样式底部弹层（微信/朋友圈/QQ/微博/取消）；右下 FAB `+` 先弹底部上传弹层（拍照/相册/取消）再走上传；补 `onShareAppMessage`。
- 后端修复：`CounselorProfileService` 的 `PRACTICE_INTRO` 保存改为 `normalized.containsKey("intro") ? (intro == null ? "" : intro) : counselor.bio()`，使个人介绍清空后能真正清空 `counselor.bio`（原先空值回退旧值，清空无效）。
- `app.json` 注册 6 个新页：总页数 56，其中 `pages/counselor-*` 36 页。

## 验证（2027-01-02 19:52 CST，执行人：AI 工程代理，环境 macOS + 本地服务）
- 小程序静态审计：`PAGES 56`、`MISSING_FILES 0`、`MISSING_HANDLERS 0`、`MISSING_ASSETS 0`、`UNDEFINED_TOKENS 0`、`ROUTES_NOT_IN_APP 0`、`JS_ERRORS 0`、新增/改动页 WXSS 裸 hex 0。
- `verify-tokens.py`：`TOKEN_CONSISTENCY_PASS: diff=0 platforms=iOS-UIKit,Android-View,HarmonyOS-ArkUI,MiniProgram-Native,WebCSS`。
- `verify-design-system.py`：`DESIGN_SYSTEM_VERIFY_PASS: checks=517 docs=6 logos=3 icons=16 mini_components=26`。
- `docs/verify_docs.py` PASS（exit 0）；`docs/verify_selfdev.py` PASS（exit 0）；`check_matrix.py`：通过 332 行，0 个警告。
- 后端定向单测：`CounselorProfileServiceTest` 7/7、`CounselorWorkbenchServiceTest` 4/4 通过；重建 `ruoyi-admin.jar` 并重启 8080（PID 31012）。
- 接口实测（用户 154 / counselor 21，Bearer，`/api/v1/app`）：`counselor/profile`、`counselors/21/evaluations`、`counselors/21/products`、`counselor/albums`、`counselor/schedule` 全部 HTTP 200；`PATCH profile` 的 `SPECIALTY`（6 维合并 + 恢复）、`PRACTICE_INTRO`（保存 + 清空）、`PRACTICE_BASIC`、`PRACTICE_TITLES` 全部 HTTP 200 code 0，`homepage.intro` 清空后为空串、`specialties` 保持 `['情绪压力','人际关系']`。
- 测试数据清理：已删除测试产生的 `counselor_profile_item` 19/20/21 与 `review_task` 49/50 及日志，`counselor.id=21` 仅保留 `SPECIALTY` id=15 APPROVED，bio 恢复为「专注倾听与陪伴，耐心接住每一份情绪」。
- 留档：`verify-output.txt`。

## 未验证 / 遗留
- 微信开发者工具 CLI 未登录，本轮仍未做模拟器/真机逐页截图走查；需猛爷在开发者工具重新编译验收。
- `counselor-homepage-preview` 的页面内数据绑定（评价/商品/相册/日程合并）与修改封面全链路（选图→上传→add→setCover）仅做静态审计与分接口实测，未在模拟器内实际操作。
- 专业信息 9 类经历条目仍使用通用 `counselor-profile-edit` 动态表单，未按各独立设计稿（教育经历、资质证书等）拆成单独页面。
- 个人主页的「咨询须知」「查看全部」、数据卡详情（个人受训/个人体验/服务时长）、`心理咨询消息/私聊-2`、来访主页「咨询/倾诉」分版、视频通话/查看日程/查看评价独立页仍复用现有页或页内 Tab 覆盖，未逐张单独建页。
- 分享弹层微信仅提示右上角转发，朋友圈/QQ/微博为复制文案，未接真实 SDK；评价头像用首字占位而非用户头像图片。
