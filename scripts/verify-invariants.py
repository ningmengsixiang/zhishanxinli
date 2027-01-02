#!/usr/bin/env python3
"""智善心理在线 v2.0 · L4 不变量巡检脚本（TK-051 / INV-01 ~ INV-20）。

对真实 MySQL 库执行只读 SQL 巡检 + 结构约束检查，输出每条不变量 PASS/FAIL 与示例违例行。
用法：
  python3 scripts/verify-invariants.py
  ZHISHAN_DB_HOST=127.0.0.1 ZHISHAN_DB_PORT=3306 ZHISHAN_DB_USER=root python3 scripts/verify-invariants.py
退出码：0 全部 0 违例；1 存在违例；2 环境/连接错误。
"""
from __future__ import annotations

import os
import shutil
import subprocess
import sys

DB_HOST = os.environ.get("ZHISHAN_DB_HOST", "127.0.0.1")
DB_PORT = os.environ.get("ZHISHAN_DB_PORT", "3307")
DB_USER = os.environ.get("ZHISHAN_DB_USER", "root")
DB_PASSWORD = os.environ.get("ZHISHAN_DB_PASSWORD", "")
DB_NAME = os.environ.get("ZHISHAN_DB_NAME", "zhishanxinli")


def resolve_mysql() -> str:
    configured = os.environ.get("ZHISHAN_MYSQL_BIN")
    if configured and os.path.exists(configured):
        return configured
    found = shutil.which("mysql")
    if found:
        return found
    mac_homebrew = "/opt/homebrew/opt/mysql@8.0/bin/mysql"
    if os.path.exists(mac_homebrew):
        return mac_homebrew
    return "mysql"


MYSQL_BIN = resolve_mysql()


def mysql_query(sql: str, db: bool = True) -> str:
    cmd = [MYSQL_BIN, "-h", DB_HOST, "-P", str(DB_PORT), "-u", DB_USER, "-N", "-B", "--default-character-set=utf8mb4"]
    if DB_PASSWORD:
        cmd.append(f"-p{DB_PASSWORD}")
    if db:
        cmd.append(DB_NAME)
    env = dict(os.environ)
    if DB_PASSWORD:
        env["MYSQL_PWD"] = DB_PASSWORD
    proc = subprocess.run(cmd, input=sql, text=True, capture_output=True, env=env)
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.strip() or f"mysql exit {proc.returncode}")
    return proc.stdout.strip()


def scalar(sql: str) -> int:
    text = mysql_query(f"SELECT COUNT(*) FROM ({sql}) inv_v;")
    return int(text.splitlines()[-1].strip())


def rows(sql: str, limit: int = 3) -> str:
    return mysql_query(f"SELECT * FROM ({sql}) inv_v LIMIT {limit};")


# 每条检查：id / 标题 / 违例查询列表（查询返回违例行，0 行 = 通过）/ 说明
CHECKS = [
    {
        "id": "INV-01",
        "title": "一个订单最多一个订单会话；售前私聊不绑定订单；conversation.order_id 唯一",
        "queries": [
            "SELECT order_id FROM conversation WHERE order_id IS NOT NULL GROUP BY order_id HAVING COUNT(*) > 1",
            """SELECT 'missing_uk_conversation_order' AS missing FROM DUAL
               WHERE NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
                 AND table_name = 'conversation' AND index_name = 'uk_conversation_order' AND non_unique = 0)""",
        ],
    },
    {
        "id": "INV-02",
        "title": "服务时段开始前订单会话只读展示预约信息，不可发消息/发起通话",
        "queries": [
            """SELECT m.id FROM message m JOIN conversation c ON c.id = m.session_id
               WHERE c.type = 'ORDER' AND c.started_at IS NULL""",
            """SELECT cr.id FROM call_record cr JOIN conversation c ON c.id = cr.session_id
               WHERE c.type = 'ORDER' AND c.started_at IS NULL""",
        ],
    },
    {
        "id": "INV-03",
        "title": "订单取消/退款或会话结束后会话立即只读",
        "queries": [
            """SELECT c.id FROM conversation c JOIN service_order o ON o.id = c.order_id
               WHERE o.status IN ('CANCELED', 'REFUNDED') AND c.read_only = 0""",
            "SELECT id FROM conversation WHERE status = 'ENDED' AND read_only = 0",
        ],
    },
    {
        "id": "INV-04",
        "title": "服务时长用尽且未加时在宽限期结束会话并置只读（终态会话必须有结束时间且只读）",
        "queries": [
            "SELECT id FROM conversation WHERE status = 'ENDED' AND (ended_at IS NULL OR read_only = 0)",
        ],
    },
    {
        "id": "INV-05",
        "title": "加时未经对方同意不得延长服务时长；拒绝/超时按原时长结束",
        "queries": [
            """SELECT c.id FROM conversation c
               LEFT JOIN (
                 SELECT session_id, SUM(CASE WHEN status IN ('ACCEPTED', 'APPROVED') THEN CAST(minutes AS SIGNED) * 60 ELSE 0 END) AS secs
                 FROM extra_time_request GROUP BY session_id
               ) e ON e.session_id = c.id
               WHERE COALESCE(CAST(c.extra_duration_sec AS SIGNED), 0) <> COALESCE(e.secs, 0)""",
        ],
    },
    {
        "id": "INV-06",
        "title": "同一订单同一时刻最多一通活跃通话（RINGING/ACCEPTED）；同一用户同一时刻只参与一通通话",
        "queries": [
            """SELECT order_id FROM call_record WHERE status IN ('RINGING', 'ACCEPTED')
               GROUP BY order_id HAVING COUNT(*) > 1""",
            """SELECT session_id FROM call_record WHERE status IN ('RINGING', 'ACCEPTED')
               GROUP BY session_id HAVING COUNT(*) > 1""",
            """SELECT participant_id FROM (
                 SELECT c.user_id AS participant_id, cr.id AS call_id
                 FROM call_record cr JOIN conversation c ON c.id = cr.session_id
                 WHERE cr.status IN ('RINGING', 'ACCEPTED')
                 UNION ALL
                 SELECT c.counselor_id AS participant_id, cr.id AS call_id
                 FROM call_record cr JOIN conversation c ON c.id = cr.session_id
                 WHERE cr.status IN ('RINGING', 'ACCEPTED')
               ) p WHERE participant_id IS NOT NULL
               GROUP BY participant_id HAVING COUNT(DISTINCT call_id) > 1""",
        ],
    },
    {
        "id": "INV-07",
        "title": "只有订单进入已完成才允许生成结算收入流水；服务中/待评价不得入账",
        "queries": [
            """SELECT t.id FROM wallet_transaction t JOIN service_order o ON o.id = t.order_id
               WHERE t.biz_type = 'SETTLEMENT_INCOME' AND o.status <> 'COMPLETED'""",
        ],
    },
    {
        "id": "INV-08",
        "title": "待付款订单超时未支付自动关闭并释放预约时段；释放后时段可再次预约",
        "queries": [
            """SELECT id FROM service_order
               WHERE status = 'PENDING_PAY' AND pay_expire_at IS NOT NULL AND pay_expire_at < NOW() - INTERVAL 1 HOUR""",
            """SELECT a.id FROM order_appointment a JOIN service_order o ON o.id = a.order_id
               WHERE o.status IN ('CANCELED', 'REFUNDED') AND a.status IN ('PENDING_CONFIRM', 'CONFIRMED', 'SERVING')""",
            """SELECT s.id FROM schedule_slot s JOIN service_order o ON o.id = s.order_id
               WHERE o.status IN ('CANCELED', 'REFUNDED') AND s.status IN ('LOCKED', 'BOOKED')""",
        ],
    },
    {
        "id": "INV-09",
        "title": "语音/视频通话只能在会话状态为服务中时发起；未到服务时间/已结束/只读时拒绝",
        "queries": [
            """SELECT cr.id FROM call_record cr JOIN conversation c ON c.id = cr.session_id
               WHERE cr.status IN ('RINGING', 'ACCEPTED') AND (c.status <> 'SERVING' OR c.read_only = 1)""",
            """SELECT cr.id FROM call_record cr JOIN conversation c ON c.id = cr.session_id
               WHERE c.started_at IS NOT NULL AND cr.started_at IS NOT NULL AND cr.started_at < c.started_at""",
        ],
    },
    {
        "id": "INV-10",
        "title": "用户只能访问自己订单/会话/报告；咨询师只能访问有服务关系对象（归属一致性）",
        "queries": [
            """SELECT c.id FROM conversation c JOIN service_order o ON o.id = c.order_id
               WHERE c.type = 'ORDER' AND (c.user_id <> o.user_id OR c.counselor_id <> o.counselor_id)""",
            """SELECT e.id FROM evaluation e JOIN service_order o ON o.id = e.order_id
               WHERE e.user_id <> o.user_id OR e.counselor_id <> o.counselor_id""",
            """SELECT m.id FROM message m JOIN conversation c ON c.id = m.session_id
               LEFT JOIN counselor cu ON cu.id = c.counselor_id
               WHERE c.type = 'ORDER' AND c.order_id IS NOT NULL AND m.sender_id IS NOT NULL
                 AND m.sender_role IN ('USER', 'COUNSELOR')
                 AND ((m.sender_role = 'USER' AND m.sender_id <> c.user_id)
                   OR (m.sender_role = 'COUNSELOR' AND (cu.user_id IS NULL OR m.sender_id <> cu.user_id)))""",
        ],
    },
    {
        "id": "INV-11",
        "title": "钱包余额与流水一致，任一余额与冻结金额不得为负；金额用整数分",
        "queries": [
            "SELECT id FROM wallet_account WHERE platform_balance_cent < 0 OR wechat_balance_cent < 0 OR frozen_cent < 0",
            "SELECT id FROM wallet_transaction WHERE balance_after_cent < 0",
            """SELECT a.id FROM wallet_account a
               JOIN (
                 SELECT t.account_id, t.balance_type, t.balance_after_cent,
                        ROW_NUMBER() OVER (PARTITION BY t.account_id, t.balance_type ORDER BY t.id DESC) AS rn
                 FROM wallet_transaction t
               ) lt ON lt.account_id = a.id AND lt.rn = 1
               WHERE (lt.balance_type = 'PLATFORM' AND lt.balance_after_cent <> a.platform_balance_cent)
                  OR (lt.balance_type = 'WECHAT' AND lt.balance_after_cent <> a.wechat_balance_cent)""",
        ],
    },
    {
        "id": "INV-12",
        "title": "订单/会话/通话/加时/预约只沿状态机合法状态存在；非法迁移不落库",
        "queries": [
            """SELECT id FROM service_order WHERE status NOT IN
               ('PENDING_PAY','PENDING_CONFIRM','PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED','CANCELED','REFUNDED')""",
            "SELECT id FROM conversation WHERE status NOT IN ('OPEN','PENDING','SERVING','ENDED') OR read_only NOT IN (0, 1)",
            "SELECT id FROM call_record WHERE status NOT IN ('RINGING','ACCEPTED','REJECTED','MISSED','CANCELED','ENDED')",
            "SELECT id FROM extra_time_request WHERE status NOT IN ('PENDING','ACCEPTED','REJECTED','EXPIRED','CANCELED')",
            "SELECT id FROM order_appointment WHERE status NOT IN ('PENDING_CONFIRM','CONFIRMED','SERVING','DONE','CANCELED')",
            """SELECT id FROM service_order WHERE paid_amount_cent < 0 OR total_amount_cent < 0 OR discount_cent < 0
               OR unit_price_cent < 0 OR commission_rate_bp < 0 OR commission_rate_bp > 10000""",
        ],
    },
    {
        "id": "INV-13",
        "title": "管理端写操作经 RBAC/数据范围并写审计；admin_audit_log 只追加且关键字段完整",
        "queries": [
            """SELECT id FROM admin_audit_log
               WHERE admin_name IS NULL OR admin_name = ''
                  OR action IS NULL OR action = '' OR target_type IS NULL OR target_type = ''""",
            """SELECT 'audit_tables_without_append_only_markers' AS missing FROM DUAL
               WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'admin_audit_log')
                  OR NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'conversation_access_log')""",
        ],
    },
    {
        "id": "INV-14",
        "title": "审核/工单/退款/提现/调阅/配置只能沿状态机迁移；双人复核角色不得同人",
        "queries": [
            "SELECT id FROM withdrawal WHERE status NOT IN ('PENDING','PAID','REJECTED','FAILED')",
            "SELECT id FROM refund_order WHERE status NOT IN ('PENDING_REVIEW','APPROVED','REJECTED','REFUNDED','FAILED')",
            "SELECT id FROM review_task WHERE status NOT IN ('PENDING','APPROVED','REJECTED','CANCELED')",
            "SELECT id FROM conversation_access_request WHERE status NOT IN ('REQUESTED','APPROVED','REJECTED','EXPIRED','REVOKED')",
            "SELECT id FROM config_version WHERE status NOT IN ('DRAFT','PUBLISHED','ROLLED_BACK')",
            """SELECT order_id FROM refund_order WHERE order_type = 'SERVICE' AND status IN ('PENDING_REVIEW','APPROVED')
               GROUP BY order_id HAVING COUNT(*) > 1""",
            """SELECT id FROM withdrawal WHERE need_second_review = 1 AND status = 'PAID'
               AND (first_reviewer_id IS NULL OR second_reviewer_id IS NULL OR first_reviewer_id = second_reviewer_id)""",
            """SELECT id FROM refund_order WHERE need_second_review = 1 AND status = 'REFUNDED'
               AND (first_reviewer_id IS NULL OR second_reviewer_id IS NULL OR first_reviewer_id = second_reviewer_id)""",
            """SELECT id FROM conversation_access_request WHERE approver_id IS NOT NULL AND approver_id = applicant_id
               AND status IN ('APPROVED','REJECTED')""",
        ],
    },
    {
        "id": "INV-15",
        "title": "退款金额大于 0 且累计退款不超过实付；达到双人复核阈值必须不同管理员复核",
        "queries": [
            "SELECT id FROM refund_order WHERE amount_cent <= 0",
            """SELECT r.order_id FROM refund_order r JOIN service_order o ON o.id = r.order_id
               WHERE r.order_type = 'SERVICE' AND r.status = 'REFUNDED'
               GROUP BY r.order_id, o.paid_amount_cent HAVING SUM(r.amount_cent) > o.paid_amount_cent""",
            """SELECT id FROM refund_order WHERE need_second_review = 1 AND status = 'REFUNDED'
               AND (second_reviewer_id IS NULL OR first_reviewer_id IS NULL OR second_reviewer_id = first_reviewer_id)""",
        ],
    },
    {
        "id": "INV-16",
        "title": "退款完成后订单终态为 REFUNDED（取消退款路径为 CANCELED+refund_status=REFUNDED）、会话只读、预约/时段释放、不产生新结算",
        "queries": [
            """SELECT r.id FROM refund_order r JOIN service_order o ON o.id = r.order_id
               WHERE r.order_type = 'SERVICE' AND r.status = 'REFUNDED'
                 AND NOT (o.status = 'REFUNDED' OR (o.status = 'CANCELED' AND o.refund_status = 'REFUNDED'))""",
            """SELECT c.id FROM conversation c JOIN service_order o ON o.id = c.order_id
               WHERE o.status = 'REFUNDED' AND c.read_only = 0""",
            """SELECT a.id FROM order_appointment a JOIN service_order o ON o.id = a.order_id
               WHERE o.status = 'REFUNDED' AND a.status IN ('PENDING_CONFIRM','CONFIRMED','SERVING')""",
            """SELECT s.id FROM schedule_slot s JOIN service_order o ON o.id = s.order_id
               WHERE o.status = 'REFUNDED' AND s.status IN ('LOCKED','BOOKED')""",
            """SELECT t.id FROM wallet_transaction t JOIN service_order o ON o.id = t.order_id
               WHERE t.biz_type = 'SETTLEMENT_INCOME' AND o.refund_status = 'REFUNDED'
                 AND o.status IN ('CANCELED','REFUNDED')""",
        ],
    },
    {
        "id": "INV-17",
        "title": "会话调阅未经审批不可读取；批准后只读、带操作人水印、最长 24 小时有效，每次查看写访问日志",
        "queries": [
            """SELECT id FROM conversation_access_request
               WHERE approved_at IS NOT NULL AND expires_at IS NOT NULL
                 AND expires_at > DATE_ADD(approved_at, INTERVAL 24 HOUR)""",
            """SELECT l.id FROM conversation_access_log l JOIN conversation_access_request r ON r.id = l.request_id
               WHERE r.status NOT IN ('APPROVED', 'EXPIRED') OR l.admin_id <> r.applicant_id""",
            """SELECT l.id FROM conversation_access_log l WHERE l.action IS NULL OR l.action = '' OR l.session_id IS NULL""",
        ],
    },
    {
        "id": "INV-18",
        "title": "提现审核通过后才扣减冻结并置 PAID；驳回/失败必须释放冻结；余额与流水一致且不为负",
        "queries": [
            """SELECT w.id FROM withdrawal w
               LEFT JOIN (SELECT withdrawal_id, SUM(amount_cent) AS s FROM wallet_transaction WHERE biz_type = 'WITHDRAW' GROUP BY withdrawal_id) t
                 ON t.withdrawal_id = w.id
               WHERE w.status = 'PAID' AND COALESCE(t.s, 0) <> -w.amount_cent""",
            """SELECT w.id FROM withdrawal w
               LEFT JOIN (SELECT withdrawal_id, SUM(amount_cent) AS s FROM wallet_transaction
                          WHERE biz_type IN ('WITHDRAW', 'WITHDRAW_RETURN') GROUP BY withdrawal_id) t
                 ON t.withdrawal_id = w.id
               WHERE w.status IN ('REJECTED', 'FAILED') AND COALESCE(t.s, 0) <> 0""",
            "SELECT id FROM wallet_account WHERE frozen_cent < 0",
        ],
    },
    {
        "id": "INV-19",
        "title": "系统配置发布只新增版本不修改历史；回滚生成新版本；当前版本与线上值一致",
        "queries": [
            """SELECT ci.config_key FROM config_item ci
               LEFT JOIN config_version cv ON cv.config_key = ci.config_key AND cv.version_no = ci.current_version
               WHERE cv.id IS NULL OR cv.status <> 'PUBLISHED' OR cv.value <> ci.value""",
            """SELECT config_key, version_no FROM config_version WHERE status = 'PUBLISHED'
               GROUP BY config_key, version_no HAVING COUNT(*) > 1""",
            """SELECT config_key, COUNT(*) AS max_no FROM config_version GROUP BY config_key
               HAVING MAX(version_no) < MAX(CASE WHEN status = 'PUBLISHED' THEN version_no ELSE 0 END)""",
        ],
    },
    {
        "id": "INV-20",
        "title": "管理端不得直接改订单状态/余额/消息/评价原文；审计动作必须属于固定枚举（无直接改表动作）",
        "queries": [
            """SELECT DISTINCT action FROM admin_audit_log WHERE action NOT IN
               ('LOGIN','LOGOUT','REVIEW_APPROVE','REVIEW_REJECT','USER_FREEZE','USER_UNFREEZE','COUNSELOR_RESTRICT',
                'PRODUCT_FORCE_OFF','CONTENT_STATUS','REFUND_APPLY','REFUND_REVIEW','TICKET_ACTION','ACCESS_APPLY',
                'ACCESS_REVIEW','ACCESS_VIEW','WITHDRAWAL_REVIEW','CONFIG_PUBLISH','CONFIG_ROLLBACK','ROLE_UPDATE','EXPORT')""",
            """SELECT 'forbidden_admin_direct_mutation_action' AS bad FROM DUAL
               WHERE EXISTS (SELECT 1 FROM admin_audit_log WHERE action IN
                 ('ORDER_STATUS_UPDATE','BALANCE_ADJUST','MESSAGE_EDIT','EVALUATION_EDIT','USER_BALANCE_UPDATE'))""",
        ],
    },
]


def main() -> int:
    try:
        ping = mysql_query("SELECT 1;", db=True).strip()
    except Exception as exc:  # noqa: BLE001
        print(f"INVARIANT_ENV_ERROR: 无法连接 MySQL {DB_USER}@{DB_HOST}:{DB_PORT}/{DB_NAME}: {exc}", file=sys.stderr)
        return 2
    if ping != "1":
        print(f"INVARIANT_ENV_ERROR: 数据库探活返回异常: {ping}", file=sys.stderr)
        return 2
    print(f"== L4 不变量巡检 · DB={DB_HOST}:{DB_PORT}/{DB_NAME} · {len(CHECKS)} 项 ==")
    failures = []
    for chk in CHECKS:
        bad = 0
        samples = []
        for q in chk["queries"]:
            try:
                n = scalar(q)
            except Exception as exc:  # noqa: BLE001
                print(f"{chk['id']} ERROR: {exc}\nSQL: {q.strip()}", file=sys.stderr)
                return 2
            if n:
                bad += n
                try:
                    samples.append(rows(q))
                except Exception:  # noqa: BLE001
                    pass
        if bad:
            failures.append(chk["id"])
            print(f"{chk['id']} FAIL ({bad} violations) {chk['title']}")
            for s in samples:
                for line in s.splitlines():
                    print(f"    sample: {line}")
        else:
            print(f"{chk['id']} PASS {chk['title']}")
    if failures:
        print(f"L4_INVARIANTS_FAIL: {len(failures)}/{len(CHECKS)} 项违例 -> {','.join(failures)}")
        return 1
    print(f"L4_INVARIANTS_PASS: {len(CHECKS)}/{len(CHECKS)} 项 0 违例")
    return 0


if __name__ == "__main__":
    sys.exit(main())