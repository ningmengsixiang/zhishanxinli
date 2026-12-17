---
project_id: zhishanxinli-v2
doc_id: API-001-REVIEW
doc_type: API-REVIEW
spec_version: 1.1.0
status: 草稿
owner: 架构 / 测试
updated_at: 2026-12-17
changelog:
  - 1.1.0 | 2026-12-17 | WP-1 自检：OpenAPI 3.1 validator pass；30 错误码枚举；deprecated 别名；4 api_id N/A 说明 |
---

# API-001 契约评审记录（WP-1 自检）

| 检查 | 结果 |
| --- | --- |
| OpenAPI 3.1 结构 | openapi-spec-validator：通过（2026-12-17） |
| operations / API ID / x-api-id | 127 / 120 / 120（全 operation 有 x-api-id） |
| 200 response schema 属性 | 56 ops 有属性；其余为 generic object（未定字段） |
| requestBody | 66 ops；127 ops 全部有 default ErrorResponse |
| ErrorCode enum | 30（SDD §11 的 29 − AUTH_RATE_LIMITED + §5 的 AUTH_ACCOUNT_CANCELED） |
| 错误码合并 | AUTH_RATE_LIMITED → deprecated 别名 → COMMON_RATE_LIMITED（x-error-code-aliases） |
| api_id 空白 | 4 行：REQ-001 的 SC-083/084/085 + REQ-033 的 SC-099；N/A（设计 / 反馈类无 API） |
| legacy TC | 57 条全部 superseded，见 LEGACY-TC-MAP-001 |

## 验证命令

```bash
PYTHONPATH=/tmp/zsx/pylib python3 docs/03-quality/tools/validate_openapi.py
python3 docs/verify_selfdev.py
```

## 仍待人工签署

- required 字段集合：目前只对部分 io 摘要推断了字段名，未列 required（未由业务确认）；不冒称完整。
- 逐接口错误码映射：全局枚举 / aliases 已定稿；operation 级别尚未绑定。
- 本评审是 AI 自检；G3 的正式通过需架构负责人确认。
