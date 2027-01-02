---
project_id: zhishanxinli-v2
doc_id: TASK-S1-PERSISTENCE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 S1 持久化基线任务卡：Flyway 9 表 + MyBatis Store + Redis 令牌撤销 + 真实依赖验证
---

# 任务卡 S1 · 持久化基线（Flyway / MyBatis / Redis 令牌撤销）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md` S1；TK-001（本地依赖/环境变量）、TK-002（令牌撤销）、TK-006（登录注册落库）；EVD-144；spec_version 1.1.0
- 依赖：EVD-143（TK-002 第二批 + TK-006 第一批，内存实现）

## 范围

- Flyway 迁移 `V1__zhishan_m1_base.sql`：9 张 M1 首批表 + DCF-003 对齐列/唯一键/索引
- `spring.flyway` 配置（baseline-on-migrate、validate-on-migrate）；DB/Redis 配置环境变量覆盖
- MyBatis store 替换内存实现：`MybatisUserStore` / `MybatisLoginLogStore` / `MybatisConsentStore`
- 令牌撤销 Redis 化：`TokenRevocationStore` + `RedisTokenRevocationStore`（key `zhishan:token:revoked:<jti>`，TTL=剩余有效期）
- `TraceIdFilter` 注册到真实应用（修复 traceId 为空）
- `scripts/dev-deps.sh`（MySQL 3307 + Redis 6380 独立实例，不动本机 3306/6379）
- 测试：`TokenRevocationStoreTest`（3）、`AuthPersistenceIT`（1，需真实 MySQL/Redis）；CI 新增 `s1-persistence-it` job

## 非目标

- 不接真实短信/微信网关（仍 Mock 适配器）
- 不做 TK-003/004/005 通用地基（S2）、TK-007–010（S3）、TK-011–015（S4）
- 不修改冻结 MATRIX 行与冻结 DATA-001-ddl.sql（差异记录为 DCF-003，待用户追认）

## 验收命令

```bash
./scripts/dev-deps.sh start && ./scripts/dev-deps.sh init-db
cd backend && mvn -pl ruoyi-admin -am test
cd backend && ZHISHAN_S1_IT=true mvn -q -pl ruoyi-admin -am -Dtest=AuthPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 证据

- docs/99-assets/evidence/EVD-144/