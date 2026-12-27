package com.ruoyi.zhishan.schedule.mapper;

import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import com.ruoyi.zhishan.schedule.SpecialRuleRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** schedule_slot + counselor_special_rule Mapper（TK-014）。 */
@Mapper
public interface ScheduleMapper {

    String SLOT_COLS = "id, counselor_id AS counselorId, date, start_at AS startAt, end_at AS endAt, status, "
            + "order_id AS orderId, appointment_id AS appointmentId, source, created_at AS createdAt, updated_at AS updatedAt";

    String RULE_COLS = "id, counselor_id AS counselorId, rule_type AS ruleType, title, content, enabled, "
            + "min_sessions AS minSessions, sort, created_at AS createdAt, updated_at AS updatedAt";

    @Select("<script>SELECT " + SLOT_COLS + " FROM schedule_slot WHERE counselor_id = #{counselorId} "
            + "AND start_at &gt;= #{from} AND start_at &lt; #{to} "
            + "<if test=\"status != null\"> AND status = #{status} </if>"
            + "ORDER BY start_at ASC, id ASC</script>")
    List<ScheduleSlotRow> listByRange(@Param("counselorId") long counselorId, @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to, @Param("status") String status);

    @Select("SELECT " + SLOT_COLS + " FROM schedule_slot WHERE id = #{id}")
    ScheduleSlotRow findById(long id);

    /** 同咨询师任意状态的重叠时段（start < 新 end 且 end > 新 start）。 */
    @Select("<script>SELECT " + SLOT_COLS + " FROM schedule_slot WHERE counselor_id = #{counselorId} "
            + "AND start_at &lt; #{endAt} AND end_at &gt; #{startAt} ORDER BY start_at ASC</script>")
    List<ScheduleSlotRow> listOverlapping(@Param("counselorId") long counselorId,
                                          @Param("startAt") LocalDateTime startAt, @Param("endAt") LocalDateTime endAt);

    @Insert("INSERT INTO schedule_slot (counselor_id, date, start_at, end_at, status, source, created_at, updated_at) "
            + "VALUES (#{counselorId}, #{date}, #{startAt}, #{endAt}, #{status}, #{source}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ScheduleSlotRow row);

    @Delete("DELETE FROM schedule_slot WHERE id = #{id} AND counselor_id = #{counselorId} AND status = 'AVAILABLE'")
    int deleteAvailable(@Param("id") long id, @Param("counselorId") long counselorId);

    @Delete("DELETE FROM schedule_slot WHERE counselor_id = #{counselorId} AND date = #{date} AND status = 'AVAILABLE'")
    int deleteAvailableByDate(@Param("counselorId") long counselorId, @Param("date") String date);

    @Select("<script>SELECT " + SLOT_COLS + " FROM schedule_slot WHERE counselor_id = #{counselorId} AND status = 'AVAILABLE' "
            + "AND start_at &gt;= #{now} ORDER BY start_at ASC, id ASC LIMIT 1</script>")
    ScheduleSlotRow nextAvailable(@Param("counselorId") long counselorId, @Param("now") LocalDateTime now);

    @Select("<script>SELECT " + SLOT_COLS + " FROM schedule_slot WHERE counselor_id = #{counselorId} AND status = 'AVAILABLE' "
            + "AND start_at &gt;= #{now} ORDER BY start_at ASC, id ASC LIMIT #{limit}</script>")
    List<ScheduleSlotRow> listNextAvailable(@Param("counselorId") long counselorId, @Param("now") LocalDateTime now,
                                            @Param("limit") int limit);

    @Select("SELECT " + RULE_COLS + " FROM counselor_special_rule WHERE counselor_id = #{counselorId} ORDER BY sort ASC, id ASC")
    List<SpecialRuleRow> listRules(long counselorId);

    @Insert("INSERT INTO counselor_special_rule (counselor_id, rule_type, title, content, enabled, min_sessions, sort, "
            + "created_at, updated_at) VALUES (#{counselorId}, #{ruleType}, #{title}, #{content}, #{enabled}, "
            + "#{minSessions}, #{sort}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertRule(SpecialRuleRow row);

    @Delete("DELETE FROM counselor_special_rule WHERE counselor_id = #{counselorId}")
    int deleteRules(long counselorId);
}