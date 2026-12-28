package com.ruoyi.zhishan.feedback.mapper;

import com.ruoyi.zhishan.feedback.FeedbackEventRow;
import com.ruoyi.zhishan.feedback.FeedbackTicketRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** M11-TK056 意见反馈 / 投诉建议持久化（V19 complaint_ticket 联系人字段 + V15 ticket_event）。 */
@Mapper
public interface FeedbackMapper {

    String TICKET_COLS = "id, ticket_no AS ticketNo, user_id AS userId, source_type AS sourceType, type, title, content, "
            + "attachments, contact_name AS contactName, contact_contact AS contactContact, status, conclusion, "
            + "reply_text AS replyText, replied_at AS repliedAt, sla_first_response_at AS slaFirstResponseAt, "
            + "sla_resolve_at AS slaResolveAt, first_responded_at AS firstRespondedAt, resolved_at AS resolvedAt, "
            + "closed_at AS closedAt, created_at AS createdAt, updated_at AS updatedAt ";
    String FEEDBACK_SOURCES = "('USER_FEEDBACK', 'USER_SUGGESTION')";

    @Insert("INSERT INTO complaint_ticket (ticket_no, user_id, source_type, order_id, session_id, type, title, content, "
            + "attachments, contact_name, contact_contact, status, sla_first_response_at, sla_resolve_at, created_at, updated_at) "
            + "VALUES (#{ticketNo}, #{userId}, #{sourceType}, NULL, NULL, #{type}, #{title}, #{content}, "
            + "#{attachments}, #{contactName}, #{contactContact}, #{status}, #{slaFirstResponseAt}, #{slaResolveAt}, "
            + "#{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertFeedbackTicket(FeedbackTicketRow row);

    @Insert("INSERT INTO ticket_event (ticket_id, action, operator_type, operator_id, content, attachments, created_at) "
            + "VALUES (#{ticketId}, 'SUBMIT', 'USER', #{userId}, #{content}, #{attachments}, #{createdAt})")
    int insertSubmitEvent(@Param("ticketId") long ticketId, @Param("userId") long userId,
                          @Param("content") String content, @Param("attachments") String attachments,
                          @Param("createdAt") LocalDateTime createdAt);

    @Select("SELECT " + TICKET_COLS + "FROM complaint_ticket WHERE id = #{id} AND user_id = #{userId} "
            + "AND source_type IN " + FEEDBACK_SOURCES)
    FeedbackTicketRow findOwned(@Param("id") long id, @Param("userId") long userId);

    @Select("SELECT " + TICKET_COLS + "FROM complaint_ticket WHERE user_id = #{userId} "
            + "AND source_type IN " + FEEDBACK_SOURCES + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<FeedbackTicketRow> listByUser(@Param("userId") long userId, @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM complaint_ticket WHERE user_id = #{userId} AND source_type IN " + FEEDBACK_SOURCES)
    int countByUser(@Param("userId") long userId);

    @Select("SELECT e.id AS id, e.ticket_id AS ticketId, e.action, e.operator_type AS operatorType, "
            + "COALESCE(a.display_name, u.nickname, '') AS operatorName, e.content, e.attachments, "
            + "e.created_at AS createdAt FROM ticket_event e "
            + "LEFT JOIN admin_user a ON e.operator_type = 'ADMIN' AND a.id = e.operator_id "
            + "LEFT JOIN `user` u ON e.operator_type = 'USER' AND u.id = e.operator_id "
            + "WHERE e.ticket_id = #{ticketId} ORDER BY e.created_at ASC, e.id ASC")
    List<FeedbackEventRow> listEvents(long ticketId);

    @Select("SELECT nickname FROM `user` WHERE id = #{userId}")
    String findUserNickname(long userId);
}