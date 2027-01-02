---
project_id: zhishanxinli-v2
doc_id: TASK-M11-PDD-WALKTHROUGH
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 设计负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK060 任务卡：PDD 页面走查与状态补齐（逐页检查表 + 四端关键截图 + 七状态）
---

# 任务卡 M11-TK060 · PDD 页面走查与状态补齐

- 关联：任务登记册 TK-060（T-91-04）；PDD §5、§6.2、§9、§10；NFR-025 / TC-225；DCF-033；EVD-177；spec_version 1.1.0
- 事实源：PDD 页面编号与 6.2 通用状态（加载中 / 空数据 / 网络异常 / 无权限 / 提交中 / 成功 / 只读）

## 范围

- 新增公共验收页 `frontend/apps/base-web/src/views/zhishan/PddWalkthrough.vue` 与路由 `/zhishan-pdd-walkthrough`：四端（用户端 / 咨询师端 / 运营后台 / 小程序端）关键页面结构 + 每端 7 状态卡（loading / empty / error / forbidden / submitting / success / readonly）；响应式 390px 手机视口与 1440px 运营后台视口
- 新增 `frontend/scripts/zhishan-pdd-walkthrough.mjs`：四端各出一张截图（`01-pdd-user.png`、`02-pdd-counselor.png`、`03-pdd-admin.png`、`04-pdd-miniprogram.png`），断言四端已采集、end 参数生效、每端 7 状态齐全、后台无横向溢出、手机视口无横向溢出、无 page error，输出 `pdd-walkthrough-report.json`
- 新增 `docs/03-quality/PDD-WALKTHROUGH-001.md`：逐页检查表（用户端 PD-U-01~08、咨询师端 PD-C-01~09、运营后台 15 模块、小程序端 4 项安全检查）+ 七状态口径 + 验收边界说明（本仓库无原生 App 工程，截图为 Web 验收页对应端视口，不冒充原生真机）
- 验收：Playwright 走查 pass；四道文档门禁 rc=0；四端截图可追溯到 EVD-177

## 非目标

- 不新建 iOS/Android/HarmonyOS 原生工程；不伪造原生真机截图；不修改既有 `DesignPreview.vue` 四屏结构（保留原有）；不改冻结文档与 Token 源

## 交付物

`PddWalkthrough.vue`、路由、走查脚本、`PDD-WALKTHROUGH-001.md`、EVD-177、DCF-033。

## 验收命令

```bash
cd frontend && pnpm -F base-web dev --host 127.0.0.1 --port 5778
cd frontend && node scripts/zhishan-pdd-walkthrough.mjs
```

## 结果

- EVD-177：Playwright `result=pass`（fourEndsCaptured / endQueryHonored / sevenStatesRendered / adminFullWidth / mobileNoOverflow / noPageErrors 全部 true）；4 张截图与报告归档；lint 0 error/0 warning、typecheck rc=0
- TK-060 → 已完成；下一步 TK-061 图灵标准合规审计
