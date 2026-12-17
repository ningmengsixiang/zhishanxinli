---
project_id: zhishanxinli-v2
doc_id: ERROR-CODES-001
doc_type: ERROR-CODE-REGISTER
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构 / 测试
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 从 SDD §11 抽取 29 个错误码并补 SDD §5 引用但 §11 缺失的 2 个；同步 API-001 ErrorCode enum
---

# ERROR-CODES-001 错误码登记

来源：SDD §11 错误码与异常处理；SDD §5 的失败码引用。

- SDD §11 表：27 行，拆开合并写法得到 **29** 个错误码 token；已写入 API-001 `components.schemas.ErrorCode.enum`。
- SDD §5 另引用了 2 个 §11 未列的错误码：`AUTH_RATE_LIMITED`、`AUTH_ACCOUNT_CANCELED`；已补入 enum，记为待确认。
- 语义重叠：`AUTH_RATE_LIMITED` 与 `COMMON_RATE_LIMITED` 需由架构确认保留哪个（GAP-001-24）。
- 统一响应：`{ code, msg, data, traceId }`；错误时 code≠0。
- 每条错误响应至少带：错误码、用户可读文案、必要的 traceId；不暴露堆栈。

## 校验

- `verify_selfdev.py` 检查 API-001 的 ErrorCode enum 非空。
- 所有 operation 的 responses.default 引用 ErrorResponse；错误断言不属于本轮已执行测试（0 EVD）。

## 仍待补

- 将 app 错误的 HTTP status 映射到每个 operation（当前只统一 default 响应）。
- 待确认重复码合并；补 SDD §5 引用的每个操作失败码（现在只到 enum 级别）。
