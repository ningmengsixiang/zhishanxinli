---
project_id: zhishanxinli-v2
doc_id: PACKAGE-001
doc_type: PACKAGE
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 按 full-chain-dev-docs 23 类目录判定文档包：必出 9 类、画像触发 6 类、建议项；沿用既有文档并给出映射
---

# PACKAGE-001 文档包对照清单

判定口径：`full-chain-dev-docs` references/doc-catalog.md。级别是项目判断，不是组织强制。现状列：`已有源稿`、`本批新建`、`模板`、`本轮可缓`。

## 1. 基础必出 9 类

| 文档 | 级别 | 为什么出 | 本轮落点 | 现状 | 负责人 / 阶段 |
| --- | --- | --- | --- | --- | --- |
| 产品约束 CONST-001 | 必出 | 红线与非目标必须可判定 | docs/00-governance/CONST-001.md | 本批新建（草稿） | 产品 / P0 |
| 澄清记录 CLAR-REG-001 | 必出 | 28 项待确认 + 新缺口不能口头结论 | docs/00-governance/CLAR-REG-001.md | 本批新建（草稿） | 产品 / P0 |
| PRD PRD-001 | 必出 | 需求权威原文 | PRD/智善心理在线v2.0_PRD.xml（V2.0）；REQ 登记册与 NFR 登记册为索引层 | 已有源稿（无 YAML 头，以 REQREG 索引） | 产品 |
| 用户故事与任务 US/TK | 必出 | 交付叙事与可委派任务 | docs/01-requirements/US-001-stories.md；TK-001-task-register.md | 本批新建（US 19 条、TK 61 条） | 产品 / 技术管理 |
| BDD 行为规格 BDD-001 | 必出 | 验收真源 | docs/03-quality/bdd/BDD-001-*.feature（39 个文件、100 个 SC）；原 03_BDD 为源稿 | 本批重排为可执行标签 | 测试 / 产品 |
| 验收矩阵 MATRIX-001 | 必出 | 追溯中枢 | docs/03-quality/MATRIX-001.md + MATRIX.csv（332 行） | 本批新建（草稿） | 测试 |
| 验收用例 TC-001 | 必出 | 编码前必须存在的可执行用例 | docs/03-quality/TC-001-acceptance-cases.md（134 条） | 本批新建（草稿） | 测试 |
| 验收结论 ACCEPT-001 | 必出 | 每轮验收的结论与签署 | docs/04-delivery/ACCEPT-001.md | 本批新建模板（未执行） | 测试 / 用户 |
| 提交规范 SUBMIT-001 | 必出 | 进入实现前备好提交与门禁规则 | docs/04-delivery/SUBMIT-001.md | 本批新建（草稿） | 技术管理 |

## 2. 画像触发（必出）

| 文档 | 触发信号 | 本轮落点 | 现状 | 备注 |
| --- | --- | --- | --- | --- |
| PDD-001 产品设计规格 | 有界面 | docs/02_PDD_产品详细设计文档_V1.0.md | 已有源稿（V1.0） | 页面编号 PD-U/C/A-*，与 UII 规范映射 |
| UI-001 UX/UI 设计规范 | 有界面 | docs/02-design/UI-001-design-system.md；设计系统 3 份 md + tokens_and_code/ | 本批新建索引 + 已有规范 | token 唯一源 design-tokens.json |
| SDD-001 系统设计 | 多模块 + 安全/非功能 | docs/05_SDD_系统详细设计文档_V1.0.md | 已有源稿（V1.0） | 表/枚举/状态机/DDL/时序/错误码 |
| API-001 接口契约 | 有 API / 前后端边界 | docs/02-design/API-001.openapi.yaml | 本批新建：索引级（100 旧接口 → 127 operations，120 个 API ID；schema 待冻结） | G3 未通过，见 READY-G3 |
| DATA-001 数据模型与迁移 | 有持久化数据 | docs/02-design/DATA-001-data-model.md → SDD §3 | 本批新建索引；schema/迁移未冻结 | 需补级联、PII、保留与回滚 |
| TEST-001 测试设计 | 要自主验收 / 正式工程 | docs/03-quality/TEST-001-test-design.md | 本批新建（草稿） | L0–L5，阈值，环境，数据 |

## 3. 建议 / 本轮可缓

| 文档 | 级别 | 本轮状态 | 说明 |
| --- | --- | --- | --- |
| REL-001 发布规格 | 建议 | 模板 docs/04-delivery/REL-001-release-spec.md | 上线前填；本轮不发布 |
| OPS-001 运营规格 | 建议 | 模板 docs/04-delivery/OPS-001-operations.md | 上线后按此监控 |
| ROADMAP-001 路线图 | 建议 | docs/00-governance/ROADMAP-001.md | 8 个里程碑，与 AI 主文档 Gate 对齐 |
| RISK-001 风险登记册 | 建议 | docs/00-governance/RISK-001.md | 合规 / 第三方 / 环境风险 |
| ASSETS-001 资产清单 | 本轮可缓 | 未建 | 后续把 tokens、设计资产、模板登记 |
| CHARTER-001 / MRD-001 / BRD-001 | 本轮可缓 | 未建 | 已有 PRD，无商业立项需要 |

## 4. 工作产物（非基线，必须落盘）

| 产物 | 落点 | 状态 | 用途 |
| --- | --- | --- | --- |
| PROFILE-001 | docs/00-governance/PROFILE-001.md | ✅ | 项目画像 |
| PACKAGE-001 | docs/00-governance/PACKAGE-001.md | ✅ | 本表 |
| STANDARDS-001 | docs/00-governance/STANDARDS-001.md | ✅ | 规范表 |
| INV-001 | docs/00-governance/INV-001.md | ✅ | 存量盘点 |
| GAP-001 | docs/00-governance/GAP-001.md | ✅ | 差距清单 |
| MIG-001 | docs/00-governance/MIG-001.md | ✅ | 迁移计划 |
| IDREG-001 | docs/00-governance/IDREG-001.md | ✅ | 编号登记 |
| SELFCHECK-001 | docs/00-governance/SELFCHECK-001.md | ✅ | 自检报告 |
| DIFF-001 | docs/03-quality/DIFF-001.md | ✅ 模板（未执行，无代码可对照） | 对照缺口清单 |
| READINESS-001 | docs/00-governance/READINESS-001.md | ✅ | 就绪评估（用户问题 1 的直接回答） |
| VERIFY-001 | docs/03-quality/VERIFY-001-verification-goals.md | ✅ | 验证目标与齐全性（用户问题 2 的直接回答） |

## 5. 合并与裁剪说明

- 小型项目允许合并文件；本项目为重型三端 + 后台 + 合规，不合并 BDD/TC/MATRIX 形态。
- 用户已有结构 `docs/00_…`–`06_…` 保留；新体系在子目录落盘；旧文档的 doc_id 映射在 README / IDREG 中声明。
- 旧文档已经具备的内容（PDD/SDD/TDD/BDD 正文）不重写；本批做的是统一编号、追溯、用例与治理补齐。
