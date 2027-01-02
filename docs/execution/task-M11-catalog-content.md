---
project_id: zhishanxinli-v2
doc_id: TASK-M11-CATALOG-CONTENT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK045 任务卡：商品内容测评管理（API-ADMIN-12~15）
---

# 任务卡 M11-TK045 · 商品内容测评管理（API-ADMIN-12~15）

- 关联：任务登记册 TK-045；API-ADMIN-12/13/14/15；TC-053/054/058/063/TC-ADMIN-01；PRD 6.4–6.8；EVD-162；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/状态口径以 DCF-019 为准

## 范围

- **API-ADMIN-12** `POST /admin/products/{id}/force-off-shelf`（CONTENT_WRITE）：reasonCode/note 校验；商品不存在 400；复用 `CounselorProductService.forceOffShelf`；写审计 PRODUCT_FORCE_OFF；返回 productId/status=OFF_SHELF
- **API-ADMIN-13** `GET /admin/home-slots`、`PUT /admin/home-slots/{id}`（CONTENT_READ/CONTENT_WRITE）：复用 `ContentService` 运营位校验；更新写审计 CONTENT_STATUS（HOME_SLOT，subAction HOME_SLOT_UPDATE）
- **API-ADMIN-14** `GET /admin/contents`、`POST /admin/contents/{id}/status`（CONTENT_READ/CONTENT_WRITE）：PUBLISH/OFFLINE 状态机 + 409 冲突；写审计 CONTENT_STATUS（CONTENT，subAction CONTENT_PUBLISH/CONTENT_OFFLINE）
- **API-ADMIN-15** `GET /admin/assessments`、`POST /admin/assessments/{id}/status`（ASSESSMENT_READ/ASSESSMENT_WRITE）：状态过滤、cursor `a:{offset}`、免责声明标识；PUBLISH/下架需原因、乐观锁冲突；写审计 CONTENT_STATUS（ASSESSMENT，subAction ASSESSMENT_PUBLISH/ASSESSMENT_OFFLINE）
- **装配**：`AdminCatalogService`、`AdminCatalogController`、`AdminCatalogMapper`；`ZhishanAdminConfiguration` 注册 Bean
- **测试**：`AdminCatalogTest`（5，Mockito 隔离业务服务 + 假 Mapper）+ `AdminPersistenceIT` 扩展真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 单测列表登记 `AdminCatalogTest`

## 非目标

- 不实现 TK-046~050；不新增表/迁移/op/错误码；不改冻结契约（差异 DCF-019）
- 不修改既有 `ContentService`/`CounselorProductService` 业务实现

## 交付物

`admin/{AdminCatalogService,AdminCatalogController}.java`、`admin/mapper/AdminCatalogMapper.java`、`ZhishanAdminConfiguration`、`m11/{M11Fakes,AdminCatalogTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-162/`、DCF-019。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-162：全量 85 类 510 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-045 → 已完成；下一步 TK-046 订单退款派单 → TK-047~050 → E2E/合规 TK-051~061
