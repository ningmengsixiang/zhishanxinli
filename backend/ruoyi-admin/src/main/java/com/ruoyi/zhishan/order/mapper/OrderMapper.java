package com.ruoyi.zhishan.order.mapper;

import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.presale.mapper.PresaleMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M2 订单聚合 Mapper：service_order / order_snapshot / order_appointment / 订单会话 / 通知 / 状态流水 / 时段占用。 */
@Mapper
public interface OrderMapper {

    String ORDER_COLS = "id, order_no AS orderNo, type, user_id AS userId, counselor_id AS counselorId, "
            + "product_id AS productId, package_id AS packageId, service_mode AS serviceMode, contact_name AS contactName, "
            + "question_desc AS questionDesc, quantity, used_count AS usedCount, unit_price_cent AS unitPriceCent, "
            + "total_amount_cent AS totalAmountCent, discount_cent AS discountCent, paid_amount_cent AS paidAmountCent, "
            + "status, sub_status AS subStatus, commission_rate_bp AS commissionRateBp, "
            + "counselor_income_cent AS counselorIncomeCent, pay_channel AS payChannel, pay_expire_at AS payExpireAt, "
            + "paid_at AS paidAt, confirmed_at AS confirmedAt, completed_at AS completedAt, cancel_reason AS cancelReason, "
            + "cancel_reason_code AS cancelReasonCode, idempotency_key AS idempotencyKey, refund_status AS refundStatus, "
            + "version, created_at AS createdAt, updated_at AS updatedAt";

    String APPT_COLS = "id, order_id AS orderId, seq, slot_id AS slotId, start_at AS startAt, end_at AS endAt, "
            + "status, created_at AS createdAt, updated_at AS updatedAt";

    String SNAP_COLS = "id, order_id AS orderId, product_id AS productId, product_name AS productName, "
            + "price_cent AS priceCent, duration_min AS durationMin, modes, service_mode AS serviceMode, "
            + "commission_rate_bp AS commissionRateBp, refund_rule AS refundRule, special_rules AS specialRules, "
            + "appointment_json AS appointmentJson, sha256, created_at AS createdAt";

    // ---------- service_order ----------

    @Select("SELECT " + ORDER_COLS + " FROM service_order WHERE id = #{id}")
    OrderRow findById(long id);

    @Select("SELECT " + ORDER_COLS + " FROM service_order WHERE order_no = #{orderNo}")
    OrderRow findByOrderNo(String orderNo);

    @Select("SELECT " + ORDER_COLS + " FROM service_order WHERE idempotency_key = #{key} LIMIT 1")
    OrderRow findByIdempotencyKey(String key);

    @Insert("INSERT INTO service_order (type, user_id, counselor_id, product_id, package_id, service_mode, contact_name, question_desc, "
            + "quantity, used_count, unit_price_cent, total_amount_cent, discount_cent, paid_amount_cent, status, "
            + "commission_rate_bp, counselor_income_cent, pay_expire_at, cancel_reason_code, idempotency_key, refund_status, "
            + "version, created_at, updated_at) VALUES (#{type}, #{userId}, #{counselorId}, #{productId}, #{packageId}, #{serviceMode}, "
            + "#{contactName}, #{questionDesc}, #{quantity}, #{usedCount}, #{unitPriceCent}, #{totalAmountCent}, "
            + "#{discountCent}, #{paidAmountCent}, #{status}, #{commissionRateBp}, #{counselorIncomeCent}, #{payExpireAt}, "
            + "#{cancelReasonCode}, #{idempotencyKey}, #{refundStatus}, #{version}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OrderRow row);

    @Update("UPDATE service_order SET order_no = #{orderNo}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateOrderNo(@Param("id") long id, @Param("orderNo") String orderNo, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE service_order SET status = 'PENDING_CONFIRM', pay_channel = #{channel}, paid_at = #{paidAt}, "
            + "version = version + 1, updated_at = #{paidAt} WHERE id = #{id} AND status = 'PENDING_PAY'")
    int markPaid(@Param("id") long id, @Param("channel") String channel, @Param("paidAt") LocalDateTime paidAt);

    /** 倾听订单支付成功：PENDING_PAY → PENDING_SERVE（等待派单 / 接单）。 */
    @Update("UPDATE service_order SET status = 'PENDING_SERVE', pay_channel = #{channel}, paid_at = #{paidAt}, "
            + "version = version + 1, updated_at = #{paidAt} WHERE id = #{id} AND status = 'PENDING_PAY'")
    int markListeningPaid(@Param("id") long id, @Param("channel") String channel, @Param("paidAt") LocalDateTime paidAt);

    /** 倾听订单接单成功：PENDING_SERVE → SERVING（服务中，开始计时）。 */
    @Update("UPDATE service_order SET status = 'SERVING', confirmed_at = #{acceptedAt}, version = version + 1, "
            + "updated_at = #{acceptedAt} WHERE id = #{id} AND status = 'PENDING_SERVE'")
    int markListeningServing(@Param("id") long id, @Param("acceptedAt") LocalDateTime acceptedAt);

    /** 倾听订单派单超时退款完成：PENDING_SERVE → REFUNDED（带退款原因与退款状态）。 */
    @Update("UPDATE service_order SET status = 'REFUNDED', refund_status = 'REFUNDED', cancel_reason_code = #{reasonCode}, "
            + "cancel_reason = #{reason}, version = version + 1, updated_at = #{now} WHERE id = #{id} AND status = 'PENDING_SERVE'")
    int markListeningRefunded(@Param("id") long id, @Param("reasonCode") String reasonCode, @Param("reason") String reason,
                              @Param("now") LocalDateTime now);

    @Update("UPDATE service_order SET status = 'PENDING_CONSULT', sub_status = 'PENDING_SERVE', confirmed_at = #{confirmedAt}, "
            + "version = version + 1, updated_at = #{confirmedAt} WHERE id = #{id} AND status = 'PENDING_CONFIRM'")
    int markConfirmed(@Param("id") long id, @Param("confirmedAt") LocalDateTime confirmedAt);

    @Update("UPDATE service_order SET status = 'COMPLETED', completed_at = #{completedAt}, "
            + "version = version + 1, updated_at = #{completedAt} WHERE id = #{id} AND status = 'PENDING_EVALUATE'")
    int markCompleted(@Param("id") long id, @Param("completedAt") LocalDateTime completedAt);

    @Select("SELECT id FROM service_order WHERE type IN ('CONSULT', 'LISTENING') AND status = 'PENDING_EVALUATE' "
            + "AND updated_at <= #{cutoff} ORDER BY id ASC LIMIT #{limit}")
    List<Long> findPendingEvaluateTimeoutIds(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    @Update("UPDATE service_order SET status = 'CANCELED', cancel_reason_code = #{reasonCode}, cancel_reason = #{reason}, "
            + "version = version + 1, updated_at = #{now} WHERE id = #{id} AND status = #{expectedStatus}")
    int markCanceled(@Param("id") long id, @Param("expectedStatus") String expectedStatus,
                     @Param("reasonCode") String reasonCode, @Param("reason") String reason, @Param("now") LocalDateTime now);

    /** M7 结算扫描：已完成、有实付、尚未记结算收入流水的订单（幂等以 wallet_transaction 是否存在为准）。 */
    @Select("SELECT id FROM service_order o WHERE o.status = 'COMPLETED' AND o.paid_amount_cent > 0 "
            + "AND NOT EXISTS (SELECT 1 FROM wallet_transaction t WHERE t.order_id = o.id AND t.biz_type = 'SETTLEMENT_INCOME') "
            + "ORDER BY o.id ASC LIMIT #{limit}")
    List<Long> findSettlementCandidateIds(@Param("limit") int limit);

    /** M7 结算回写订单的咨询师收入（按订单快照佣金比例计算出的整数分）。 */
    @Update("UPDATE service_order SET counselor_income_cent = #{income} WHERE id = #{id}")
    int updateCounselorIncome(@Param("id") long id, @Param("income") long income);

    @Update("UPDATE service_order SET refund_status = #{refundStatus}, updated_at = #{now} WHERE id = #{id}")
    int updateRefundStatus(@Param("id") long id, @Param("refundStatus") String refundStatus, @Param("now") LocalDateTime now);

    @Update("<script>UPDATE service_order SET sub_status = #{subStatus}, updated_at = #{now} WHERE id = #{id}</script>")
    int updateSubStatus(@Param("id") long id, @Param("subStatus") String subStatus, @Param("now") LocalDateTime now);

    @Select("<script>SELECT id FROM service_order WHERE type IN ('CONSULT', 'LISTENING') AND status = 'PENDING_PAY' "
            + "AND pay_expire_at IS NOT NULL AND pay_expire_at &lt;= #{now} ORDER BY id ASC LIMIT #{limit}</script>")
    List<Long> findPayTimeoutIds(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Select("<script>SELECT id FROM service_order WHERE type = 'CONSULT' AND status = 'PENDING_CONFIRM' "
            + "AND paid_at IS NOT NULL AND paid_at &lt;= #{cutoff} ORDER BY id ASC LIMIT #{limit}</script>")
    List<Long> findConfirmTimeoutIds(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    @Select("<script>SELECT " + ORDER_COLS + " FROM service_order WHERE type = 'CONSULT' AND user_id = #{userId} "
            + "<if test=\"status != null\"> AND status = #{status} </if>ORDER BY id DESC LIMIT #{limit}</script>")
    List<OrderRow> listByUser(@Param("userId") long userId, @Param("status") String status, @Param("limit") int limit);

    @Select("<script>SELECT " + ORDER_COLS + " FROM service_order WHERE type = 'CONSULT' AND counselor_id = #{counselorId} "
            + "<if test=\"status != null\"> AND status = #{status} </if>ORDER BY id DESC LIMIT #{limit}</script>")
    List<OrderRow> listByCounselor(@Param("counselorId") long counselorId, @Param("status") String status,
                                   @Param("limit") int limit);

    @Select("SELECT " + ORDER_COLS + " FROM service_order WHERE type = 'LISTENING' AND user_id = #{userId} ORDER BY id DESC LIMIT #{limit}")
    List<OrderRow> listListeningByUser(@Param("userId") long userId, @Param("limit") int limit);

    @Select("SELECT " + ORDER_COLS + " FROM service_order WHERE type = 'LISTENING' AND counselor_id = #{counselorId} ORDER BY id DESC LIMIT #{limit}")
    List<OrderRow> listListeningByCounselor(@Param("counselorId") long counselorId, @Param("limit") int limit);

    // ---------- order_snapshot ----------

    @Insert("INSERT INTO order_snapshot (order_id, product_id, product_name, price_cent, duration_min, modes, service_mode, "
            + "commission_rate_bp, refund_rule, special_rules, appointment_json, sha256, created_at) VALUES (#{orderId}, "
            + "#{productId}, #{productName}, #{priceCent}, #{durationMin}, #{modes}, #{serviceMode}, #{commissionRateBp}, "
            + "#{refundRule}, #{specialRules}, #{appointmentJson}, #{sha256}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertSnapshot(OrderSnapshotRow row);

    @Select("SELECT " + SNAP_COLS + " FROM order_snapshot WHERE order_id = #{orderId}")
    OrderSnapshotRow findSnapshot(long orderId);

    // ---------- order_appointment ----------

    @Insert("INSERT INTO order_appointment (order_id, seq, slot_id, start_at, end_at, status, created_at, updated_at) "
            + "VALUES (#{orderId}, #{seq}, #{slotId}, #{startAt}, #{endAt}, #{status}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAppointment(OrderAppointmentRow row);

    @Select("SELECT " + APPT_COLS + " FROM order_appointment WHERE id = #{id}")
    OrderAppointmentRow findAppointment(long id);

    @Select("SELECT " + APPT_COLS + " FROM order_appointment WHERE order_id = #{orderId} ORDER BY seq ASC, id ASC")
    List<OrderAppointmentRow> listAppointments(long orderId);

    @Select("SELECT COALESCE(MAX(seq), 0) FROM order_appointment WHERE order_id = #{orderId}")
    int maxSeq(long orderId);

    @Update("UPDATE order_appointment SET status = #{to}, updated_at = #{now} WHERE order_id = #{orderId} AND status = #{from}")
    int moveAppointments(@Param("orderId") long orderId, @Param("from") String from, @Param("to") String to,
                         @Param("now") LocalDateTime now);

    @Update("UPDATE order_appointment SET start_at = #{startAt}, end_at = #{endAt}, updated_at = #{now} WHERE id = #{id}")
    int updateAppointmentTime(@Param("id") long id, @Param("startAt") LocalDateTime startAt,
                              @Param("endAt") LocalDateTime endAt, @Param("now") LocalDateTime now);

    // ---------- schedule_slot 占用 / 释放 ----------

    @Update("UPDATE schedule_slot SET status = 'LOCKED', order_id = #{orderId}, appointment_id = #{appointmentId}, "
            + "updated_at = #{now} WHERE id = #{slotId} AND status = 'AVAILABLE'")
    int lockSlot(@Param("slotId") long slotId, @Param("orderId") long orderId,
                 @Param("appointmentId") long appointmentId, @Param("now") LocalDateTime now);

    @Update("UPDATE schedule_slot SET status = 'BOOKED', updated_at = #{now} "
            + "WHERE id = #{slotId} AND status = 'LOCKED' AND order_id = #{orderId}")
    int bookSlot(@Param("slotId") long slotId, @Param("orderId") long orderId, @Param("now") LocalDateTime now);

    @Update("UPDATE schedule_slot SET status = 'BOOKED', order_id = #{orderId}, appointment_id = #{appointmentId}, "
            + "updated_at = #{now} WHERE id = #{slotId} AND status = 'AVAILABLE'")
    int bookAvailableSlot(@Param("slotId") long slotId, @Param("orderId") long orderId,
                          @Param("appointmentId") long appointmentId, @Param("now") LocalDateTime now);

    @Update("UPDATE schedule_slot SET status = 'AVAILABLE', order_id = NULL, appointment_id = NULL, updated_at = #{now} "
            + "WHERE order_id = #{orderId} AND status IN ('LOCKED', 'BOOKED')")
    int releaseSlotsByOrder(@Param("orderId") long orderId, @Param("now") LocalDateTime now);

    // ---------- 订单会话（conversation type=ORDER） ----------

    @Insert("INSERT INTO conversation (type, order_id, user_id, counselor_id, status, read_only, started_at, version, "
            + "created_at, updated_at) VALUES ('ORDER', #{orderId}, #{userId}, #{counselorId}, #{status}, #{readOnly}, "
            + "#{startedAt}, #{version}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrderConversation(ConversationRow row);

    @Select("SELECT " + PresaleMapper.CONV_COLS + " FROM conversation WHERE order_id = #{orderId} AND type = 'ORDER' LIMIT 1")
    ConversationRow findOrderConversation(long orderId);

    @Update("UPDATE conversation SET status = 'ENDED', read_only = 1, ended_at = #{now}, end_reason = #{reason}, "
            + "version = version + 1, updated_at = #{now} WHERE order_id = #{orderId} AND type = 'ORDER' AND read_only = 0")
    int endOrderConversation(@Param("orderId") long orderId, @Param("reason") String reason, @Param("now") LocalDateTime now);

    // ---------- notification ----------

    @Insert("INSERT INTO notification (user_id, user_type, type, title, body, ref_type, ref_id, created_at) "
            + "VALUES (#{userId}, #{userType}, #{type}, #{title}, #{body}, #{refType}, #{refId}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertNotification(NotificationRow row);

    // ---------- state_transition_log ----------

    @Insert("INSERT INTO state_transition_log (entity_type, entity_id, from_state, to_state, actor_id, actor_role, reason, "
            + "created_at) VALUES (#{entityType}, #{entityId}, #{fromState}, #{toState}, #{actorId}, #{actorRole}, "
            + "#{reason}, #{createdAt})")
    int insertTransitionLog(@Param("entityType") String entityType, @Param("entityId") long entityId,
                            @Param("fromState") String fromState, @Param("toState") String toState,
                            @Param("actorId") Long actorId, @Param("actorRole") String actorRole,
                            @Param("reason") String reason, @Param("createdAt") LocalDateTime createdAt);
}