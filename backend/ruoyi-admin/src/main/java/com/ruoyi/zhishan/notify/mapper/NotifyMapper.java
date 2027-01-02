package com.ruoyi.zhishan.notify.mapper;

import com.ruoyi.zhishan.notify.OutboxEventRow;
import com.ruoyi.zhishan.order.NotificationRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M8 通知中心 Mapper：notification 列表/未读/已读 + outbox_event 事件出口。 */
@Mapper
public interface NotifyMapper {

    String NOTIF_COLS = "id, user_id AS userId, user_type AS userType, type, title, body, "
            + "ref_type AS refType, ref_id AS refId, read_at AS readAt, created_at AS createdAt";

    @Select("SELECT " + NOTIF_COLS + " FROM notification WHERE user_id = #{userId} AND user_type = #{userType} "
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}")
    List<NotificationRow> listByUser(@Param("userId") long userId, @Param("userType") String userType,
                                     @Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND user_type = #{userType}")
    int countByUser(@Param("userId") long userId, @Param("userType") String userType);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND user_type = #{userType} AND read_at IS NULL")
    int countUnread(@Param("userId") long userId, @Param("userType") String userType);

    @Update("<script>UPDATE notification SET read_at = #{now} WHERE user_id = #{userId} AND user_type = #{userType} "
            + "AND read_at IS NULL AND id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int markRead(@Param("userId") long userId, @Param("userType") String userType,
                 @Param("ids") List<Long> ids, @Param("now") LocalDateTime now);

    @Insert("INSERT INTO outbox_event (event_id, event_type, aggregate_type, aggregate_id, payload, status, retry_count, "
            + "next_retry_at, created_at) VALUES (#{eventId}, #{eventType}, #{aggregateType}, #{aggregateId}, #{payload}, "
            + "#{status}, #{retryCount}, #{nextRetryAt}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOutbox(OutboxEventRow row);

    @Select("SELECT id, event_id AS eventId, event_type AS eventType, aggregate_type AS aggregateType, "
            + "aggregate_id AS aggregateId, payload, status, retry_count AS retryCount, "
            + "next_retry_at AS nextRetryAt, created_at AS createdAt FROM outbox_event "
            + "WHERE status = 'PENDING' OR (status = 'FAILED' AND next_retry_at IS NOT NULL AND next_retry_at <= #{now}) "
            + "ORDER BY id ASC LIMIT #{limit}")
    List<OutboxEventRow> findDispatchable(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Update("UPDATE outbox_event SET status = 'SENT', retry_count = #{retryCount}, next_retry_at = NULL WHERE id = #{id}")
    int markOutboxSent(@Param("id") long id, @Param("retryCount") int retryCount);

    @Update("UPDATE outbox_event SET status = 'FAILED', retry_count = #{retryCount}, next_retry_at = #{nextRetryAt} WHERE id = #{id}")
    int markOutboxFailed(@Param("id") long id, @Param("retryCount") int retryCount,
                         @Param("nextRetryAt") LocalDateTime nextRetryAt);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND user_type = #{userType} AND read_at IS NOT NULL")
    int countRead(@Param("userId") long userId, @Param("userType") String userType);
}
