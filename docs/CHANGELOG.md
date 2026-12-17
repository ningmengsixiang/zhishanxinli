# CHANGELOG · 自开发文档体系

## 1.1.0 — 2026-12-17 — CR-001（MINOR）

- WP-1：API ErrorCode 31→30；AUTH_RATE_LIMITED→deprecated alias COMMON_RATE_LIMITED；新增 API-001-review；LEGACY-TC-MAP-001（57 条 superseded）。
- OpenAPI 3.1 validator 通过（127 ops / 120 API ID / 30 error codes）。
- CR-001 记录，spec_version 1.0.0→1.1.0；无验收语义变更。

## 1.0.0 — 2026-12-17 — 已冻结

- 用户 2026-12-17 对 CLOSURE-PLAN-001 §1 回复「全部按建议」：0.2.0 → 1.0.0 冻结，frozen_at 2026-12-17。
- CLAR-001–035 全部已确认 / 已写回；CLAR-029 追认 T-91 改号；CLAR-031 采用 TDD §8 阈值；CLAR-032 采用 WCAG 2.2 AA。
- 全量 md / .feature / MATRIX.csv / API-001 的 spec_version 统一为 1.0.0；status=已冻结；冻结后修改走 CR。
- 校验：verify_docs 153 PASS；verify_selfdev PASS；check_matrix frozen 332 行 0 警告。
- 仍未通过：G3（WP-1/WP-2）、G6（0 EVD）、G5/G7。

## 0.2.0 — 2026-12-17 — 草稿（未冻结）

第二轮：接入 GitHub 仓库、补齐缺口、关闭可闭合项。
- 版本：全量文档 / 矩阵 / feature 头从 0.1.0 升为 0.2.0；changelog 写入。
- WBS 闭合：新增 T-30-07（来访管理）、T-40-05（内容安全与消息留存）、T-80-06（意见反馈与关于我们）；T-30-04 增 5.4.1/5.4.2、T-60-04 增 5.13、T-10-04 增 5.11；新增 T-91-01–05 文档专项。61/61 REQ 有任务；TK-001–061。
- 冲突：DCF-001 按建议解决——§13.7 文档专项 T-90-01–05 → T-91-01–05；§5.2 T-90-01–03 保留 E2E。待用户追认。
- API：API-001 升为字段级草稿（127 operations / 120 API ID / 120 x-api-id / 31 错误码 enum / 127 default ErrorResponse / 66 requestBody / 56 200-schema 属性）；新增 API-001-ids.md、ERROR-CODES-001.md。
- 数据：新增 DATA-001-schema.json（48 实体 / 490 字段）、PII 候选 39、DATA-001-migration.md；schema_version=schema-0.2.0-draft。
- MATRIX：api_id 回填 294/332；仍 332 未执行、0 EVD。
- 仓库：.github/workflows/docs-check.yml、.github/pull_request_template.md、.github/CODEOWNERS、scripts/verify.sh。
- 自检：verify_docs 153 PASS；verify_selfdev PASS；check_matrix draft/frozen 预演 PASS。
- 未闭合：CLAR-030 冻结；G3 schema 评审 / 类型化 DDL；0 条执行 / 0 EVD；无应用代码；已通过 SSH 推送 GitHub main（4a2be5c）。

## 0.1.0 — 2026-12-17 — 草稿（未冻结）

首版：
- 治理 13 份：PROFILE、PACKAGE、STANDARDS、INV、GAP、MIG、IDREG、CLAR-REG、CONST、READINESS、ROADMAP、RISK、SELFCHECK。
- 需求：REQ-001–061、NFR-001–034、US-001–019、TK-001–050。
- 质量：100 SC / 39 .feature（85 原 + 15 补）、134 TC、MATRIX 332 行、TEST-001、VERIFY-001、DIFF-001。
- 设计：UI-001、DATA-001；API-001（索引级 127 operations、120 API ID）。
- 交付：SUBMIT-001、ACCEPT-001 模板、REL-001、OPS-001 模板。
- 校验：docs/verify_selfdev.py；docs/03-quality/tools/check_matrix.py。
- 6 份旧文档补 YAML 头、统一 spec_version；正文结论未改。

修正：原 BDD @PRD-4.9 无效引用在新 .feature 中改为 @req 映射；旧源稿保留。SDD 核心表数由误记 36 订正为 48。

未变更：PRD V2.0 与 AI 主文档 V3.0 XML 原文未改（仍为源状态）。
