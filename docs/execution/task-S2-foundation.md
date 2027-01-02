---
project_id: zhishanxinli-v2
doc_id: TASK-S2-FOUNDATION
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 S2 地基任务卡：TK-003 枚举/状态机/金额时长、TK-004 时钟与调度、TK-005 三层验证，以及 API 38 行空白豁免与错误码注册表闭环
---

# 任务卡 S2 · 地基（TK-003 / TK-004 / TK-005 + API 空白与错误码映射）

- 关联：计划 `docs/execution/plan-next-phase-2026-12-27.md` §2 S2；TK-003、TK-004、TK-005；GAP-001-13 / GAP-001-24；EVD-146；spec_version 1.1.0
- 依赖：EVD-145（S1 持久化基线）

## 范围

- **TK-003**：`common/enums` 27 个 SDD §2 枚举；`common/statemachine`（`StateMachine`、`StateMachineRegistry` 11 台 / 65 条迁移、`StateMachineService` 幂等+乐观锁+CAS+日志、内存仓储与日志存储）；`common/money`（`MoneyCalc`、`DurationCalc`）
- **TK-004**：`common/time/MutableClock`；`common/schedule`（`DeterministicScheduler`、`ZhishanJobs` 8 个 SDD §7 任务、`SchedulerJob`、`KeyedLock`/`InMemoryKeyedLock`）
- **TK-005**：`scripts/verify-l1.sh`、`verify-l2.sh`、`verify-l3.sh`、`verify-all.sh`；`docs/03-quality/tools/check_api_contract.py`；CI `m0-smoke.yml` 增 `api-contract` job + 新增测试类
- **错误码与空白**：`common/error/ErrorCode`（30 个，HTTP 状态 + 默认提示，别名 `AUTH_RATE_LIMITED`）；`ApiException(ErrorCode...)`；`docs/03-quality/api-blank-waivers.json`（38 行）；`docs/03-quality/API-BLANK-CLOSURE-001.md`
- **测试**：新增 8 类 45 tests；全量 42 类 227 tests

## 非目标

- 不把既有业务切片（order/session/evaluation 等中文状态常量）改造成新状态机（放到 S3/S4 对应模块任务）
- 不把状态机仓储切到 MyBatis（接口已留好，`state_transition_log` 表在 V1 已建）
- 不引入 Quartz/ShedLock 运行时依赖（`DeterministicScheduler` 为确定性内核，上线调度器按同一 `SchedulerJob` 规格接入）
- 不修改冻结文档口径（API-001、SDD、ERROR-CODES-001、MATRIX 均未改；DECISIONS/缺口状态/任务登记按既有做法加注记）

## 交付物

| 路径 | 说明 |
| --- | --- |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/enums/*.java` | 27 个枚举 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/statemachine/*.java` | 状态机库 + 注册表 + 服务 + 内存仓储/日志 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/money/*.java` | 金额与时长工具 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/time/MutableClock.java`、`common/schedule/*.java` | 可注入时钟与调度 |
| `backend/ruoyi-admin/src/main/java/com/ruoyi/zhishan/common/error/ErrorCode.java`、`common/ApiException.java` | 错误码注册表与构造 |
| `backend/ruoyi-admin/src/test/java/com/ruoyi/zhishan/common/**` | 8 个新测试类（45 tests） |
| `scripts/verify-l1.sh` / `verify-l2.sh` / `verify-l3.sh` / `verify-all.sh`、`scripts/verify.sh` | 分层验证命令 |
| `docs/03-quality/tools/check_api_contract.py`、`docs/03-quality/api-blank-waivers.json`、`docs/03-quality/API-BLANK-CLOSURE-001.md` | 契约校验与豁免 |
| `.github/workflows/m0-smoke.yml` | `api-contract` job + 8 个测试类 |
| `docs/99-assets/evidence/EVD-146/` | 证据 |
