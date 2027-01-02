---
project_id: zhishanxinli-v2
doc_id: EVD-180
doc_type: EVIDENCE
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-29
---

# EVD-180 · 智善心理在线设计系统与多端原生 UI Kit v2.0

- 日期：2026-12-29
- 范围：品牌设计体系 v2.0 + 五端原生 Token/参考组件（iOS SwiftUI / Android Compose / HarmonyOS ArkUI / 微信小程序原生 / 运营管理端 Web）
- 触发：猛爷要求先完善品牌设计体系和相应 UI Kit，按各端原生语言 UI 基线补齐。
- 证据文件：
  - `checks.txt`：Token 一致性、设计系统完整性校验、Swift 类型检查、Web 类型检查、管理端登录页 HTTP 探活
  - `doc-baseline.txt`：文档族基线（verify_docs / verify_selfdev / MATRIX draft+frozen 1.1.0 / API 契约 / Token）
- 结果摘要：
  - `verify-tokens.py` → `TOKEN_CONSISTENCY_PASS: diff=0 platforms=SwiftUI,Android,HarmonyOS,MiniProgram,WebCSS`
  - `verify-design-system.py` → `DESIGN_SYSTEM_VERIFY_PASS: checks=255 docs=5 logos=3 icons=16 mini_components=6`
  - SwiftUI 参考库 `xcrun --sdk iphonesimulator swiftc -typecheck -target arm64-apple-ios17.0-simulator` → PASS
  - `pnpm --filter base-web typecheck` → rc=0；运营管理端 `/zhishan-admin/login` → HTTP 200
  - `verify-doc-baseline.sh` → `DOC_BASELINE_PASS`
- 未执行/边界：Android Compose、HarmonyOS ArkTS、微信小程序未做真实编译/真机运行（无对应工程/SDK），其代码为可直接拷入工程的 Token 与参考组件；原生客户端工程尚未创建。管理端全量 E2E 未重跑（本次仅 CSS token 化 + typecheck + 页面 200 探活，业务页未改动）。
