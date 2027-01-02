---
project_id: zhishanxinli-v2
doc_id: TASK-E2E-JOURNEY-20261231
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-31
changelog:
  - 1.1.0 | 2026-12-31 | 建立整体功能测试（用户视角）任务卡：EVD-187
---

# 任务卡 · 整体功能测试（用户视角，EVD-187）

- 日期：2026-12-31
- 触发：猛爷反馈“页面未按设计稿开发、功能规划未完全落实”，要求扮演用户做整体功能测试；重点验证管理后台、咨询师端与“倾听师入驻 → 用户购买时长/服务”的闭环。
- 范围：管理端回归、管理端新数据核对、倾听师入驻/审核/接单/会话/结束/评价链路（真实接口 + 小程序页面逻辑 mock wx 驱动）；不修改业务代码。

## 结果摘要

- 管理端基线 56 项 E2E 全部 PASS（pageErrors 0，unexpected API 0）。
- 用户端 + 后端主链路（下单→支付→派单→接单→聊天→结束→评价）跑通两单（990057、990058）。
- 不能闭环：咨询师端/倾听师端客户端 0 实现（93 张设计稿）；无倾听服务包管理 API/后台/前端；完成订单不结算（收入/钱包 0）；用户端缺“倾诉付款”“语音/视频通话”等设计页；详情页证书渲染 `[object Object]`；服务人次不更新；入驻基本资料不回写。
- 证据：`docs/99-assets/evidence/EVD-187/`（README、checks、journey JSON、admin-e2e.log、shots）。

## 验收命令

- `cd frontend && node scripts/zhishan-admin-e2e.mjs`（需本地 8080/5778 已启动）
- `python3 docs/verify_docs.py`
- `python3 docs/verify_selfdev.py`

## 遗留

- 修复 P0/P1 缺陷之后再按同一任务卡复测；需猛爷决定是否立即按报告顺序开工修复。