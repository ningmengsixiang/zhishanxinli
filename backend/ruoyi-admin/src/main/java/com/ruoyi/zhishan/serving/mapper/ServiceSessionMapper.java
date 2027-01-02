package com.ruoyi.zhishan.serving.mapper;

import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.serving.CallRecordRow;
import com.ruoyi.zhishan.serving.CounselingRecordRow;
import com.ruoyi.zhishan.serving.ExtraTimeRequestRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 在线服务运行时 Mapper（TK-026 ~ TK-030）：call_record / extra_time_request / counseling_record，
 * 以及会话计时、订单转待评价、预约状态迁移（服务开始 / 结束）。
 */
@Mapper
public interface ServiceSessionMapper {

    String CALL_COLS = "id, session_id AS sessionId, order_id AS orderId, initiator_id AS initiatorId, "
            + "call_type AS callType, status, started_at AS startedAt, answered_at AS answeredAt, ended_at AS endedAt, "
            + "duration_sec AS durationSec, billable_sec AS billableSec";

    String EXTRA_COLS = "id, session_id AS sessionId, order_id AS orderId, initiator_id AS initiatorId, minutes, "
            + "amount_cent AS amountCent, status, expires_at AS expiresAt, responded_at AS respondedAt, "
            + "created_at AS createdAt";

    String RECORD_COLS = "id, order_id AS orderId, appointment_id AS appointmentId, counselor_id AS counselorId, "
            + "payload, submitted_at AS submittedAt";

    // ---------- 会话行锁（同订单活跃通话 / 加时串行化） ----------

    @Select("SELECT id FROM conversation WHERE id = #{id} FOR UPDATE")
    Long lockConversation(long id);

    // ---------- conversation 计时 ----------

    @Update("UPDATE conversation SET status = 'SERVING', started_at = #{startedAt}, base_duration_sec = #{baseSec}, "
            + "extra_duration_sec = '0', updated_at = #{now}, version = version + 1 "
            + "WHERE id = #{id} AND status IN ('PENDING', 'OPEN') AND read_only = 0")
    int markServing(@Param("id") long id, @Param("startedAt") LocalDateTime startedAt, @Param("baseSec") String baseSec,
                    @Param("now") LocalDateTime now);

    @Update("UPDATE conversation SET extra_duration_sec = #{extraSec}, updated_at = #{now}, version = version + 1 "
            + "WHERE id = #{id} AND status = 'SERVING' AND read_only = 0")
    int updateExtraDuration(@Param("id") long id, @Param("extraSec") String extraSec, @Param("now") LocalDateTime now);

    @Update("UPDATE conversation SET status = 'ENDED', read_only = 1, ended_at = #{now}, end_reason = #{reason}, "
            + "updated_at = #{now}, version = version + 1 WHERE id = #{id} AND status <> 'ENDED' AND read_only = 0")
    int endConversation(@Param("id") long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Update("UPDATE conversation SET remaining_notified = 1, updated_at = #{now} "
            + "WHERE id = #{id} AND remaining_notified = 0")
    int markRemainingNotified(@Param("id") long id, @Param("now") LocalDateTime now);

    @Select("SELECT " + ImMapper.CONV_COLS + " FROM conversation WHERE type = 'ORDER' AND status = 'SERVING' "
            + "ORDER BY id ASC LIMIT #{limit}")
    List<ImConversationRow> listServing(@Param("limit") int limit);

    // ---------- order_appointment / service_order ----------

    @Select("SELECT id FROM order_appointment WHERE status = 'CONFIRMED' AND start_at <= #{now} "
            + "ORDER BY start_at ASC, id ASC LIMIT #{limit}")
    List<Long> findStartableAppointmentIds(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Select("SELECT id FROM order_appointment WHERE order_id = #{orderId} ORDER BY seq ASC, id ASC")
    List<Long> listAppointmentIdsByOrder(long orderId);

    @Update("UPDATE order_appointment SET status = #{to}, updated_at = #{now} WHERE id = #{id} AND status = #{from}")
    int moveAppointment(@Param("id") long id, @Param("from") String from, @Param("to") String to,
                        @Param("now") LocalDateTime now);

    @Update("UPDATE service_order SET status = 'PENDING_EVALUATE', used_count = COALESCE(used_count, 0) + 1, "
            + "version = version + 1, updated_at = #{now} WHERE id = #{id} AND status = 'PENDING_CONSULT'")
    int markPendingEvaluate(@Param("id") long id, @Param("now") LocalDateTime now);

    @Update("UPDATE service_order SET status = 'PENDING_EVALUATE', used_count = COALESCE(used_count, 0) + 1, "
            + "version = version + 1, updated_at = #{now} WHERE id = #{id} AND status = 'SERVING'")
    int markListeningPendingEvaluate(@Param("id") long id, @Param("now") LocalDateTime now);

    // ---------- call_record ----------

    @Insert("INSERT INTO call_record (session_id, order_id, initiator_id, call_type, status, started_at) "
            + "VALUES (#{sessionId}, #{orderId}, #{initiatorId}, #{callType}, #{status}, #{startedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertCall(CallRecordRow row);

    @Select("SELECT " + CALL_COLS + " FROM call_record WHERE id = #{id}")
    CallRecordRow findCall(long id);

    @Select("SELECT " + CALL_COLS + " FROM call_record WHERE order_id = #{orderId} "
            + "AND status IN ('RINGING', 'ACCEPTED') ORDER BY id DESC LIMIT 1")
    CallRecordRow findActiveCallByOrder(long orderId);

    @Select("<script>SELECT " + CALL_COLS + " FROM call_record WHERE session_id = #{sessionId}"
            + "<if test=\"beforeId != null\"> AND id &lt; #{beforeId}</if>"
            + " ORDER BY id DESC LIMIT #{limit}</script>")
    List<CallRecordRow> listCalls(@Param("sessionId") long sessionId, @Param("beforeId") Long beforeId,
                                  @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM call_record WHERE session_id = #{sessionId}")
    int countCalls(long sessionId);

    @Update("UPDATE call_record SET status = #{to}, answered_at = #{answeredAt}, ended_at = #{endedAt}, "
            + "duration_sec = #{durationSec}, billable_sec = #{billableSec} WHERE id = #{id} AND status = #{from}")
    int moveCall(@Param("id") long id, @Param("from") String from, @Param("to") String to,
                 @Param("answeredAt") LocalDateTime answeredAt, @Param("endedAt") LocalDateTime endedAt,
                 @Param("durationSec") String durationSec, @Param("billableSec") String billableSec);

    @Select("SELECT " + CALL_COLS + " FROM call_record WHERE status = 'RINGING' AND started_at <= #{cutoff} "
            + "ORDER BY id ASC LIMIT #{limit}")
    List<CallRecordRow> findRingTimeouts(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    // ---------- extra_time_request ----------

    @Insert("INSERT INTO extra_time_request (session_id, order_id, initiator_id, minutes, amount_cent, status, "
            + "expires_at, created_at) VALUES (#{sessionId}, #{orderId}, #{initiatorId}, #{minutes}, #{amountCent}, "
            + "#{status}, #{expiresAt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertExtra(ExtraTimeRequestRow row);

    @Select("SELECT " + EXTRA_COLS + " FROM extra_time_request WHERE id = #{id}")
    ExtraTimeRequestRow findExtra(long id);

    @Select("SELECT " + EXTRA_COLS + " FROM extra_time_request WHERE session_id = #{sessionId} AND status = 'PENDING' "
            + "ORDER BY id DESC LIMIT 1")
    ExtraTimeRequestRow findPendingExtra(long sessionId);

    @Update("UPDATE extra_time_request SET status = #{to}, responded_at = #{respondedAt} WHERE id = #{id} AND status = #{from}")
    int moveExtra(@Param("id") long id, @Param("from") String from, @Param("to") String to,
                  @Param("respondedAt") LocalDateTime respondedAt);

    @Update("UPDATE extra_time_request SET status = 'CANCELED' WHERE session_id = #{sessionId} AND status = 'PENDING'")
    int cancelPendingExtras(long sessionId);

    @Select("SELECT " + EXTRA_COLS + " FROM extra_time_request WHERE status = 'PENDING' AND expires_at <= #{now} "
            + "ORDER BY id ASC LIMIT #{limit}")
    List<ExtraTimeRequestRow> findExpiredExtras(@Param("now") LocalDateTime now, @Param("limit") int limit);

    // ---------- counseling_record ----------

    @Insert("INSERT INTO counseling_record (order_id, appointment_id, counselor_id, payload, submitted_at) "
            + "VALUES (#{orderId}, #{appointmentId}, #{counselorId}, #{payload}, #{submittedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRecord(CounselingRecordRow row);

    @Select("SELECT " + RECORD_COLS + " FROM counseling_record WHERE order_id = #{orderId} ORDER BY id DESC")
    List<CounselingRecordRow> listRecordsByOrder(long orderId);

    @Select("SELECT " + RECORD_COLS + " FROM counseling_record WHERE order_id = #{orderId} AND appointment_id = #{appointmentId} "
            + "ORDER BY id DESC LIMIT 1")
    CounselingRecordRow findRecordByAppointment(@Param("orderId") long orderId, @Param("appointmentId") long appointmentId);
}