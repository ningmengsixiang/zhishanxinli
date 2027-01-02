package com.ruoyi.zhishan.order.mapper;

import com.ruoyi.zhishan.order.RefundOrderRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** refund_order Mapper（TK-017 / TK-020 自动全额退款）。 */
@Mapper
public interface RefundMapper {

    String REFUND_COLS = "id, refund_no AS refundNo, order_id AS orderId, order_type AS orderType, payment_id AS paymentId, "
            + "amount_cent AS amountCent, refund_type AS refundType, responsibility, reason_code AS reasonCode, "
            + "reason_text AS reasonText, status, review_stage AS reviewStage, need_second_review AS needSecondReview, "
            + "first_reviewer_id AS firstReviewerId, second_reviewer_id AS secondReviewerId, "
            + "channel_refund_no AS channelRefundNo, snapshot, idempotency_key AS idempotencyKey, "
            + "created_at AS createdAt, updated_at AS updatedAt";

    @Select("SELECT " + REFUND_COLS + " FROM refund_order WHERE id = #{id}")
    RefundOrderRow findById(long id);

    @Select("SELECT " + REFUND_COLS + " FROM refund_order WHERE idempotency_key = #{key} LIMIT 1")
    RefundOrderRow findByIdempotencyKey(String key);

    @Select("SELECT " + REFUND_COLS + " FROM refund_order WHERE order_id = #{orderId} AND order_type = 'SERVICE' ORDER BY id ASC")
    List<RefundOrderRow> listByOrder(long orderId);

    @Select("SELECT " + REFUND_COLS + " FROM refund_order WHERE order_id = #{orderId} AND order_type = #{orderType} ORDER BY id ASC")
    List<RefundOrderRow> listByOrderAndType(@Param("orderId") long orderId, @Param("orderType") String orderType);

    @Select("<script>SELECT COALESCE(SUM(amount_cent), 0) FROM refund_order WHERE order_id = #{orderId} "
            + "AND order_type = #{orderType} AND status = 'REFUNDED'</script>")
    long sumRefunded(@Param("orderId") long orderId, @Param("orderType") String orderType);

    @Select("SELECT COUNT(*) FROM refund_order WHERE order_id = #{orderId} AND order_type = #{orderType} AND status = 'PENDING_REVIEW'")
    int countPending(@Param("orderId") long orderId, @Param("orderType") String orderType);

    @Update("UPDATE refund_order SET need_second_review = #{needSecondReview}, first_reviewer_id = #{firstReviewerId}, "
            + "review_stage = #{reviewStage}, updated_at = #{now} WHERE id = #{id}")
    int assignReviewer(@Param("id") long id, @Param("needSecondReview") boolean needSecondReview,
                       @Param("firstReviewerId") long firstReviewerId, @Param("reviewStage") String reviewStage,
                       @Param("now") LocalDateTime now);

    @Update("UPDATE refund_order SET status = #{to}, review_stage = #{reviewStage}, "
            + "second_reviewer_id = COALESCE(#{secondReviewerId}, second_reviewer_id), "
            + "channel_refund_no = COALESCE(#{channelRefundNo}, channel_refund_no), updated_at = #{now} "
            + "WHERE id = #{id} AND status = #{from}")
    int moveAdminStatus(@Param("id") long id, @Param("from") String from, @Param("to") String to,
                        @Param("reviewStage") String reviewStage, @Param("secondReviewerId") Long secondReviewerId,
                        @Param("channelRefundNo") String channelRefundNo, @Param("now") LocalDateTime now);

    @Insert("INSERT INTO refund_order (order_id, payment_id, amount_cent, refund_type, responsibility, reason_code, "
            + "reason_text, status, review_stage, need_second_review, snapshot, idempotency_key, created_at, updated_at) "
            + "VALUES (#{orderId}, #{paymentId}, #{amountCent}, #{refundType}, #{responsibility}, #{reasonCode}, "
            + "#{reasonText}, #{status}, #{reviewStage}, #{needSecondReview}, #{snapshot}, #{idempotencyKey}, "
            + "#{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RefundOrderRow row);

    @Update("UPDATE refund_order SET refund_no = #{refundNo}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateRefundNo(@Param("id") long id, @Param("refundNo") String refundNo, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE refund_order SET status = #{to}, channel_refund_no = COALESCE(#{channelRefundNo}, channel_refund_no), "
            + "review_stage = #{reviewStage}, updated_at = #{now} WHERE id = #{id} AND status = #{from}")
    int moveStatus(@Param("id") long id, @Param("from") String from, @Param("to") String to,
                   @Param("channelRefundNo") String channelRefundNo, @Param("reviewStage") String reviewStage,
                   @Param("now") LocalDateTime now);
}