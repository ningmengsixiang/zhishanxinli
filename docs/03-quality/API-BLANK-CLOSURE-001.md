---
project_id: zhishanxinli-v2
doc_id: API-BLANK-CLOSURE-001
doc_type: CONTRACT-CLOSURE-REPORT
spec_version: 1.1.0
status: 草稿
owner: 架构 / 测试
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | S2 地基：MATRIX 38 行 api_id 空白全部定性并落机器可读豁免清单；错误码逐 operation 映射与代码注册表闭环（GAP-001-24 / GAP-001-13）
---

# API-BLANK-CLOSURE-001 · API 空白 38 行与错误码映射闭环

> 口径基线：`docs/02-design/API-001.openapi.yaml`（spec_version 1.1.0，127 operations / 120 x-api-id，冻结口径不改）与 `docs/03-quality/MATRIX.csv`（332 行）。冻结文档只加注记不改正文。

## 1. 结论

- **MATRIX 332 行 = 294 行有 api_id + 38 行显式豁免**；38 行全部是"无后端接口可映射"的类别，已写入机器可读清单 `docs/03-quality/api-blank-waivers.json`，并由 `docs/03-quality/tools/check_api_contract.py` 强制"空白行集合 == 豁免清单集合"——新增任何空白行会直接让 CI 失败。
- **错误码逐 operation 映射已闭合**：API-001 的 127/127 个 operation 都带非空 `x-error-codes`（每个 4–16 个，均值 9.9），所有引用都在 `info.x-error-codes`（30 个）内，且 30 个错误码全部至少被一个 operation 引用。
- **代码侧不再散落字符串**：新增 `ErrorCode` 枚举（30 个，与 `info.x-error-codes` 完全相等），每个错误码固化 `httpStatus` + `defaultMessage`（口径来自 SDD §11 与 §5.1）；`ApiException` 新增 `ApiException(ErrorCode)` / `ApiException(ErrorCode, String)` 构造；现有业务代码字面量全部已登记（8 个不同字面量，0 未登记）。
- 别名口径定案：`AUTH_RATE_LIMITED` → `COMMON_RATE_LIMITED`（`ErrorCode.resolve("AUTH_RATE_LIMITED")` 返回 `COMMON_RATE_LIMITED`），与 API-001 `x-error-code-aliases` 一致。
- 自动门禁：Java 侧 `ErrorCodeContractTest`（5 tests）+ Python 侧 `check_api_contract.py`（L2 契约层，`./scripts/verify-l2.sh` 与 CI `api-contract` job 调用）双向校验契约 ↔ 注册表 ↔ 代码 ↔ MATRIX/豁免。

## 2. 38 行空白分类

| 类别 | 行数 | 说明 |
| --- | --- | --- |
| `UI_DESIGN_SYSTEM` | 3 | TC-083/084/085（REQ-001 设计 token 一致 / 无规范外色值 / 小程序胶囊安全区）：前端 UI 验收，无后端接口 |
| `NO_API_IN_CONTRACT` | 1 | TC-099（REQ-033 意见反馈与关于我们）：PRD 有反馈入口诉求，但 API-001 未定义对应 operation；暂按无接口说明页/静态信息处理，若后续新增接口须回填 MATRIX 与豁免清单 |
| `NFR_NO_API` | 34 | TC-201..TC-234（NFR-001..NFR-034）：非功能验收，按性能/安全/可观测/静态扫描证据验收，无业务接口 |

### 2.1 逐行明细（与 `api-blank-waivers.json` 一致）

| TC | REQ | SC | 类别 | 理由 |
| --- | --- | --- | --- | --- |
| TC-083 | REQ-001 | SC-083 | UI_DESIGN_SYSTEM | REQ-001 设计 token / 规范外色值 / 小程序胶囊安全区，属前端 UI 验收，无后端接口 |
| TC-084 | REQ-001 | SC-084 | UI_DESIGN_SYSTEM | REQ-001 设计 token / 规范外色值 / 小程序胶囊安全区，属前端 UI 验收，无后端接口 |
| TC-085 | REQ-001 | SC-085 | UI_DESIGN_SYSTEM | REQ-001 设计 token / 规范外色值 / 小程序胶囊安全区，属前端 UI 验收，无后端接口 |
| TC-099 | REQ-033 | SC-099 | NO_API_IN_CONTRACT | REQ-033 意见反馈与关于我们：PRD 要求反馈入口，但 API-001 未定义对应 operation；按无接口说明页/静态信息处理，若后续新增接口再补映射（GAP-001-13 记录） |
| TC-201 | NFR-001 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-202 | NFR-002 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-203 | NFR-003 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-204 | NFR-004 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-205 | NFR-005 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-206 | NFR-006 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-207 | NFR-007 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-208 | NFR-008 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-209 | NFR-009 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-210 | NFR-010 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-211 | NFR-011 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-212 | NFR-012 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-213 | NFR-013 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-214 | NFR-014 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-215 | NFR-015 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-216 | NFR-016 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-217 | NFR-017 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-218 | NFR-018 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-219 | NFR-019 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-220 | NFR-020 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-221 | NFR-021 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-222 | NFR-022 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-223 | NFR-023 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-224 | NFR-024 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-225 | NFR-025 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-226 | NFR-026 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-227 | NFR-027 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-228 | NFR-028 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-229 | NFR-029 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-230 | NFR-030 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-231 | NFR-031 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-232 | NFR-032 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-233 | NFR-033 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |
| TC-234 | NFR-034 | — | NFR_NO_API | NFR 非功能验收项，无对应业务接口，按可观测/静态扫描/性能证据验收 |

## 3. 错误码逐 operation 映射（口径说明）

| 项目 | 值 | 校验方式 |
| --- | --- | --- |
| API-001 operation 数 | 127 | `check_api_contract.py` |
| 有 `x-error-codes` 的 operation | 127 / 127 | 同上 |
| 每 operation 错误码数 | 4–16（均值 9.9） | 同上 |
| `info.x-error-codes` | 30（无重复） | 同上 + `ErrorCodeContractTest` |
| 别名 | `AUTH_RATE_LIMITED → COMMON_RATE_LIMITED` | 同上 |
| `ErrorCode.java` | 30 条，HTTP 状态 + 默认提示齐全 | 同上 |
| 源码错误码字面量 | 8 个不同值，全部已登记 | 同上 |

- **逐 operation 的完整映射**以机器可读形式保存在 `API-001.openapi.yaml` 的 `paths.*.<method>.x-error-codes`，不在本文件重复维护一份 127 行副本（避免两处漂移）；本文件只声明规则与校验。
- **HTTP 状态映射**固化在 `ErrorCode` 枚举：400（参数/校验/金额不一致/余额不足）、401（回调验签失败）、403（无权限/冻结/注销/同人复核/调阅未批）、409（状态/时段/金额/幂等/只读/加时/配置冲突等）、410（支付超时/调阅过期）、429（限流）、202（配置待复核）、500（系统内部错误）。
- **新增错误码流程**：先在 API-001 `info.x-error-codes` 与相关 operation 的 `x-error-codes` 登记 → 再加 `ErrorCode` 枚举 → 跑 `./scripts/verify-l2.sh`；反向（代码先用未登记码）会被 `ErrorCodeContractTest` 与脚本拦截。
- **状态机冲突码映射**（S2 新增，SDD §4）：`CONSULT_ORDER / LISTENING_ORDER / ASSESSMENT_ORDER / APPOINTMENT / CONVERSATION / CALL_RECORD / DISPATCH_RECORD` → `ORDER_STATE_CONFLICT`；`EXTRA_TIME_REQUEST` → `EXTRA_TIME_STATE_CONFLICT`；`REFUND_ORDER / WITHDRAWAL` → `REFUND_STATE_CONFLICT`；`REVIEW_TASK` → `REVIEW_STATE_CONFLICT`；驳回类守卫缺原因 → `REVIEW_REASON_REQUIRED`。

## 4. 对应缺口关闭

| 缺口 | 原状态 | 本轮处理 | 新状态 |
| --- | --- | --- | --- |
| GAP-001-24（错误码 / 契约细节） | 部分 | 127 op 全部带 `x-error-codes`；30 码全注册且全被引用；别名定案；HTTP 状态与默认提示固化到 `ErrorCode`；代码字面量接入注册表；Java + Python 双向自动校验 | 已闭合（代码级 + 契约级，EVD-146） |
| GAP-001-13（api_id 回填 294/332） | 部分 | 余下 38 行全部定性并写入 `api-blank-waivers.json`，CI 强制空白行 == 豁免清单 | 已闭合（294 已映射 + 38 显式豁免，EVD-146） |

## 5. 验证记录（EVD-146）

```
$ ./scripts/verify-l2.sh
API_CONTRACT_CHECK scope=API-001+ErrorCode+MATRIX+waivers
api_operations=127 api_ids=120 error_codes=30 error_codes_used=30 code_literals=8
per_operation_error_codes min=4 max=16 avg=9.9
matrix_rows=332 api_rows_filled=294 api_rows_waived=38 waiver_categories={"NFR_NO_API": 34, "NO_API_IN_CONTRACT": 1, "UI_DESIGN_SYSTEM": 3}
API_CONTRACT_PASS
L2_CONTRACT_PASS
```

- `EnumDictionaryTest`（3）、`ErrorCodeContractTest`（5）均在 L1/L2 中通过；CI `m0-smoke.yml` 新增 `api-contract` job。
