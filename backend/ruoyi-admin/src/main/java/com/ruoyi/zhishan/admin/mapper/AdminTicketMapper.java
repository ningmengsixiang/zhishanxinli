package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminAccessRequestRow;
import com.ruoyi.zhishan.admin.AdminTicketRow;
import com.ruoyi.zhishan.admin.TicketEventRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M11-TK047 工单与会话调阅持久化（API-ADMIN-20~23；V15 表）。 */
@Mapper
public interface AdminTicketMapper {

    String TICKET_COLS = "t.id AS id, t.ticket_no AS ticketNo, t.user_id AS userId, u.nickname AS userNickname, "
            + "t.source_type AS sourceType, t.order_id AS orderId, t.session_id AS sessionId, t.type, t.title, "
            + "t.content, t.attachments, t.status, t.handler_admin_id AS handlerAdminId, a.display_name AS handlerName, "
            + "t.conclusion, t.reply_text AS replyText, t.replied_at AS repliedAt, "
            + "t.sla_first_response_at AS slaFirstResponseAt, t.sla_resolve_at AS slaResolveAt, "
            + "t.first_responded_at AS firstRespondedAt, t.resolved_at AS resolvedAt, t.closed_at AS closedAt, "
            + "t.created_at AS createdAt, t.updated_at AS updatedAt "
            + "FROM complaint_ticket t LEFT JOIN `user` u ON u.id = t.user_id "
            + "LEFT JOIN admin_user a ON a.id = t.handler_admin_id ";

    // ------------------------------------------------------------ 工单

    @Select("<script>SELECT " + TICKET_COLS + "WHERE 1 = 1 "
            + "<if test='status != null'> AND t.status = #{status}</if>"
            + "<if test='type != null'> AND t.type = #{type}</if>"
            + "<if test='sourceType != null'> AND t.source_type = #{sourceType}</if>"
            + "<if test='orderId != null'> AND t.order_id = #{orderId}</if>"
            + " ORDER BY t.created_at DESC, t.id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<AdminTicketRow> listTickets(@Param("status") String status, @Param("type") String type,
                                     @Param("sourceType") String sourceType, @Param("orderId") Long orderId,
                                     @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM complaint_ticket t WHERE 1 = 1 "
            + "<if test='status != null'> AND t.status = #{status}</if>"
            + "<if test='type != null'> AND t.type = #{type}</if>"
            + "<if test='sourceType != null'> AND t.source_type = #{sourceType}</if>"
            + "<if test='orderId != null'> AND t.order_id = #{orderId}</if></script>")
    int countTickets(@Param("status") String status, @Param("type") String type,
                     @Param("sourceType") String sourceType, @Param("orderId") Long orderId);

    @Select("SELECT " + TICKET_COLS + "WHERE t.id = #{id}")
    AdminTicketRow findTicketById(long id);

    @Select("SELECT " + TICKET_COLS + "WHERE t.ticket_no = #{ticketNo} LIMIT 1")
    AdminTicketRow findTicketByNo(String ticketNo);

    @Select("SELECT e.id AS id, e.ticket_id AS ticketId, e.action, e.operator_type AS operatorType, "
            + "e.operator_id AS operatorId, COALESCE(a.display_name, u.nickname, '') AS operatorName, "
            + "e.content, e.attachments, e.created_at AS createdAt FROM ticket_event e "
            + "LEFT JOIN admin_user a ON e.operator_type = 'ADMIN' AND a.id = e.operator_id "
            + "LEFT JOIN `user` u ON e.operator_type = 'USER' AND u.id = e.operator_id "
            + "WHERE e.ticket_id = #{ticketId} ORDER BY e.created_at ASC, e.id ASC")
    List<TicketEventRow> listTicketEvents(long ticketId);

    @Insert("INSERT INTO ticket_event (ticket_id, action, operator_type, operator_id, content, attachments, created_at) "
            + "VALUES (#{ticketId}, #{action}, #{operatorType}, #{operatorId}, #{content}, #{attachments}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertTicketEvent(TicketEventRow row);

    @Update("UPDATE complaint_ticket SET status = 'PROCESSING', handler_admin_id = COALESCE(handler_admin_id, #{adminId}), "
            + "first_responded_at = COALESCE(first_responded_at, #{now}), updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'OPEN'")
    int acceptTicket(@Param("id") long id, @Param("adminId") long adminId, @Param("now") LocalDateTime now);

    @Update("UPDATE complaint_ticket SET status = 'RESOLVED', handler_admin_id = COALESCE(handler_admin_id, #{adminId}), "
            + "first_responded_at = COALESCE(first_responded_at, #{now}), conclusion = #{conclusion}, "
            + "reply_text = COALESCE(#{reply}, reply_text), replied_at = CASE WHEN #{reply} IS NOT NULL THEN #{now} ELSE replied_at END, "
            + "resolved_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = 'PROCESSING'")
    int resolveTicket(@Param("id") long id, @Param("adminId") long adminId, @Param("conclusion") String conclusion,
                      @Param("reply") String reply, @Param("now") LocalDateTime now);

    @Update("UPDATE complaint_ticket SET status = 'REJECTED', handler_admin_id = COALESCE(handler_admin_id, #{adminId}), "
            + "first_responded_at = COALESCE(first_responded_at, #{now}), conclusion = #{conclusion}, "
            + "reply_text = COALESCE(#{reply}, reply_text), replied_at = CASE WHEN #{reply} IS NOT NULL THEN #{now} ELSE replied_at END, "
            + "resolved_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = 'PROCESSING'")
    int rejectTicket(@Param("id") long id, @Param("adminId") long adminId, @Param("conclusion") String conclusion,
                     @Param("reply") String reply, @Param("now") LocalDateTime now);

    @Update("UPDATE complaint_ticket SET status = 'CLOSED', handler_admin_id = COALESCE(handler_admin_id, #{adminId}), "
            + "first_responded_at = COALESCE(first_responded_at, #{now}), "
            + "reply_text = COALESCE(#{reply}, reply_text), replied_at = CASE WHEN #{reply} IS NOT NULL THEN #{now} ELSE replied_at END, "
            + "closed_at = #{now}, updated_at = #{now} WHERE id = #{id} AND status = #{fromStatus}")
    int closeTicket(@Param("id") long id, @Param("fromStatus") String fromStatus, @Param("adminId") long adminId,
                    @Param("reply") String reply, @Param("now") LocalDateTime now);

    @Update("UPDATE complaint_ticket SET handler_admin_id = COALESCE(handler_admin_id, #{adminId}), "
            + "first_responded_at = COALESCE(first_responded_at, #{now}), reply_text = #{reply}, replied_at = #{now}, "
            + "updated_at = #{now} WHERE id = #{id} AND status != 'CLOSED'")
    int replyTicket(@Param("id") long id, @Param("adminId") long adminId, @Param("reply") String reply,
                    @Param("now") LocalDateTime now);

    // ------------------------------------------------------------ 会话调阅申请 / 日志

    @Select("SELECT COUNT(*) FROM service_order WHERE id = #{id}")
    int countServiceOrder(long id);

    @Select("SELECT id FROM conversation WHERE order_id = #{orderId} AND type = 'ORDER' LIMIT 1")
    Long findOrderConversationId(long orderId);

    @Select("SELECT order_id FROM conversation WHERE id = #{sessionId}")
    Long findConversationOrderId(long sessionId);

    @Select("SELECT COUNT(*) FROM conversation_access_request WHERE ticket_id = #{ticketId} AND order_id = #{orderId} "
            + "AND status = 'REQUESTED'")
    int countPendingAccess(@Param("ticketId") long ticketId, @Param("orderId") long orderId);

    String ACCESS_COLS = "r.id AS id, r.request_no AS requestNo, r.ticket_id AS ticketId, t.ticket_no AS ticketNo, "
            + "r.order_id AS orderId, r.session_id AS sessionId, r.applicant_id AS applicantId, "
            + "COALESCE(au.display_name, '') AS applicantName, r.reason, r.scope, r.time_range AS timeRange, r.status, "
            + "r.approver_id AS approverId, COALESCE(pu.display_name, '') AS approverName, r.review_note AS reviewNote, "
            + "r.approved_at AS approvedAt, r.expires_at AS expiresAt, r.created_at AS createdAt, r.updated_at AS updatedAt "
            + "FROM conversation_access_request r LEFT JOIN complaint_ticket t ON t.id = r.ticket_id "
            + "LEFT JOIN admin_user au ON au.id = r.applicant_id LEFT JOIN admin_user pu ON pu.id = r.approver_id ";

    @Select("SELECT " + ACCESS_COLS + "WHERE r.id = #{id}")
    AdminAccessRequestRow findAccessById(long id);

    @Select("SELECT " + ACCESS_COLS + "WHERE r.request_no = #{requestNo} LIMIT 1")
    AdminAccessRequestRow findAccessByNo(String requestNo);

    @Insert("INSERT INTO conversation_access_request (request_no, ticket_id, order_id, session_id, applicant_id, reason, "
            + "scope, time_range, status, created_at, updated_at) VALUES (#{requestNo}, #{ticketId}, #{orderId}, "
            + "#{sessionId}, #{applicantId}, #{reason}, #{scope}, #{timeRange}, #{status}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAccessRequest(AdminAccessRequestRow row);

    @Update("UPDATE conversation_access_request SET request_no = #{requestNo}, updated_at = #{now} WHERE id = #{id}")
    int updateAccessRequestNo(@Param("id") long id, @Param("requestNo") String requestNo, @Param("now") LocalDateTime now);

    @Update("UPDATE conversation_access_request SET status = 'APPROVED', approver_id = #{approverId}, "
            + "review_note = #{note}, approved_at = #{now}, expires_at = #{expiresAt}, updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'REQUESTED'")
    int approveAccessRequest(@Param("id") long id, @Param("approverId") long approverId, @Param("note") String note,
                             @Param("expiresAt") LocalDateTime expiresAt, @Param("now") LocalDateTime now);

    @Update("UPDATE conversation_access_request SET status = 'REJECTED', approver_id = #{approverId}, "
            + "review_note = #{note}, updated_at = #{now} WHERE id = #{id} AND status = 'REQUESTED'")
    int rejectAccessRequest(@Param("id") long id, @Param("approverId") long approverId, @Param("note") String note,
                            @Param("now") LocalDateTime now);

    @Update("UPDATE conversation_access_request SET status = 'EXPIRED', updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'APPROVED' AND expires_at IS NOT NULL AND expires_at <= #{now}")
    int markAccessExpired(@Param("id") long id, @Param("now") LocalDateTime now);

    @Insert("INSERT INTO conversation_access_log (request_id, admin_id, session_id, action, viewed_seq_from, "
            + "viewed_seq_to, ip, ua, created_at) VALUES (#{requestId}, #{adminId}, #{sessionId}, #{action}, "
            + "#{seqFrom}, #{seqTo}, #{ip}, #{ua}, #{now})")
    int insertAccessLog(@Param("requestId") long requestId, @Param("adminId") long adminId,
                        @Param("sessionId") long sessionId, @Param("action") String action,
                        @Param("seqFrom") Integer seqFrom, @Param("seqTo") Integer seqTo,
                        @Param("ip") String ip, @Param("ua") String ua, @Param("now") LocalDateTime now);

    // ------------------------------------------------------------ 会话消息

    @Select("<script>SELECT id, session_id AS sessionId, seq, sender_id AS senderId, sender_role AS senderRole, type, "
            + "content, client_msg_id AS clientMsgId, created_at AS createdAt, recalled_at AS recalledAt, "
            + "risk_flag AS riskFlag FROM message WHERE session_id = #{sessionId}"
            + "<if test='since != null'> AND created_at &gt;= #{since}</if>"
            + " ORDER BY seq ASC, id ASC LIMIT 501</script>")
    List<ImMessageRow> listMessagesForAccess(@Param("sessionId") long sessionId, @Param("since") LocalDateTime since);
}