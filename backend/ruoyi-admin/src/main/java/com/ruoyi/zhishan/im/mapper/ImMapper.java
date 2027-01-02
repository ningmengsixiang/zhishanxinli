package com.ruoyi.zhishan.im.mapper;

import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.ImMessageRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** IM 会话 / 消息 / 已读位点 Mapper（TK-022 ~ TK-025；conversation / message / message_read）。 */
@Mapper
public interface ImMapper {

    String CONV_COLS = "id, type, order_id AS orderId, user_id AS userId, counselor_id AS counselorId, status, "
            + "read_only AS readOnly, started_at AS startedAt, ended_at AS endedAt, end_reason AS endReason, "
            + "base_duration_sec AS baseDurationSec, extra_duration_sec AS extraDurationSec, remaining_notified AS remainingNotified, version, "
            + "created_at AS createdAt, updated_at AS updatedAt";

    String MSG_COLS = "id, session_id AS sessionId, seq, sender_id AS senderId, sender_role AS senderRole, type, "
            + "content, client_msg_id AS clientMsgId, created_at AS createdAt, recalled_at AS recalledAt, "
            + "risk_flag AS riskFlag";

    // ---------- conversation ----------

    @Select("SELECT " + CONV_COLS + " FROM conversation WHERE id = #{id}")
    ImConversationRow findConversation(long id);
    /** 行锁会话：同会话并发发消息串行化（先锁 conversation 再取 MAX(seq)，避免 seq 冲突/死锁，PRD 8.4）。 */
    @Select("SELECT " + CONV_COLS + " FROM conversation WHERE id = #{id} FOR UPDATE")
    ImConversationRow lockConversation(long id);

    @Select("SELECT " + CONV_COLS + " FROM conversation WHERE order_id = #{orderId} AND type = 'ORDER' LIMIT 1")
    ImConversationRow findOrderConversation(long orderId);

    /** 倾听接单成功直接创建服务中的订单会话（status=SERVING、started_at、base_duration_sec，开始计时）。 */
    @Insert("INSERT INTO conversation (type, order_id, user_id, counselor_id, status, read_only, started_at, "
            + "base_duration_sec, extra_duration_sec, remaining_notified, version, created_at, updated_at) "
            + "VALUES ('ORDER', #{orderId}, #{userId}, #{counselorId}, 'SERVING', 0, #{startedAt}, "
            + "#{baseDurationSec}, #{extraDurationSec}, 0, 0, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertServingOrderConversation(ImConversationRow row);

    @Select("<script>SELECT " + CONV_COLS + " FROM conversation WHERE (user_id = #{userId}"
            + "<if test=\"counselorId != null\"> OR counselor_id = #{counselorId}</if>)"
            + "<if test=\"type != null\"> AND type = #{type}</if>"
            + " ORDER BY updated_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<ImConversationRow> listForParticipant(@Param("userId") long userId, @Param("counselorId") Long counselorId,
                                               @Param("type") String type, @Param("offset") int offset,
                                               @Param("limit") int limit);

    @Select("<script>SELECT COUNT(*) FROM conversation WHERE (user_id = #{userId}"
            + "<if test=\"counselorId != null\"> OR counselor_id = #{counselorId}</if>)"
            + "<if test=\"type != null\"> AND type = #{type}</if></script>")
    int countForParticipant(@Param("userId") long userId, @Param("counselorId") Long counselorId,
                            @Param("type") String type);

    @Update("UPDATE conversation SET updated_at = #{now} WHERE id = #{id}")
    int touchConversation(@Param("id") long id, @Param("now") LocalDateTime now);

    // ---------- message ----------

    @Select("SELECT " + MSG_COLS + " FROM message WHERE id = #{id}")
    ImMessageRow findMessage(long id);

    @Select("SELECT " + MSG_COLS + " FROM message WHERE session_id = #{sessionId} AND client_msg_id = #{clientMsgId} LIMIT 1")
    ImMessageRow findByClientMsgId(@Param("sessionId") long sessionId, @Param("clientMsgId") String clientMsgId);

    @Select("SELECT COALESCE(MAX(seq), 0) FROM message WHERE session_id = #{sessionId}")
    int maxSeq(long sessionId);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId}")
    int countMessages(long sessionId);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId} AND sender_role = #{role}")
    int countBySenderRole(@Param("sessionId") long sessionId, @Param("role") String role);

    @Insert("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, client_msg_id, created_at, risk_flag) "
            + "VALUES (#{sessionId}, #{seq}, #{senderId}, #{senderRole}, #{type}, #{content}, #{clientMsgId}, #{createdAt}, #{riskFlag})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMessage(ImMessageRow row);

    @Select("SELECT " + MSG_COLS + " FROM message WHERE session_id = #{sessionId} ORDER BY seq DESC LIMIT #{limit}")
    List<ImMessageRow> listLatest(@Param("sessionId") long sessionId, @Param("limit") int limit);

    @Select("SELECT " + MSG_COLS + " FROM message WHERE session_id = #{sessionId} AND seq < #{beforeSeq} "
            + "ORDER BY seq DESC LIMIT #{limit}")
    List<ImMessageRow> listBefore(@Param("sessionId") long sessionId, @Param("beforeSeq") int beforeSeq,
                                  @Param("limit") int limit);

    @Select("SELECT " + MSG_COLS + " FROM message WHERE session_id = #{sessionId} AND seq > #{afterSeq} "
            + "ORDER BY seq ASC LIMIT #{limit}")
    List<ImMessageRow> listAfter(@Param("sessionId") long sessionId, @Param("afterSeq") int afterSeq,
                                 @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId} AND seq < #{beforeSeq}")
    int countBefore(@Param("sessionId") long sessionId, @Param("beforeSeq") int beforeSeq);

    @Select("SELECT " + MSG_COLS + " FROM message WHERE session_id = #{sessionId} ORDER BY seq DESC LIMIT 1")
    ImMessageRow lastMessage(long sessionId);

    /** 售前私聊用户侧每日 TEXT 条数（每日每会话上限，默认 20；DCF-005）。 */
    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId} AND sender_id = #{senderId} "
            + "AND sender_role = 'USER' AND type = 'TEXT' AND created_at >= #{from}")
    int countUserTextSince(@Param("sessionId") long sessionId, @Param("senderId") long senderId,
                           @Param("from") LocalDateTime from);

    @Update("UPDATE message SET recalled_at = #{now} WHERE id = #{id} AND recalled_at IS NULL")
    int markRecalled(@Param("id") long id, @Param("now") LocalDateTime now);

    /** 撤回审计（沿用 state_transition_log：entity_type='MESSAGE'，SENT → RECALLED）。 */
    @Insert("INSERT INTO state_transition_log (entity_type, entity_id, from_state, to_state, actor_id, actor_role, reason, created_at) "
            + "VALUES ('MESSAGE', #{messageId}, 'SENT', 'RECALLED', #{actorId}, #{actorRole}, 'RECALL', #{now})")
    int logRecall(@Param("messageId") long messageId, @Param("actorId") long actorId,
                  @Param("actorRole") String actorRole, @Param("now") LocalDateTime now);

    // ---------- message_read ----------

    @Select("SELECT last_read_seq FROM message_read WHERE session_id = #{sessionId} AND user_id = #{userId}")
    Integer findLastReadSeq(@Param("sessionId") long sessionId, @Param("userId") long userId);

    @Insert("INSERT INTO message_read (session_id, user_id, last_read_seq, updated_at) "
            + "VALUES (#{sessionId}, #{userId}, #{lastReadSeq}, #{now}) "
            + "ON DUPLICATE KEY UPDATE last_read_seq = GREATEST(last_read_seq, VALUES(last_read_seq)), updated_at = VALUES(updated_at)")
    int upsertRead(@Param("sessionId") long sessionId, @Param("userId") long userId,
                   @Param("lastReadSeq") int lastReadSeq, @Param("now") LocalDateTime now);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId} AND seq > #{lastReadSeq} "
            + "AND (sender_id IS NULL OR sender_id <> #{userId})")
    int countUnread(@Param("sessionId") long sessionId, @Param("lastReadSeq") int lastReadSeq,
                    @Param("userId") long userId);
}