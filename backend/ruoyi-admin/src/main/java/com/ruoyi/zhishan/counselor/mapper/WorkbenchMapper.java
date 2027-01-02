package com.ruoyi.zhishan.counselor.mapper;

import java.time.Instant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 工作台聚合查询（S3 / TK-010；API-COUNSELOR-06 待办计数与今日预计收益）。 */
@Mapper
public interface WorkbenchMapper {

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'CONSULT' "
            + "AND status = 'PENDING_PAY'")
    int countConsultPendingPay(long counselorId);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'CONSULT' "
            + "AND status IN ('PENDING_CONFIRM', 'PENDING_CONSULT')")
    int countConsultPending(long counselorId);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'CONSULT' "
            + "AND status = 'PENDING_EVALUATE'")
    int countConsultPendingEvaluate(long counselorId);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'CONSULT'")
    int countConsultAll(long counselorId);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'LISTENING'")
    int countListeningAll(long counselorId);

    @Select("SELECT COALESCE(SUM(counselor_income_cent), 0) FROM service_order WHERE counselor_id = #{counselorId} "
            + "AND type = 'CONSULT' AND paid_at >= #{start} AND paid_at < #{end} "
            + "AND status NOT IN ('CANCELED', 'REFUNDED')")
    long sumTodayIncomeCent(@Param("counselorId") long counselorId, @Param("start") Instant start,
                            @Param("end") Instant end);

    @Select("SELECT COUNT(*) FROM service_order WHERE counselor_id = #{counselorId} AND type = 'CONSULT' "
            + "AND paid_at >= #{start} AND paid_at < #{end} AND status NOT IN ('CANCELED', 'REFUNDED')")
    int countTodayConsult(@Param("counselorId") long counselorId, @Param("start") Instant start,
                          @Param("end") Instant end);
}