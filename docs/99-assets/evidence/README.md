# 证据目录 · docs/99-assets/evidence/

> 当前证据数：0。尚未执行任何测试，不能编造证据。

## 命名

- 每条证据文件命名：`EVD-xxx-<说明>.<ext>`，目录 `docs/99-assets/evidence/EVD-xxx/`（建议）。
- `evd_id` 在 MATRIX.csv 的 `evd_id` 列回填；一段 EVD 一条记录，可引用多个文件。

## EVD 最小字段

```yaml
evd_id: EVD-001
tc_id: TC-001
sc_id: SC-001
spec_version: 1.0.0
commit: <full commit sha>
environment: <device / browser / API base>
executed_at: <ISO 8601>
executor: <agent or human>
steps: <command or steps>
expected: <expected result>
actual: <actual result>
result: 通过 | 失败
artifacts: [docs/99-assets/evidence/EVD-001/...]
```

## 要求

- 可复现：从 commit + 环境 + 步骤可重跑；
- UI 证据含关键页面截图（含状态）；API 证据含请求 / 响应或测试报告；数据证据含校验查询与结果；
- 失败证据同样保留，不得伪造 / 补拍 / 篡改；
- EVD 与 MATRIX、TC 双向可查：tc_id 对应 TC，sc_id 对应 SC。
- 当前 0 EVD：所有矩阵行为 `未执行`，没有 `通过` / `失败`。
