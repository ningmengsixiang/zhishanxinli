---
project_id: zhishanxinli-v2
doc_id: STANDARDS-001
doc_type: STANDARDS
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 架构 / 测试
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 首次绑定适用规范，仅保留可给出官方出处的条目；内部规范单列
---

# STANDARDS-001 适用规范表

适用范围：智善心理在线 v2.0 的规格、开发、验证与提交。本表是项目自选基线，不声称是任何组织的强制流程。版本以官方页面为准（查于 2026-12-17）；有疑义的版本标记“待核实”。

| 规范名称 | 类型 | 版本 | 适用部分 | 官方出处 | 校验方式 |
| --- | --- | --- | --- | --- | --- |
| RFC 2119 / RFC 8174 | 规格用语 | RFC 2119 (1997) / RFC 8174 (2017) | 需求 / 场景 / 契约里的 MUST、SHOULD、MAY 语义 | https://www.rfc-editor.org/rfc/rfc2119 ; https://www.rfc-editor.org/rfc/rfc8174 | 人工评审（本轮未机器化） |
| Semantic Versioning | 版本 | 2.0.0 | spec_version 与变更分级 | https://semver.org/ | verify_selfdev.py 校验 x.y.z 形式；MAJOR/MINOR/PATCH 人工评审 |
| Conventional Commits | 提交 | 1.0.0 | 提交信息格式 | https://www.conventionalcommits.org/en/v1.0.0/ | commitlint（接 CI 后）；SUBMIT-001 §2 |
| Gherkin 参考 | 行为规格 | Cucumber 当前文档（以官网为准） | SC 的 Feature / Scenario / Given / When / Then 语法 | https://cucumber.io/docs/gherkin/reference/ | 当前：正则计数与标签检查；CI 后：Gherkin parser |
| OpenAPI Specification | 接口契约 | 3.1.0 | API-001 接口契约（路径、x-api-id、schema） | https://spec.openapis.org/oas/v3.1.0.html | 当前：JSON/YAML 解析 + 结构检查；CI 后：OpenAPI validator |
| JSON Schema | 数据 / 契约 schema | 2020-12（OAS 3.1 使用） | API 请求 / 响应 schema、契约数据校验 | https://json-schema.org/draft/2020-12 | JSON Schema validator（待接 CI） |
| RFC 9457 Problem Details | 错误响应（可选） | RFC 9457 (2023) | 统一错误响应的参考格式；本项目 SDD §11 仍以 Result + 附录 B 错误码为准 | https://www.rfc-editor.org/rfc/rfc9457 | 契约测试；本轮未实施 |
| WCAG | 无障碍 | 2.2（建议目标 AA，待确认 CLAR-032） | PDD §8、无障碍验收 | https://www.w3.org/TR/WCAG22/ | 人工检查单 + 可访问性扫描（待接 CI） |
| OWASP ASVS | 应用安全验证 | 以官网当前正式版为准（待核实具体版本） | 认证、授权、输入校验、敏感数据、日志 | https://owasp.org/www-project-application-security-verification-standard/ | 安全自检清单（AI 主文档 §8.3）；无高危漏洞 |
| OWASP Top 10 | 常见安全风险 | 以官网最新版为准 | 越权、注入、敏感信息泄露等 | https://owasp.org/www-project-top-ten/ | 安全自检 / 渗透测试（待实施） |
| 中华人民共和国个人信息保护法 | 法律 | 2021-11-01 施行 | 个人信息处理、隐私授权、留存、注销 | 全国人大网 npc.gov.cn 公布文本（2021-08-20 通过） | 法务确认；CLAR-REG 相关待确认项 |
| 中华人民共和国数据安全法 | 法律 | 2021-09-01 施行 | 数据分类分级、存储与留存 | 全国人大网 npc.gov.cn 公布文本 | 法务确认（未单独建模） |
| RFC 8446 TLS 1.3 | 传输安全参考 | RFC 8446 (2018) | 传输加密参考；实际部署最低版本待安全确认 | https://www.rfc-editor.org/rfc/rfc8446 | 部署配置核查（待实施） |
| 图灵单租户基线（内部） | 内部工程规范 | turing-single-admin 仓库当前版本 | 后端 @PreAuthorize/@Log/BaseEntity；前端 Vben + ui-kit；sql/base、sql/full | turing-base-admin-main-…/turing-single-admin/AGENTS.md 与 wiki/ | verify:turing（待实现）+ 代码评审 |
| design-tokens.json（内部） | 设计系统 | 当前设计系统目录版本 | 四端颜色 / 字号 / 圆角 Token 唯一源 | 智善心理在线_设计系统与UI_Kit规范/tokens_and_code/design-tokens.json | Token 一致性脚本（待实现）；PDD §10 走查 |
| full-chain-dev-docs（内部方法） | 文档治理方法 | skill 当前版 | 编号、追溯、矩阵、证据、门禁 | 本地 skill 目录（非外部标准） | verify_selfdev.py + SELFCHECK-001 |

## 未绑定 / 本轮不适用

- OAuth 2.0 / OIDC：本项目按 PRD 采用手机号验证码 + 微信登录 + 管理端账号密码，未纳入外部 OIDC；若接入再启。
- GraphQL / gRPC：未采用。
- ISO/IEC 27001：未声明组织认证，本轮不绑定。

## 校验方式现状

| 检查 | 当前可运行 | 说明 |
| --- | --- | --- |
| `python3 docs/verify_docs.py` | ✅ 153 项 PASS | 原有 6 份文档结构检查，不等于追溯校验 |
| `python3 docs/verify_selfdev.py` | ✅（本批新增） | YAML 头、REQ/SC/TC/US/NFR 引用、矩阵基本规则、计数 |
| `python3 docs/03-quality/tools/check_matrix.py … --stage frozen --version 1.0.0` | ✅ 通过（预演，不是冻结） | 官方矩阵校验器；当前所有行 result=未执行 |
| OpenAPI validator / Gherkin parser / commitlint / 覆盖率 / 安全扫描 | ❌ 未安装 / 未接 CI | 属实现阶段 M0 的必修项（见 GAP-001） |
