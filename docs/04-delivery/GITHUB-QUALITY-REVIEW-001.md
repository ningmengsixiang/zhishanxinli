---
project_id: zhishanxinli-v2
doc_id: GITHUB-QUALITY-REVIEW-001
doc_type: QUALITY-REVIEW
spec_version: 1.1.0
status: 已批准
owner: 技术负责人
updated_at: 2026-12-20
changelog:
  - 1.1.0 | 2026-12-20 | GitHub CodeQL、Dependabot、Actions PR 审查结论
---

# GITHUB-QUALITY-REVIEW-001 GitHub 代码质量审查与提交判断

- 仓库：https://github.com/ningmengsixiang/zhishanxinli
- 审查时间：2026-12-20；当前 main：`f76a1dc`
- 结论：**可提交（带有已记录的中等残留风险）；本轮提交已通过 GitHub checks 与 CodeQL。**

## 启用的 GitHub 能力

- CodeQL default setup：configured；java-kotlin + javascript-typescript
- Dependabot alerts：enabled；Dependabot security updates：enabled
- `.github/dependabot.yml`：github-actions / npm / maven 周更

## PR 与检查结果

| PR | 内容 | 检查 | 结果 |
|---|---|---|---|
| #1 | 移除冗余模板快照（消除重复 Dependabot 告警）+ dependabot.yml | docs / backend / frontend | all success，squash merged |
| #2 | ws/postcss/happy-dom override，清除剩余 dev high | docs / backend / frontend | all success，squash merged |
| #17 | 修复 CodeQL：路径规范校验、移除 trust-all SSL、hostname verifier | docs / backend / frontend / CodeQL(java,js) | all success，squash merged |

最终 main `f76a1dc`：GitHub Actions `docs-check` success、`m0-smoke` success、`Push on main` CodeQL success。

## Code scanning（CodeQL）

- 最终：12 fixed、1 dismissed、**0 open**。
- 已修复：FileUtils/FileUploadUtils path-injection（根目录 normalized 校验）；HttpUtils insecure TrustManager 与 hostname verification。
- 已评审并 dismiss：`java/spring-disabled-csrf-protection`（SecurityConfig 为 SessionCreationPolicy.STATELESS + Authorization bearer JWT，无 cookie/session，不适用 CSRF）；告警 #13，理由 won't fix。

## Dependabot / 依赖审计

- 443 alerts 已 refresh：432 fixed（213 high + 12 critical + 165 medium + 42 low）。
- 仍 open：10 medium + 1 low；**0 high / 0 critical**。
- 当前 `pnpm audit --audit-level high`：退出 0，0 high / 0 critical（1 low + 9 moderate）。
- 仍有 15 个 Dependabot 常规升级 PR 待维护者逐个人工评估，不阻塞本轮提交。

## 提交判断

**可以提交**：GitHub Actions、CodeQL、Dependabot 高危/严重告警均通过/清零；本地 `verify.sh` 与 332/332 矩阵保持通过。  
保留风险：10 条 medium + 1 条 low Dependabot 告警与常规依赖升级 PR；非外部独立安全审计。
