package com.ruoyi.zhishan.safety.mapper;

import com.ruoyi.zhishan.safety.ComplaintTicketRow;
import com.ruoyi.zhishan.safety.ContentSafetyEventRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 内容安全事件 / 用户投诉举报 / 留存清理 Mapper（TK-055；V18 content_safety_event + V15 complaint_ticket）。 */
@Mapper
public interface SafetyMapper {

    String EVENT_COLS = "id, session_id AS sessionId, message_id AS messageId, order_id AS orderId, "
            + "sender_id AS senderId, sender_role AS senderRole, target_user_id AS targetUserId, "
            + "event_type AS eventType, rule_code AS ruleCode, matched_text AS matchedText, action, "
            + "content_excerpt AS contentExcerpt, detail, status, reviewed_by AS reviewedBy, "
            + "reviewed_at AS reviewedAt, created_at AS createdAt";

    @Select("SELECT `value` FROM config_item WHERE config_key = #{configKey}")
    String findConfigValue(@Param("configKey") String configKey);

    @Insert("INSERT INTO content_safety_event (session_id, message_id, order_id, sender_id, sender_role, target_user_id, "
            + "event_type, rule_code, matched_text, action, content_excerpt, detail, status, created_at) "
            + "VALUES (#{sessionId}, #{messageId}, #{orderId}, #{senderId}, #{senderRole}, #{targetUserId}, "
            + "#{eventType}, #{ruleCode}, #{matchedText}, #{action}, #{contentExcerpt}, #{detail}, #{status}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertEvent(ContentSafetyEventRow row);

    @Select("SELECT " + EVENT_COLS + " FROM content_safety_event WHERE id = #{id}")
    ContentSafetyEventRow findEventById(long id);

    @Select("SELECT " + EVENT_COLS + " FROM content_safety_event WHERE session_id = #{sessionId} "
            + "AND event_type = 'CRISIS' ORDER BY id DESC LIMIT 1")
    ContentSafetyEventRow findLatestCrisisEvent(long sessionId);

    @Select("<script>SELECT " + EVENT_COLS + " FROM content_safety_event WHERE 1 = 1 "
            + "<if test='eventType != null'> AND event_type = #{eventType}</if>"
            + "<if test='sessionId != null'> AND session_id = #{sessionId}</if>"
            + " ORDER BY id ASC</script>")
    java.util.List<ContentSafetyEventRow> listEvents(@Param("eventType") String eventType,
                                                     @Param("sessionId") Long sessionId);

    @Insert("INSERT INTO complaint_ticket (ticket_no, user_id, source_type, order_id, session_id, type, title, content, "
            + "attachments, status, sla_first_response_at, sla_resolve_at, created_at, updated_at) "
            + "VALUES (#{ticketNo}, #{userId}, #{sourceType}, #{orderId}, #{sessionId}, #{type}, #{title}, #{content}, "
            + "#{attachments}, #{status}, #{slaFirstResponseAt}, #{slaResolveAt}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertComplaintTicket(ComplaintTicketRow row);

    @Insert("INSERT INTO ticket_event (ticket_id, action, operator_type, operator_id, content, attachments, created_at) "
            + "VALUES (#{ticketId}, 'SUBMIT', 'USER', #{userId}, #{content}, #{attachments}, #{createdAt})")
    int insertTicketEvent(@Param("ticketId") long ticketId, @Param("userId") long userId,
                          @Param("content") String content, @Param("attachments") String attachments,
                          @Param("createdAt") LocalDateTime createdAt);

    @Select("SELECT COUNT(*) FROM complaint_ticket WHERE user_id = #{userId} "
            + "AND source_type IN ('USER_COMPLAINT', 'USER_REPORT') AND created_at >= #{from}")
    int countUserComplaintsSince(@Param("userId") long userId, @Param("from") LocalDateTime from);

    @Select("SELECT COUNT(*) FROM complaint_ticket WHERE id = #{id} AND user_id = #{userId} "
            + "AND session_id = #{sessionId}")
    int countOwnedTicket(@Param("id") long id, @Param("userId") long userId, @Param("sessionId") long sessionId);

    @Delete("DELETE FROM message WHERE created_at < #{cutoff}")
    int deleteMessagesBefore(@Param("cutoff") LocalDateTime cutoff);

    @Delete("DELETE FROM call_record WHERE started_at < #{cutoff}")
    int deleteCallRecordsBefore(@Param("cutoff") LocalDateTime cutoff);

    @Update("UPDATE content_safety_event SET status = #{status}, reviewed_by = #{reviewedBy}, reviewed_at = #{reviewedAt} "
            + "WHERE id = #{id} AND status = 'OPEN'")
    int reviewEvent(@Param("id") long id, @Param("status") String status, @Param("reviewedBy") long reviewedBy,
                    @Param("reviewedAt") LocalDateTime reviewedAt);
}