---
project_id: zhishanxinli-v2
doc_id: TASK-M11-CONFIG
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK049 任务卡：系统配置分组、草稿/发布/双人复核/版本/回滚、优惠券占位（API-ADMIN-28~29）
---

# 任务卡 M11-TK049 · 系统配置（草稿 / 发布 / 双人复核 / 版本 / 回滚）

- 关联：任务登记册 TK-049（T-85-09）；API-ADMIN-28-GET/PUT、API-ADMIN-29（publish/rollback）；TC-ADMIN-10；PRD 6.9/6.11/6.12；SDD 3.2/5.5/6.4/9；BDD F-ADM-06；PDD 281；EVD-166；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/阈值口径以 DCF-023 为准

## 范围

- **迁移 V17** `V17__zhishan_admin_config.sql`：新增 `config_item`（config_key 唯一、config_group/config_name/value/default_value/value_type/need_review/scope/current_version/updated_by*/published_at/时间）与 `config_version`（UNIQUE(config_key,version_no)、status∈DRAFT/PUBLISHED/ROLLED_BACK、approval_status∈NONE/PENDING_REVIEW/APPROVED/REJECTED、submitted*/reviewed*/review_note/published*/change_reason/rollback_from_version）；种子 28 个配置项 9 分组（trade 交易 5、service 服务计时 5、message 消息 1、dispatch 派单 1、evaluation 评价 1、settlement 结算与提现 4、retention 留存与内容审核 7、promotion 营销占位 1、admin 管理后台 4），对应 SDD §9 默认值；每项生成 V1 PUBLISHED/APPROVED 初始版本（系统初始化）；`admin_role` RISK 幂等追加 `CONFIG_READ`、`CONFIG_REVIEW`（不授予 CONFIG_WRITE/CONFIG_PUBLISH）
- **API-ADMIN-28-GET** `GET /admin/configs`（CONFIG_READ）：已发布配置快照 `config`（JSON 字符串）、`versionDraft`（最新草稿版本 id，无则 ""）、`total`、`groups`（9 分组标签与项）、`items`（含版本历史 versions[]）、`couponPlaceholder`（enabled=false、status=PLACEHOLDER、note 与 8 个占位字段）；SUPER_ADMIN/OPERATOR/RISK 可读，CS/FINANCE 403
- **API-ADMIN-28-PUT** `PUT /admin/configs/{id}`（CONFIG_WRITE）：id 支持数字 configId 或 configKey；body {value,reason} 必填；INT/BOOL/JSON/STRING 校验；reason 必填≤500；行锁分配 version_no=max+1 新增 DRAFT/NONE 版本，不改线上值；草稿不写审计（原因落 change_reason）
- **API-ADMIN-29** `POST /admin/configs/{id}/publish`：SUBMIT 需 CONFIG_PUBLISH，APPROVE/REJECT 需 CONFIG_REVIEW；按 need_review=1 且 `admin.config.dual_review` 非 false 判定需复核：需复核时置 PENDING_REVIEW 并返回 HTTP 202 CONFIG_APPROVAL_REQUIRED（noRollbackFor 保留记录），无需复核直接 PUBLISHED；复核人≠提交人（同人 403 AUTH_FORBIDDEN）；REJECT 仅记录 review_note 不改线上值；发布写 CONFIG_PUBLISH 审计（targetType CONFIG）
- **API-ADMIN-29** `POST /admin/configs/{id}/rollback`（CONFIG_PUBLISH）：仅可回滚至历史 PUBLISHED 且非当前版本；当前版本置 ROLLED_BACK，以目标值生成 max+1 新版本 PUBLISHED 生效，历史永久保留；写 CONFIG_ROLLBACK 审计（targetType CONFIG）
- **装配**：`AdminConfigItemRow`、`AdminConfigVersionRow`、`AdminConfigMapper`、`AdminConfigService`、`AdminConfigController`；`ZhishanAdminConfiguration` 注册 `adminConfigService` Bean
- **测试**：`AdminConfigTest`（5，MockMvc + 内存 Mapper）+ `AdminPersistenceIT` 5b-9 真实 MySQL/HTTP 断言（含清理）；`m0-smoke.yml` 登记 `AdminConfigTest`、IT 描述改 Flyway V1→V17

## 非目标

- 不实现 TK-050（看板口径/受控导出增量）、TK-051~061；不新增 API op/错误码/审计枚举；冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）不改（差异 DCF-023）
- 优惠券/红包仅占位（`promotion.enabled=false`），不参与本期结算、不开放配置写入业务逻辑
- 不做配置发布后的订单快照追溯（按 PRD：发布后仅对新请求/新订单生效）
- 不做配置草稿的删除/合并（API-001 无对应 op，每次保存新增 DRAFT 版本）
- 不接入真实业务服务读取配置（本期交付管理端配置中心与版本治理；各业务模块按配置项消费留后续集成）

## 交付物

`admin/{AdminConfigItemRow,AdminConfigVersionRow,AdminConfigService,AdminConfigController}.java`、`admin/mapper/AdminConfigMapper.java`、`db/migration/V17__zhishan_admin_config.sql`、`ZhishanAdminConfiguration`、`m11/{AdminConfigTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-166/`、DCF-023。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-166：全量 89 类 530 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-049 → 已完成；下一步 TK-050 看板口径/受控导出 → E2E/合规 TK-051~061