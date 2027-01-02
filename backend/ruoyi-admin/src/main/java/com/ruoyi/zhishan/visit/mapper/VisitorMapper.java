package com.ruoyi.zhishan.visit.mapper;

import com.ruoyi.zhishan.visit.VisitorAggregateRow;
import com.ruoyi.zhishan.visit.VisitorEvaluationRow;
import com.ruoyi.zhishan.visit.VisitorOrderRow;
import com.ruoyi.zhishan.visit.VisitorRecordRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

/**
 * 来访管理只读查询（API-COUNSELOR-16 / TC-095）：
 * 有服务关系口径：service_order.counselor_id = 当前咨询师，且订单已支付（paid_at 非空）或处于支付后的履约状态
 * （PENDING_CONFIRM / PENDING_CONSULT / PENDING_SERVE / SERVING / PENDING_EVALUATE / COMPLETED）。
 * 未支付即取消（PENDING_PAY / 未支付 CANCELED）不形成服务关系，不进入来访列表与主页。
 */
@Mapper
public interface VisitorMapper {
    String RELATION = " AND (o.paid_at IS NOT NULL OR o.status IN ('PENDING_CONFIRM','PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED'))";

    @Select("SELECT o.user_id AS visitorId, COALESCE(u.nickname, '用户') AS nickname, u.avatar, u.gender, u.city, u.age_range AS ageRange, "
            + "COUNT(*) AS totalOrders, "
            + "COALESCE(SUM(CASE WHEN o.type = 'CONSULT' THEN 1 ELSE 0 END), 0) AS consultOrders, "
            + "COALESCE(SUM(CASE WHEN o.type = 'LISTENING' THEN 1 ELSE 0 END), 0) AS listeningOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'SERVING' THEN 1 ELSE 0 END), 0) AS servingOrders, "
            + "COALESCE(SUM(CASE WHEN o.status IN ('PENDING_CONFIRM','PENDING_CONSULT','PENDING_SERVE') THEN 1 ELSE 0 END), 0) AS pendingOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'PENDING_EVALUATE' THEN 1 ELSE 0 END), 0) AS pendingEvaluateOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'CANCELED' THEN 1 ELSE 0 END), 0) AS canceledOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'REFUNDED' OR o.refund_status = 'REFUNDED' THEN 1 ELSE 0 END), 0) AS refundedOrders, "
            + "COALESCE(SUM(o.paid_amount_cent), 0) AS totalPaidCent, "
            + "MAX(CASE WHEN o.status = 'COMPLETED' THEN COALESCE(o.completed_at, o.updated_at) ELSE NULL END) AS lastServiceAt, "
            + "MAX(COALESCE(o.paid_at, o.created_at)) AS lastOrderAt "
            + "FROM service_order o JOIN `user` u ON u.id = o.user_id "
            + "WHERE o.counselor_id = #{counselorId} AND o.user_id IS NOT NULL" + RELATION
            + " GROUP BY o.user_id, u.nickname, u.avatar, u.gender, u.city, u.age_range "
            + "ORDER BY lastOrderAt DESC, o.user_id ASC")
    @Results(id = "visitorAggregate", value = {
            @Result(column = "visitorId", property = "visitorId"),
            @Result(column = "nickname", property = "nickname"),
            @Result(column = "avatar", property = "avatar"),
            @Result(column = "gender", property = "gender"),
            @Result(column = "city", property = "city"),
            @Result(column = "ageRange", property = "ageRange"),
            @Result(column = "totalOrders", property = "totalOrders"),
            @Result(column = "consultOrders", property = "consultOrders"),
            @Result(column = "listeningOrders", property = "listeningOrders"),
            @Result(column = "completedOrders", property = "completedOrders"),
            @Result(column = "servingOrders", property = "servingOrders"),
            @Result(column = "pendingOrders", property = "pendingOrders"),
            @Result(column = "pendingEvaluateOrders", property = "pendingEvaluateOrders"),
            @Result(column = "canceledOrders", property = "canceledOrders"),
            @Result(column = "refundedOrders", property = "refundedOrders"),
            @Result(column = "totalPaidCent", property = "totalPaidCent"),
            @Result(column = "lastServiceAt", property = "lastServiceAt"),
            @Result(column = "lastOrderAt", property = "lastOrderAt")
    })
    List<VisitorAggregateRow> aggregateVisitors(@Param("counselorId") long counselorId);

    @Select("SELECT o.id AS orderId, o.order_no AS orderNo, o.type, o.service_mode AS serviceMode, o.status, "
            + "o.refund_status AS refundStatus, o.paid_amount_cent AS paidAmountCent, o.created_at AS createdAt, "
            + "o.paid_at AS paidAt, o.completed_at AS completedAt, o.updated_at AS updatedAt, "
            + "(SELECT e.rating FROM evaluation e WHERE e.order_id = o.id LIMIT 1) AS evaluationRating "
            + "FROM service_order o "
            + "WHERE o.counselor_id = #{counselorId} AND o.user_id = #{visitorId}" + RELATION
            + " ORDER BY COALESCE(o.paid_at, o.created_at) DESC, o.id DESC LIMIT 50")
    List<VisitorOrderRow> listVisitorOrders(@Param("counselorId") long counselorId, @Param("visitorId") long visitorId);

    @Select("SELECT r.id AS recordId, r.order_id AS orderId, r.submitted_at AS submittedAt "
            + "FROM counseling_record r JOIN service_order o ON o.id = r.order_id "
            + "WHERE r.counselor_id = #{counselorId} AND o.user_id = #{visitorId} AND o.counselor_id = #{counselorId}" + RELATION
            + " ORDER BY r.submitted_at DESC, r.id DESC LIMIT 50")
    List<VisitorRecordRow> listVisitorRecords(@Param("counselorId") long counselorId, @Param("visitorId") long visitorId);

    @Select("SELECT e.id AS evaluationId, e.order_id AS orderId, e.rating, e.tags, e.content, e.anonymous AS anonymousFlag, e.created_at AS createdAt "
            + "FROM evaluation e JOIN service_order o ON o.id = e.order_id "
            + "WHERE e.counselor_id = #{counselorId} AND o.counselor_id = #{counselorId} AND o.user_id = #{visitorId}" + RELATION
            + " ORDER BY e.created_at DESC, e.id DESC LIMIT 50")
    List<VisitorEvaluationRow> listVisitorEvaluations(@Param("counselorId") long counselorId, @Param("visitorId") long visitorId);
}
