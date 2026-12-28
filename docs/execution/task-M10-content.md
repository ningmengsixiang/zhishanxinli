---
project_id: zhishanxinli-v2
doc_id: TASK-M10-CONTENT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M10 任务卡：TK-040 心理百科与首页运营位（首页运营位 / 文章 / 视频 / 课程 / 冥想 / 首页配置）
---

# 任务卡 M10 · 心理百科与首页运营位（TK-040）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M9 之后顺序：内容 → 管理端 → E2E/合规）；API-001 API-CONTENT-01（`GET /meditations` 首页与心理百科内容）、API-ADMIN-13（首页运营位查询与更新）、API-ADMIN-14（心理百科内容列表与上下架/定时发布）；TC-086/087/089；BDD `F-CONTENT-01`（SC-089）；PRD 4.2 首页 / 4.6 心理百科；PDD 5.1 首页 PD-U-02；SDD §3.2 `content_item`/`home_slot`；EVD-157；spec_version 1.1.0
- 依赖：EVD-145~157（S1/S2/S3/S4/M2/M3-IM/M4/M5/M6/M7/M8/M9）
- 事实源：API-001 为唯一契约事实源（DCF-002）；API-CONTENT-01 / API-ADMIN-13/14 为 index-only-draft，字段/分页/筛选/时间口径与 V12 列差异以 DCF-014 为准

## 范围

- **API-CONTENT-01 用户端首页与心理百科内容（TC-086/TC-087/TC-089）**：`GET /api/v1/app/meditations`（登录可访问，未登录 403 `AUTH_FORBIDDEN`）；query：`type∈ARTICLE/VIDEO/COURSE/MEDITATION`（兼容 文章/视频/课程/冥想；非法 400 `COMMON_PARAM_INVALID`「type 不合法」）、`category` 精准筛选、`cursor=c:<offset>`（缺省 0、非法 400「cursor 不合法」）、PAGE_SIZE=10；返回：`home{banners,services,guides,recommendations}`（生效运营位：status=PUBLISHED 且 now∈[start_at,end_at]，start/end 为空表示不设限，按 sort,id）、`homeSlots`（全部生效运营位）、`questionCategories`（恋爱情感/婚姻家庭/情绪压力/人际关系/个人成长）、`tabs`（ALL+4 类型含已发布计数）、`categories`（已发布分类计数降序）、`items`（contentId/type/typeLabel/title/summary/coverUrl/bodyUrl/durationMin/category/status/sort/publishedAt，冥想 bodyUrl 为音频 URL）、`total/pageSize/hasMore/nextCursor`；仅 PUBLISHED 可见（DRAFT/OFFLINE 不可见）
- **V12 迁移与预置**：`V12__zhishan_content.sql` 新建 `content_item`（type VARCHAR16/title/summary/cover_url/body_url/duration_min/category/status DRAFT·PUBLISHED·OFFLINE/sort/published_at/created_at/updated_at；`idx_content_status_type_sort(status,type,sort,id)`、`idx_content_status_category_sort(status,category,sort,id)`）、`home_slot`（slot_code/title/image_url/link_type/link_value/start_at/end_at/status/sort/created_at/updated_at；`idx_home_slot_code_status(slot_code,status)`、`idx_home_slot_status_sort(status,sort,id)`）；预置 9 个运营位（BANNER×2、SERVICE_ENTRY×4 心理咨询/情绪自测/倾诉热线/心理百科、GUIDE×1「什么样的咨询师适合我？」、RECOMMEND×2）与 13 条内容（ARTICLE 4、VIDEO 2、COURSE 2、MEDITATION 3 = 11 条已发布；ARTICLE DRAFT 1 + MEDITATION OFFLINE 1 用于过滤验证）
- **API-ADMIN-13 首页运营位服务层**：`adminListHomeSlots(cursor=s:<offset>)` PAGE_SIZE=20 返回 items/total/pageSize/hasMore/nextCursor（含 startAt/endAt/status/sort）；`adminUpdateHomeSlot(id, body)`：运营位不存在 400「运营位不存在」；可按需更新 title（非空≤255）/imageUrl≤1024/linkType≤32/linkValue≤255/status∈DRAFT·PUBLISHED·OFFLINE（非法 400「status 不合法」）/sort 整数（非法 400「sort 不合法」）/startAt/endAt（ISO offset 或本地时间，非法 400「startAt 时间格式不合法」/「endAt 时间格式不合法」；同时存在须 endAt>startAt 否则 400「生效时间不合法」；空串清空）；更新后用户端运营位按生效时间/状态实时联动
- **API-ADMIN-14 心理百科内容服务层**：`adminListContents(type,status,cursor=c:<offset>)` PAGE_SIZE=20（type 同规则、status∈DRAFT·PUBLISHED·OFFLINE 非法 400「status 不合法」）；`adminUpdateContentStatus(id, body)`：action∈PUBLISH/OFFLINE（非法 400「action 不合法」）、reason 可选≤255（超长 400「reason 不能超过 255 字」）、内容不存在 400「内容不存在」；PUBLISH 置 PUBLISHED 且 published_at 为空时写 now（重复上架保留首发时间），OFFLINE 置 OFFLINE；上下架后用户端列表计数/可见性实时联动
- **装配**：`ZhishanContentConfiguration`（ContentService + ContentMapper + Clock）；`ContentController`（`/api/v1/app/meditations`）；`ContentItemRow`/`HomeSlotRow`/`ContentMapper`（`<script>` 动态筛选）
- **测试**：`com.ruoyi.zhishan.m10`：`M10Fakes`、`M10TestStack` + `ContentServiceTest`(4)、`ContentHttpControllersTest`(3) + `ContentPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V12/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M10 测试类与 ContentPersistenceIT；全量 80 类 485 tests

## 非目标

- 不新增 API op/路径（仅使用既有 API-CONTENT-01 `GET /meditations`；内容详情/我的课程等无独立 op，前端用列表项字段呈现；DCF-014）
- 不提供 API-ADMIN-13/14 的 admin HTTP 路径、RBAC 与操作审计（本切片落 `ContentService` 服务层；admin HTTP/鉴权/审计归 TK-041~045）
- 不做内容创建/编辑接口（API-001 无此 op；预置内容由 V12 写入，运营编辑随后续管理端能力）
- 不接真实 CDN/音频/视频播放器（预置图片/音频为占位 URL；TC-089 播放器暂停/继续由前端实现）
- 不做 TC-087 前端失败占位与重试页面（前端职责；后端错误响应已按统一格式）
- 不新增错误码（沿用 30 码）；不改冻结文档（差异登记 DCF-014）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V12__zhishan_content.sql` | V12 迁移（content_item / home_slot + 9 运营位 + 13 内容） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/content/*.java`、`content/mapper/ContentMapper.java` | ContentService、ContentController、ContentItemRow、HomeSlotRow、ZhishanContentConfiguration、ContentMapper |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m10/*.java` | M10 测试栈 + 单测/HTTP/IT |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M10 测试类与 ContentPersistenceIT、V1→V12 |
| `docs/99-assets/evidence/EVD-157/`、`docs/execution/decisions.md` DCF-014 | 证据与差异口径 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=ContentPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-157：全量 80 类 485 tests 0 failures；L3 Auth 1/1 + S3 2/2 + S4 2/2 + M2 2/2 + Im 2/2 + Serving 1/1 + Evaluation 1/1 + Listen 1/1 + Wallet 1/1 + Notify 1/1 + Assessment 1/1 + Content 1/1（12 个 IT 共 16 tests）；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-040 → 已完成
- M10（心理百科与首页运营位）收口；下一步管理端（TK-041~050）→ E2E/合规（TK-051~061）