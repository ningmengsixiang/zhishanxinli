package com.ruoyi.zhishan.presale.mapper;

import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.presale.MessageRow;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** conversation / message Mapper（TK-015 售前私聊）。 */
@Mapper
public interface PresaleMapper {

    String CONV_COLS = "id, type, order_id AS orderId, user_id AS userId, counselor_id AS counselorId, status, "
            + "read_only AS readOnly, started_at AS startedAt, ended_at AS endedAt, end_reason AS endReason, "
            + "version, created_at AS createdAt, updated_at AS updatedAt";

    @Select("SELECT " + CONV_COLS + " FROM conversation WHERE type = 'PRESALE' AND user_id = #{userId} "
            + "AND counselor_id = #{counselorId} ORDER BY id DESC LIMIT 1")
    ConversationRow findPresale(@Param("userId") long userId, @Param("counselorId") long counselorId);

    @Select("SELECT " + CONV_COLS + " FROM conversation WHERE id = #{id}")
    ConversationRow findConversation(long id);

    @Insert("INSERT INTO conversation (type, user_id, counselor_id, status, read_only, started_at, version, created_at, updated_at) "
            + "VALUES (#{type}, #{userId}, #{counselorId}, #{status}, #{readOnly}, #{startedAt}, #{version}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertConversation(ConversationRow row);

    @Select("SELECT COALESCE(MAX(seq), 0) FROM message WHERE session_id = #{sessionId}")
    int maxSeq(long sessionId);

    @Select("SELECT COUNT(*) FROM message WHERE session_id = #{sessionId} AND sender_id = #{senderId} "
            + "AND sender_role = 'USER' AND type = 'TEXT' AND created_at >= #{from}")
    int countUserMessagesSince(@Param("sessionId") long sessionId, @Param("senderId") long senderId,
                               @Param("from") LocalDateTime from);

    @Insert("INSERT INTO message (session_id, seq, sender_id, sender_role, type, content, created_at) "
            + "VALUES (#{sessionId}, #{seq}, #{senderId}, #{senderRole}, #{type}, #{content}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMessage(MessageRow row);
}