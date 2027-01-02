---
project_id: zhishanxinli-v2
doc_id: TASK-COUNSELOR-CERT-ONBOARDING-UI
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2027-01-02
changelog:
  - 1.1.0 | 2027-01-02 | 建立咨询师/倾听师小程序入驻与原生页面设计还原任务卡（EVD-189 / DCF-042）
---

# 任务卡 · 咨询师/倾听师小程序入驻 + 原生页面设计还原（EVD-189）

- 日期：2027-01-02
- 分支：`feat/S1-persistence`
- 依据：猛爷指令「咨询师和倾听师可以在小程序里入驻；按现有设计规范、品牌设计系统和咨询师端设计稿优化小程序原生页面」。
- 范围：小程序六类认证（我的认证 + 认证表单 + 真实图片上传）、咨询师工作台/派单记录/咨询商品按设计稿还原、倾听师付款/通话页 token 化、后端图片上传接口、设计系统副本同步。
- 非目标：全站老页面逐页重做、钱包/时间设置/评价/聊天设置/消息设置/特殊约定独立页、iOS/Android/HarmonyOS 原生工程。
- 验收命令：`node --check` 改动 JS；WXSS 裸 hex=0；`python3 scripts/verify-tokens.py`；`python3 scripts/verify-design-system.py`；`mvn -q -pl ruoyi-admin -am -DskipTests package`；`python3 docs/verify_docs.py`；`python3 docs/verify_selfdev.py`；`python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0`。
- 结果：全部 PASS（见 EVD-189）；微信开发者工具模拟器/真机截图待猛爷走查。

## 追加 · 咨询师端按设计稿还原（EVD-190 / DCF-043，2027-01-02 晚）

- 触发：猛爷指出「咨询师端没有按照设计图来」。
- 已完成：工作台/咨询商品重写；新增 counselor-mine、counselor-wallet、counselor-withdraw、counselor-withdrawals、counselor-wallet-txns；认证/派单页色彩与状态页对齐设计稿；zs-data-card 与设计系统副本同步；35 个咨询师端设计稿图标 + 默认头像裁切落盘；app.json 31 页。
- 验收命令：全部执行 PASS（node --check、verify-tokens diff=0、verify-design-system 517、verify_docs、verify_selfdev、check_matrix 332 行 0 警告、静态审计 31 页 0 缺失、钱包 GET 实测）。
- 证据：`docs/99-assets/evidence/EVD-190/verify-output.txt`。
- 遗留：未做微信开发者工具模拟器截图（CLI 端口关闭）；工具区二级页（时间设置/服务评价/聊天设置/消息设置/特殊约定）与我的二级页仍待补。
