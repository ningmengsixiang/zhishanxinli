package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminDispatchRow;
import com.ruoyi.zhishan.admin.AdminOrderRow;
import com.ruoyi.zhishan.order.RefundOrderRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M11-TK046 订单/退款/派单管理查询与状态更新（API-ADMIN-16~19）。 */
@Mapper
public interface AdminOrderMapper {

    // ------------------------------------------------------------ 订单列表 / 详情

    String SERVICE_ORDER_COLS = "o.id AS orderId, o.order_no AS orderNo, o.type, o.status, o.user_id AS userId, "
            + "u.nickname AS userNickname, u.phone_cipher AS userPhoneCipher, o.counselor_id AS counselorId, "
            + "c.name AS counselorName, o.product_id AS productId, o.package_id AS packageId, o.service_mode AS serviceMode, "
            + "o.contact_name AS contactName, o.question_desc AS questionDesc, o.quantity, o.used_count AS usedCount, "
            + "o.unit_price_cent AS unitPriceCent, o.total_amount_cent AS totalAmountCent, o.discount_cent AS discountCent, "
            + "o.paid_amount_cent AS paidAmountCent, o.commission_rate_bp AS commissionRateBp, "
            + "o.counselor_income_cent AS counselorIncomeCent, o.pay_channel AS payChannel, o.pay_expire_at AS payExpireAt, "
            + "o.paid_at AS paidAt, o.confirmed_at AS confirmedAt, o.completed_at AS completedAt, "
            + "o.cancel_reason AS cancelReason, o.cancel_reason_code AS cancelReasonCode, o.refund_status AS refundStatus, "
            + "o.created_at AS createdAt, o.updated_at AS updatedAt";

    @Select("<script>SELECT " + SERVICE_ORDER_COLS + " FROM service_order o "
            + "LEFT JOIN `user` u ON u.id = o.user_id LEFT JOIN counselor c ON c.id = o.counselor_id WHERE 1 = 1 "
            + "<if test='orderNo != null'> AND o.order_no LIKE CONCAT('%', #{orderNo}, '%')</if>"
            + "<if test='type != null'> AND o.type = #{type}</if>"
            + "<if test='status != null'> AND o.status = #{status}</if>"
            + " ORDER BY o.created_at DESC, o.id DESC</script>")
    List<AdminOrderRow> listServiceOrders(@Param("orderNo") String orderNo, @Param("type") String type,
                                          @Param("status") String status);

    @Select("SELECT " + SERVICE_ORDER_COLS + " FROM service_order o "
            + "LEFT JOIN `user` u ON u.id = o.user_id LEFT JOIN counselor c ON c.id = o.counselor_id WHERE o.id = #{id}")
    AdminOrderRow findServiceOrder(long id);

    String ASSESSMENT_ORDER_COLS = "a.id AS orderId, a.order_no AS orderNo, 'ASSESSMENT' AS type, a.status, a.user_id AS userId, "
            + "u.nickname AS userNickname, u.phone_cipher AS userPhoneCipher, a.assessment_id AS assessmentId, "
            + "d.title AS assessmentTitle, a.amount_cent AS paidAmountCent, a.amount_cent AS totalAmountCent, "
            + "a.pay_channel AS payChannel, a.payment_no AS paymentNo, a.paid_at AS paidAt, a.submitted_at AS submittedAt, "
            + "a.created_at AS createdAt, a.updated_at AS updatedAt, "
            + "CASE WHEN a.status = 'REFUNDED' THEN 'REFUNDED' ELSE 'NONE' END AS refundStatus "
            + "FROM assessment_order a LEFT JOIN `user` u ON u.id = a.user_id "
            + "LEFT JOIN assessment_definition d ON d.id = a.assessment_id WHERE 1 = 1 ";

    @Select("<script>SELECT " + ASSESSMENT_ORDER_COLS
            + "<if test='orderNo != null'> AND a.order_no LIKE CONCAT('%', #{orderNo}, '%')</if>"
            + "<if test='status != null'> AND a.status = #{status}</if>"
            + " ORDER BY a.created_at DESC, a.id DESC</script>")
    List<AdminOrderRow> listAssessmentOrders(@Param("orderNo") String orderNo, @Param("status") String status);

    @Select("SELECT " + ASSESSMENT_ORDER_COLS + " AND a.id = #{id}")
    AdminOrderRow findAssessmentOrder(long id);

    @Select("SELECT COUNT(*) FROM payment_record WHERE order_id = #{orderId}")
    int countPayments(long orderId);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId}")
    int countMessages(long sessionId);

    @Select("SELECT COUNT(*) FROM call_record WHERE order_id = #{orderId}")
    int countCalls(long orderId);

    @Select("SELECT from_state AS fromState, to_state AS toState, actor_id AS actorId, actor_role AS actorRole, "
            + "reason, created_at AS createdAt FROM state_transition_log WHERE entity_type = #{entityType} "
            + "AND entity_id = #{entityId} ORDER BY created_at ASC, id ASC")
    List<Map<String, Object>> listTimeline(@Param("entityType") String entityType, @Param("entityId") long entityId);

    // ------------------------------------------------------------ 退款（后台发起/复核）

    @Insert("INSERT INTO refund_order (order_id, order_type, payment_id, amount_cent, refund_type, responsibility, "
            + "reason_code, reason_text, status, review_stage, need_second_review, snapshot, idempotency_key, "
            + "created_at, updated_at) VALUES (#{orderId}, #{orderType}, #{paymentId}, #{amountCent}, #{refundType}, "
            + "#{responsibility}, #{reasonCode}, #{reasonText}, #{status}, #{reviewStage}, #{needSecondReview}, "
            + "#{snapshot}, #{idempotencyKey}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRefund(RefundOrderRow row);

    @Update("UPDATE service_order SET status = 'REFUNDED', refund_status = 'REFUNDED', cancel_reason_code = #{reasonCode}, "
            + "cancel_reason = #{reason}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND status NOT IN ('REFUNDED', 'CANCELED', 'PENDING_PAY')")
    int markServiceOrderRefunded(@Param("id") long id, @Param("reasonCode") String reasonCode,
                                 @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Update("UPDATE assessment_order SET status = 'REFUNDED', updated_at = #{now} "
            + "WHERE id = #{id} AND status NOT IN ('REFUNDED', 'CANCELED', 'PENDING_PAY')")
    int markAssessmentOrderRefunded(@Param("id") long id, @Param("now") LocalDateTime now);

    // ------------------------------------------------------------ 派单记录

    @Select("<script>SELECT d.id AS dispatchId, d.order_id AS orderId, o.order_no AS orderNo, "
            + "d.counselor_id AS counselorId, c.name AS counselorName, d.status, d.timeout_at AS timeoutAt, "
            + "d.accepted_at AS acceptedAt, d.fail_reason AS failReason, d.created_at AS createdAt "
            + "FROM dispatch_record d LEFT JOIN service_order o ON o.id = d.order_id "
            + "LEFT JOIN counselor c ON c.id = d.counselor_id WHERE 1 = 1 "
            + "<if test='status != null'> AND d.status = #{status}</if>"
            + "<if test='counselorId != null'> AND d.counselor_id = #{counselorId}</if>"
            + "<if test='since != null'> AND d.created_at &gt;= #{since}</if>"
            + " ORDER BY d.created_at DESC, d.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<AdminDispatchRow> listDispatchRecords(@Param("status") String status, @Param("counselorId") Long counselorId,
                                               @Param("since") LocalDateTime since, @Param("offset") int offset,
                                               @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM dispatch_record d WHERE 1 = 1 "
            + "<if test='status != null'> AND d.status = #{status}</if>"
            + "<if test='counselorId != null'> AND d.counselor_id = #{counselorId}</if>"
            + "<if test='since != null'> AND d.created_at &gt;= #{since}</if></script>")
    int countDispatchRecords(@Param("status") String status, @Param("counselorId") Long counselorId,
                             @Param("since") LocalDateTime since);
}
