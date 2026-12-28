package com.ruoyi.zhishan.order.mapper;

import com.ruoyi.zhishan.order.PaymentRecordRow;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** payment_record + payment_callback_log Mapper（TK-016 支付参数 / TK-017 支付回调）。 */
@Mapper
public interface PaymentMapper {

    String PAY_COLS = "id, payment_no AS paymentNo, order_id AS orderId, channel, amount_cent AS amountCent, status, "
            + "channel_trade_no AS channelTradeNo, paid_at AS paidAt, idempotency_key AS idempotencyKey, "
            + "created_at AS createdAt, updated_at AS updatedAt";

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE id = #{id}")
    PaymentRecordRow findById(long id);

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE payment_no = #{paymentNo}")
    PaymentRecordRow findByPaymentNo(String paymentNo);

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE idempotency_key = #{key} LIMIT 1")
    PaymentRecordRow findByIdempotencyKey(String key);

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE order_id = #{orderId} AND channel = #{channel} "
            + "AND status = 'PENDING' ORDER BY id ASC LIMIT 1")
    PaymentRecordRow findPendingByOrderAndChannel(@Param("orderId") long orderId, @Param("channel") String channel);

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE order_id = #{orderId} AND status = 'SUCCESS' "
            + "ORDER BY id DESC LIMIT 1")
    PaymentRecordRow findSuccessByOrder(long orderId);

    @Select("SELECT " + PAY_COLS + " FROM payment_record WHERE order_id = #{orderId} ORDER BY id DESC LIMIT 1")
    PaymentRecordRow findLatestByOrder(long orderId);

    @Insert("INSERT INTO payment_record (order_id, channel, amount_cent, status, idempotency_key, created_at, updated_at) "
            + "VALUES (#{orderId}, #{channel}, #{amountCent}, #{status}, #{idempotencyKey}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PaymentRecordRow row);

    @Update("UPDATE payment_record SET payment_no = #{paymentNo}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updatePaymentNo(@Param("id") long id, @Param("paymentNo") String paymentNo, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE payment_record SET status = 'SUCCESS', channel_trade_no = #{channelTradeNo}, paid_at = #{paidAt}, "
            + "updated_at = #{paidAt} WHERE id = #{id} AND status <> 'SUCCESS'")
    int markSuccess(@Param("id") long id, @Param("channelTradeNo") String channelTradeNo, @Param("paidAt") LocalDateTime paidAt);

    @Insert("INSERT INTO payment_callback_log (channel, callback_no, payload, verify_result, process_result, created_at) "
            + "VALUES (#{channel}, #{callbackNo}, #{payload}, #{verifyResult}, #{processResult}, #{createdAt})")
    int insertCallbackLog(@Param("channel") String channel, @Param("callbackNo") String callbackNo,
                          @Param("payload") String payload, @Param("verifyResult") String verifyResult,
                          @Param("processResult") String processResult, @Param("createdAt") LocalDateTime createdAt);

    @Select("SELECT process_result FROM payment_callback_log WHERE channel = #{channel} AND callback_no = #{callbackNo} LIMIT 1")
    String findCallbackResult(@Param("channel") String channel, @Param("callbackNo") String callbackNo);
}