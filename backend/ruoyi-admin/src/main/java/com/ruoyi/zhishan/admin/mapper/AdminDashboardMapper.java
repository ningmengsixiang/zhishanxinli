package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminTodoRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

/**
 * M11 管理工作台聚合查询（TK-042 / API-ADMIN-03）。
 * 全部为只读聚合；待办来源：counselor_cert / counselor_profile_item / counselor_product / content_item /
 * withdrawal / refund_order / dispatch_record；工单表由 TK-047 落地后再接入。
 */
@Mapper
public interface AdminDashboardMapper {

    String LISTEN_ONLINE = "c.account_status = 'ACTIVE' AND c.name IS NOT NULL AND c.name != '' "
            + "AND COALESCE(c.switch_listen, 'false') IN ('true', '1', 'ON') AND c.work_status = 'ONLINE' "
            + "AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type = 'REAL_NAME') "
            + "AND EXISTS (SELECT 1 FROM counselor_cert cc WHERE cc.counselor_id = c.id AND cc.status = 'APPROVED' AND cc.type = 'LISTENER') ";

    String TODO_COLS = "id, title, submittedAt, deadlineAt";

    // ------------------------------------------------------------ 今日概览

    @Select("SELECT COUNT(*) FROM service_order WHERE created_at >= #{start} AND created_at < #{end}")
    int countTodayOrders(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(amount_cent), 0) FROM payment_record "
            + "WHERE status = 'SUCCESS' AND paid_at >= #{start} AND paid_at < #{end}")
    long sumTodayPaidCent(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(amount_cent), 0) FROM refund_order "
            + "WHERE status = 'REFUNDED' AND updated_at >= #{start} AND updated_at < #{end}")
    long sumTodayRefundCent(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 今日新增用户：首次登录/注册日志落在今日内的去重用户数。 */
    @Select("SELECT COUNT(DISTINCT l.user_id) FROM user_login_log l "
            + "WHERE l.user_id IS NOT NULL AND l.created_at >= #{start} AND l.created_at < #{end} "
            + "AND NOT EXISTS (SELECT 1 FROM user_login_log p WHERE p.user_id = l.user_id AND p.created_at < #{start})")
    int countTodayNewUsers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM counselor c WHERE c.account_status = 'ACTIVE' AND c.work_status = 'ONLINE'")
    int countOnlineCounselors();

    @Select("SELECT COUNT(*) FROM counselor c WHERE " + LISTEN_ONLINE)
    int countOnlineListeners();

    // ------------------------------------------------------------ 待办计数

    @Select("SELECT COUNT(*) FROM counselor_cert WHERE status = 'PENDING'")
    int countPendingCerts();

    @Select("SELECT COUNT(*) FROM counselor_profile_item WHERE audit_status = 'PENDING'")
    int countPendingProfileItems();

    @Select("SELECT COUNT(*) FROM counselor_product WHERE status = 'PENDING_REVIEW'")
    int countPendingProducts();

    @Select("SELECT COUNT(*) FROM content_item WHERE status = 'DRAFT'")
    int countDraftContents();

    @Select("SELECT COUNT(*) FROM withdrawal WHERE status = 'PENDING'")
    int countPendingWithdrawals();

    @Select("SELECT COUNT(*) FROM refund_order WHERE status = 'PENDING_REVIEW'")
    int countPendingRefunds();

    @Select("SELECT COUNT(*) FROM dispatch_record WHERE status = 'FAILED_TIMEOUT' "
            + "OR (status = 'WAITING' AND timeout_at <= #{now})")
    int countAbnormalDispatches(@Param("now") LocalDateTime now);

    // ------------------------------------------------------------ 待办明细

    @Select("SELECT cc.id AS id, cc.type AS title, COALESCE(cc.submitted_at, cc.created_at) AS submittedAt, "
            + "NULL AS deadlineAt FROM counselor_cert cc WHERE cc.status = 'PENDING' "
            + "ORDER BY COALESCE(cc.submitted_at, cc.created_at) ASC, cc.id ASC LIMIT #{limit}")
    @Results(id = "todoCert", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listPendingCerts(@Param("limit") int limit);

    @Select("SELECT p.id AS id, p.category AS title, COALESCE(p.updated_at, p.created_at) AS submittedAt, "
            + "NULL AS deadlineAt FROM counselor_profile_item p WHERE p.audit_status = 'PENDING' "
            + "ORDER BY COALESCE(p.updated_at, p.created_at) ASC, p.id ASC LIMIT #{limit}")
    @Results(id = "todoProfile", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listPendingProfileItems(@Param("limit") int limit);

    @Select("SELECT p.id AS id, COALESCE(p.title, CONCAT('商品 #', p.id)) AS title, "
            + "COALESCE(p.updated_at, p.created_at) AS submittedAt, NULL AS deadlineAt "
            + "FROM counselor_product p WHERE p.status = 'PENDING_REVIEW' "
            + "ORDER BY COALESCE(p.updated_at, p.created_at) ASC, p.id ASC LIMIT #{limit}")
    @Results(id = "todoProduct", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listPendingProducts(@Param("limit") int limit);

    @Select("SELECT c.id AS id, COALESCE(c.title, CONCAT('内容 #', c.id)) AS title, "
            + "COALESCE(c.updated_at, c.created_at) AS submittedAt, NULL AS deadlineAt "
            + "FROM content_item c WHERE c.status = 'DRAFT' "
            + "ORDER BY COALESCE(c.updated_at, c.created_at) ASC, c.id ASC LIMIT #{limit}")
    @Results(id = "todoContent", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listDraftContents(@Param("limit") int limit);

    @Select("SELECT w.id AS id, COALESCE(w.withdraw_no, CONCAT('提现 #', w.id)) AS title, "
            + "w.created_at AS submittedAt, NULL AS deadlineAt FROM withdrawal w WHERE w.status = 'PENDING' "
            + "ORDER BY w.created_at ASC, w.id ASC LIMIT #{limit}")
    @Results(id = "todoWithdrawal", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listPendingWithdrawals(@Param("limit") int limit);

    @Select("SELECT r.id AS id, COALESCE(r.refund_no, CONCAT('退款 #', r.id)) AS title, "
            + "r.created_at AS submittedAt, NULL AS deadlineAt FROM refund_order r WHERE r.status = 'PENDING_REVIEW' "
            + "ORDER BY r.created_at ASC, r.id ASC LIMIT #{limit}")
    @Results(id = "todoRefund", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listPendingRefunds(@Param("limit") int limit);

    @Select("SELECT d.id AS id, CONCAT('订单 #', d.order_id) AS title, d.created_at AS submittedAt, "
            + "d.timeout_at AS deadlineAt FROM dispatch_record d WHERE d.status = 'FAILED_TIMEOUT' "
            + "OR (d.status = 'WAITING' AND d.timeout_at <= #{now}) "
            + "ORDER BY d.created_at ASC, d.id ASC LIMIT #{limit}")
    @Results(id = "todoDispatch", value = {
            @Result(column = "id", property = "id"),
            @Result(column = "title", property = "title"),
            @Result(column = "submittedAt", property = "submittedAt"),
            @Result(column = "deadlineAt", property = "deadlineAt")})
    List<AdminTodoRow> listAbnormalDispatches(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
