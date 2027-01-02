---
project_id: zhishanxinli-v2
doc_id: TASK-COUNSELOR-Archive-Subpages
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2027-01-02
changelog:
  - 1.0.0 | 2027-01-02 | 建立咨询师端独立二级子页还原任务卡（EVD-192 / DCF-045）
---

# 任务卡 · 咨询师端独立二级子页还原（专业信息 6 维 / 执业档案 5 子页 / 相册交互）

- 日期：2027-01-02
- 触发：猛爷 EVD-191 后「继续」。
- 范围：按 `智善心理/咨询师端/` 拆分设计稿新建 6 个原生页面（`counselor-specialty-tags`、`counselor-archive-intro`、`counselor-archive-basic`、`counselor-archive-titles`、`counselor-archive-venue`、`counselor-homepage-preview`）；专业信息 6 行维度直达；执业档案 5 入口改跳独立页并修复头像更新覆盖 payload 的 bug；相册补上传/分享底部弹层与预览跳转；后端 `PRACTICE_INTRO` 支持清空个人介绍。
- 非目标：不将专业信息 9 类经历条目拆成独立页（继续沿用 `counselor-profile-edit` 动态表单）；不接真实社交 SDK 分享；不改冻结基线文档；不做三端原生工程。
- 验收命令：`python3 scripts/verify-tokens.py`、`python3 scripts/verify-design-system.py`、`python3 docs/verify_docs.py`、`python3 docs/verify_selfdev.py`、`python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0`、小程序静态审计与 JS `node --check`。
- 证据：`docs/99-assets/evidence/EVD-192/`；决策：DCF-045。
- 遗留：微信开发者工具逐页截图走查；`counselor-homepage-preview` 修改封面全链路模拟器实测；9 类经历独立表单页；个人主页咨询须知/数据卡详情等独立页。
