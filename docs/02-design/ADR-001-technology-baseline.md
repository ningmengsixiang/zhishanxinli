---
project_id: zhishanxinli-v2
doc_id: ADR-001
doc_type: ADR
spec_version: 1.1.0
status: 已批准
owner: 架构负责人
updated_at: 2026-12-17
changelog:
  - 1.1.0 | 2026-12-17 | 固化 TDD 已有技术基线选择为 ADR-001（无新决策）
---

# ADR-001 技术基线确认

| 字段 | 内容 |
| --- | --- |
| 状态 | 已批准（turing / TDD V1 已定） |
| 日期 | 2026-12-17 |
| 上下文 | M0 / G0 要求 ADR-001 确认；TDD §1–3 已有技术选型。 |
| 决定 | 后端与运营端：由 turing-single-admin 派生（Spring Boot 4.x / Java 17 / MySQL 8 / Redis / Quartz / Vben Admin 5.7 / antd / vxe-table / @base/ui-kit）。移动端：iOS SwiftUI、Android Jetpack Compose、HarmonyOS ArkUI、微信小程序原生。第三方支付/RTC/推送/存储/内容安全用适配器隔离，默认 Mock。 |
| 理由 | TDD §1、§2、§3 与图灵标准基线；沿用图灵单租户以减少自研成本；不在此轮改技术栈。 |
| 后果 | 业务实现不得绕开模块与适配器；新增依赖须按 Boot 4 世代选型；偏离图灵 UI 标准需 ADR。 |
| 关联 | TDD-001 §1–3、§12；RUNBOOK-001 §2；TK-001 T-00-01。 |
