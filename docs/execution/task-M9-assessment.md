---
project_id: zhishanxinli-v2
doc_id: TASK-M9-ASSESSMENT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M9 任务卡：TK-039 在线测评（测评列表与详情 / 创建测评订单并支付 / 答题断点保存与恢复 / 提交生成报告）
---

# 任务卡 M9 · 在线测评（TK-039）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md`（M8 之后顺序：测评 → 内容 → 管理端 → E2E/合规）；API-001 API-ASSESS-01（测评列表与详情）、API-ASSESS-02（创建测评订单并支付）、API-ASSESS-03（提交答案生成报告）；TC-031/032/033；PRD 4.5；PDD 5.5（详情/答题进度 21/96/自动保存/恢复/结果总分+解读+建议+危机入口+免责声明）；BDD `F-ASM-01`；SDD §3.2 状态 PENDING_PAY/IN_PROGRESS/COMPLETED/CANCELED/REFUNDED；EVD-156；spec_version 1.1.0
- 依赖：EVD-145~156（S1/S2/S3/S4/M2/M3-IM/M4/M5/M6/M7/M8）
- 事实源：API-001 为唯一契约事实源（DCF-002）；API-ASSESS-01/02/03 为 index-only-draft，字段/断点保存/支付受理口径与 V11 列差异以 DCF-013 为准

## 范围

- **测评列表与详情（API-ASSESS-01；TC-031）**：`GET /api/v1/app/assessments`（登录可访问，未登录 403 `AUTH_FORBIDDEN`；`cursor=n:<offset>` 缺省 0、非法 400 `COMMON_PARAM_INVALID`「cursor 不合法」；PAGE_SIZE=20；仅 status=PUBLISHED，按 sort,id 排序；返回 items/total/pageSize/hasMore/nextCursor；项含 assessmentId/title/description/priceCent/questionCount/estimatedMinutes/status/disclaimer）；`GET /api/v1/app/assessments/{id}`（题目 seq/type/title/options[{key,label}] 不含 score；disclaimer 默认「本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助」；`myOrder` 当前用户最近 IN_PROGRESS/COMPLETED 订单含断点进度或报告；测评不存在 400「测评不存在」；下架且用户无已购/进行中订单 400「测评已下架」，已购仍可看）
- **创建测评订单并支付（API-ASSESS-02；TC-032）**：`POST /api/v1/app/assessment-orders`（body：`assessmentId`、`channel∈WECHAT/ALIPAY`）；参数非法 400；测评不存在/下架/无题 400；同用户同测评已有 IN_PROGRESS 订单复用返回 `reused=true`；否则本地直接受理支付落库：status=IN_PROGRESS、paid_at=now、amount_cent=测评价格、pay_channel=channel、order_no=`ASM`+yyyyMMdd+%06d id、payment_no=`ASMPAY`+yyyyMMdd+%06d id，返回 `reused=false`
- **答题断点与提交报告（API-ASSESS-03；TC-033）**：`POST /api/v1/app/assessment-orders/{id}/submit`；answers 支持 map<seq,optionKey> 或 list（含 seq/index/option/optionKey/answer/value 对象或按题目顺序选项数组）；未知题目/非法选项/空 answers 400；部分作答与既有断点合并落库（status IN_PROGRESS、progress=已答数、answers JSON、submitted_at 为空）返回 `progress{answeredCount,questionCount,currentQuestion,percent,answers}`（已答 n<总题数时 currentQuestion=n+1，如 20/96 → 21）；全部作答后按各题 option.score 求和生成报告（totalScore/maxScore/level/interpretation/suggestions/disclaimer/helpEntry{title,hotline「全国心理援助热线 12356」,emergency「紧急情况请拨打 120 / 110」}/generatedAt 等）并置 COMPLETED + submitted_at；result_template.levels 按 minScore/maxScore 匹配，无匹配按 maxScore 比例兜底（≤34% 状态平稳 / ≤67% 有一定压力 / 其余 压力偏高）；已完成订单再次 submit 幂等返回 `alreadyCompleted=true`；订单不存在 400「测评订单不存在」；非本人 403 `AUTH_FORBIDDEN`「无权操作该测评订单」；非 IN_PROGRESS/COMPLETED 409 `ORDER_STATE_CONFLICT`「当前测评订单状态不可提交」
- **V11 迁移**：`V11__zhishan_assessment.sql` 新建 `assessment_definition`（status PUBLISHED/DRAFT/OFFLINE、price_cent、question_count、estimated_minutes、disclaimer、result_template JSON、sort、created_at/updated_at；`idx_assessment_def_status_sort(status,sort,id)`）、`assessment_question`（assessment_id、seq、type SINGLE、title、options JSON、score_rule SUM、created_at；`uk_assessment_question_seq(assessment_id,seq)`）、`assessment_order`（order_no 唯一、order_id、user_id、assessment_id、status PENDING_PAY/IN_PROGRESS/COMPLETED/CANCELED/REFUNDED、answers JSON、report JSON、progress INT、amount_cent、pay_channel、payment_no 唯一、paid_at、submitted_at、created_at、updated_at；`idx_assessment_order_user_assessment(user_id,assessment_id,id)`、`idx_assessment_order_status(status)`）；预置 2 个演示测评（id=1「情绪状态快速自评」990 分、id=2「压力与睡眠自评」1990 分，各 3 题 A/B/C/D 0/1/2/3 分，3 档 result_template）
- **装配**：`ZhishanAssessmentConfiguration`（OnlineAssessmentService + AssessmentMapper + Clock）；`AssessmentController`（路径与 API-001 一致：`/assessments`、`/assessments/{id}`、`/assessment-orders`、`/assessment-orders/{id}/submit`）；`AssessmentDefinitionRow`/`AssessmentQuestionRow`/`AssessmentOrderRow`/`AssessmentMapper`
- **测试**：`com.ruoyi.zhishan.m9`：`M9Fakes`、`M9TestStack` + `OnlineAssessmentServiceTest`(6)、`AssessmentHttpControllersTest`(5) + `AssessmentPersistenceIT`(1，真实 MySQL/Redis/Flyway V1→V11/HTTP + 落库断言)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 纳入 M9 测试类与 AssessmentPersistenceIT；全量 78 类 478 tests

## 非目标

- 不接真实支付渠道回调/验签（本地直接受理支付，不调用微信/支付宝 SDK）
- 不新增断点保存独立 API op/路径（DCF-013：复用 `POST /assessment-orders/{id}/submit` 传部分答案保存断点，保持 127 ops / 120 api_ids 不变）
- 不做测评上下架/题库运营管理端 HTTP（预置 2 个测评由 V11 写入，运营端归 TK-045）
- 不做 PENDING_PAY/CANCELED/REFUNDED 完整外部支付状态机（保留状态枚举与校验，本地直接置 IN_PROGRESS；非 IN_PROGRESS/COMPLETED 返回 409）
- 不做定时任务调度接线（断点与提交均为请求内完成，无需扫描任务）
- 不新增错误码（沿用 30 码）；不改冻结文档（差异登记 DCF-013）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/resources/db/migration/V11__zhishan_assessment.sql` | V11 迁移（3 表 + 2 预置测评 + 6 题） |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/assessment/*.java`、`assessment/mapper/AssessmentMapper.java` | OnlineAssessmentService、AssessmentController、3 Row、ZhishanAssessmentConfiguration、AssessmentMapper |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/m9/*.java` | M9 测试栈 + 单测/HTTP/IT |
| `scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` | L3 与 CI 纳入 M9 测试类与 AssessmentPersistenceIT、V1→V11 |
| `docs/99-assets/evidence/EVD-156/`、`docs/execution/decisions.md` DCF-013 | 证据与差异口径 |

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AssessmentPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-156：全量 78 类 478 tests 0 failures；L3 Auth 1/1 + S3 2/2 + S4 2/2 + M2 2/2 + Im 2/2 + Serving 1/1 + Evaluation 1/1 + Listen 1/1 + Wallet 1/1 + Notify 1/1 + Assessment 1/1（11 个 IT 共 15 tests）；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-039 → 已完成
- M9（在线测评）收口；下一步内容（TK-040）→ 管理端（TK-041~050）→ E2E/合规（TK-051~061）