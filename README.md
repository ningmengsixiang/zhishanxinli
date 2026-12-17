# 智善心理在线 v2.0 · AI 自开发文档体系

> 当前状态：`spec_version 1.0.0`（**已冻结**）｜2026-12-17
> **先读：[docs/README.md](docs/README.md) 与 [docs/00-governance/READINESS-001.md](docs/00-governance/READINESS-001.md)。**

## 这是什么

本项目把已有 6 份设计/需求文档（PRD V2.0、PDD / BDD / TDD / SDD V1.0、AI 手册 V3.0）升级为可执行、可追溯、可验收的自开发文档体系：统一 ID、61 条 REQ、34 条 NFR、100 个 SC、134 条 TC、332 行验收矩阵、39 个 Gherkin feature、API 字段级草稿契约（127 ops / 120 API ID / 31 错误码）、DATA schema 机读清单（48 表 / 490 字段）与迁移设计。

## 现在能做什么（直接回答）

- **可以**：按已冻结 1.0.0 基线做 M0 工程基线（工程骨架 / CI / 测试骨架）、L0 自检。
- **还不能**：G3 未通过前放行业务实现，或宣称“已具备 AI 自主验收通过的能力”。
- 仍缺：G3 schema 评审及类型化 DDL；真实代码与 EVD（0）。CLAR-001–035 已全部确认。详见 READINESS-001。

## 一键自检

```bash
python3 docs/verify_docs.py
python3 docs/verify_selfdev.py
python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version 1.0.0
./scripts/verify.sh
```

## 关键入口

- [docs/README.md](docs/README.md) — 全量文档索引
- [AGENTS.md](AGENTS.md) — 仓库级 AI 执行约定（先读）
- [docs/00-governance/READINESS-001.md](docs/00-governance/READINESS-001.md) — 就绪评估结论
- [docs/03-quality/VERIFY-001-verification-goals.md](docs/03-quality/VERIFY-001-verification-goals.md) — 验证目标与齐全性
- [docs/03-quality/MATRIX-001.md](docs/03-quality/MATRIX-001.md) — 验收矩阵（MATRIX.csv）
- [docs/00-governance/GAP-001.md](docs/00-governance/GAP-001.md) — 缺口清单与门禁 before/after

## 目录

- `docs/00-governance/` 治理与工作产物
- `docs/01-requirements/` REQ / NFR / US / TK 登记
- `docs/02-design/` UI-001、API-001、DATA-001、ERROR-CODES-001 与 PDD/TDD/SDD 原稿
- `docs/03-quality/` VERIFY-001、TC-001、MATRIX、TEST-001、BDD feature
- `docs/04-delivery/` SUBMIT-001、ACCEPT-001、REL-001、OPS-001
- `.github/` CI docs-check + PR 模板；`scripts/verify.sh`
- `PRD/` 原 PRD 与 AI 自验证自开发主文档 XML（源）
- `turing-base-admin-…/` 图灵基线源码快照（非智善业务实现）

## 主版本记录

- 1.0.0 | 2026-12-17 | WBS 61/61、DCF-001 改号 T-91、API 字段级草稿、DATA schema/PII/迁移、api_id 回填 294/332、CI / PR 模板
- 0.1.0 | 2026-12-17 | 首次建立完整自开发文档体系（草稿，待确认）
