---
project_id: zhishanxinli-v2
doc_id: TASK-COUNSELOR-End-Complete
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2027-01-02
changelog:
  - 1.1.0 | 2027-01-02 | 建立咨询师端功能补全任务卡（EVD-191 / DCF-044）
---

# 任务卡 · 咨询师端功能补全（第二批页面 + 真实后端接线）

- 日期：2027-01-02
- 触发：猛爷「将咨询师端功能打造完整」「咨询师端没有按照设计图来」
- 范围：`miniprogram/pages/counselor-*` 新增 19 页（时间设置/日程/评价/聊天设置/消息设置/特殊约定/约定编辑/消息/通知/订单列表/订单详情/咨询记录/来访管理/来访主页/专业信息/专业信息编辑/执业档案/我的相册/意见反馈）；工作台、我的、聊天页入口接线；后端聊天设置 8 字段、自动回复、订单详情 userProfile、日程预约提示、咨询商品 SORT。
- 非目标：不逐张新建设计稿中已由通用动态页覆盖的独立二级子页；不改冻结基线文档；不做三端原生工程。
- 验收命令：`python3 scripts/verify-tokens.py`、`python3 scripts/verify-design-system.py`、`python3 docs/verify_docs.py`、`python3 docs/verify_selfdev.py`、`python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0`、小程序静态审计与 JS `node --check`。
- 证据：`docs/99-assets/evidence/EVD-191/`；决策：DCF-044。
- 遗留：微信开发者工具逐页截图走查、CONSULT 订单真实闭环数据、拆分独立子页逐张还原。
