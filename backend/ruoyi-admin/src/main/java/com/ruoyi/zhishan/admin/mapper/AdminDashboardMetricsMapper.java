package com.ruoyi.zhishan.admin.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * M11-TK050 运营数据看板聚合（API-ADMIN-03 扩展 / TC-ADMIN-13）：
 * 时间范围 + 业务类型 + 服务方式 + 支付渠道（WECHAT/ALIPAY）筛选；
 * 经营概览指标口径 + 五类专项看板（订单/咨询师/倾听/评价与投诉/财务）+ 对账差异。
 * 全部只读聚合；统计区间为 Asia/Shanghai 左闭右开；金额单位分，比率 0..1。
 */
@Mapper
public interface AdminDashboardMetricsMapper {

    String ORDER_FILTERS = "<if test='bizType != null'> AND o.type = #{bizType}</if>"
            + "<if test='serviceMode != null'> AND o.service_mode = #{serviceMode}</if>"
            + "<if test='channel != null'> AND o.pay_channel = #{channel}</if>";

    String PAID_STATUS = "('PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED','REFUNDED')";
    String COMMISSION_STATUS = "('PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED')";

    // ---------- 订单概览（下单口径：created_at 落在区间） ----------

    @Select("<script>SELECT COUNT(*) AS totalOrders, COALESCE(SUM(o.total_amount_cent), 0) AS gmvCent, "
            + "COALESCE(SUM(CASE WHEN o.status = 'CANCELED' THEN 1 ELSE 0 END), 0) AS canceledOrders, "
            + "COALESCE(SUM(CASE WHEN o.type = 'CONSULT' THEN 1 ELSE 0 END), 0) AS consultOrders, "
            + "COALESCE(SUM(CASE WHEN o.type = 'LISTENING' THEN 1 ELSE 0 END), 0) AS listeningOrders "
            + "FROM service_order o WHERE o.created_at &gt;= #{from} AND o.created_at &lt; #{to}" + ORDER_FILTERS + "</script>")
    Map<String, Object> orderStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                   @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                   @Param("channel") String channel);

    // ---------- 支付口径（paid_at 落在区间，含已退款订单的原始实付） ----------

    @Select("<script>SELECT COUNT(*) AS paidOrderCount, COALESCE(SUM(o.paid_amount_cent), 0) AS paidAmountCent "
            + "FROM service_order o WHERE o.paid_at &gt;= #{from} AND o.paid_at &lt; #{to} AND o.paid_amount_cent &gt; 0 "
            + "AND o.status IN " + PAID_STATUS + ORDER_FILTERS + "</script>")
    Map<String, Object> paidStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                  @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                  @Param("channel") String channel);

    @Select("<script>SELECT COALESCE(SUM(o.paid_amount_cent - (o.paid_amount_cent * (10000 - o.commission_rate_bp) DIV 10000)), 0) "
            + "FROM service_order o WHERE o.paid_at &gt;= #{from} AND o.paid_at &lt; #{to} AND o.paid_amount_cent &gt; 0 "
            + "AND o.status IN " + COMMISSION_STATUS + ORDER_FILTERS + "</script>")
    long commissionCent(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                        @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                        @Param("channel") String channel);

    // ---------- 退款（REFUNDED 且 updated_at 落在区间，按服务订单过滤） ----------

    @Select("<script>SELECT COUNT(*) AS refundCount, COALESCE(SUM(r.amount_cent), 0) AS refundAmountCent "
            + "FROM refund_order r JOIN service_order o ON o.id = r.order_id "
            + "WHERE r.order_type = 'SERVICE' AND r.status = 'REFUNDED' "
            + "AND r.updated_at &gt;= #{from} AND r.updated_at &lt; #{to}" + ORDER_FILTERS + "</script>")
    Map<String, Object> refundStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                    @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                    @Param("channel") String channel);

    // ---------- 订单看板分组 ----------

    @Select("<script>SELECT o.type AS dim, COUNT(*) AS cnt, COALESCE(SUM(o.total_amount_cent), 0) AS amountCent "
            + "FROM service_order o WHERE o.created_at &gt;= #{from} AND o.created_at &lt; #{to}" + ORDER_FILTERS
            + " GROUP BY o.type ORDER BY cnt DESC, o.type ASC</script>")
    List<Map<String, Object>> ordersByType(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                           @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                           @Param("channel") String channel);

    @Select("<script>SELECT o.status AS dim, COUNT(*) AS cnt, COALESCE(SUM(o.total_amount_cent), 0) AS amountCent "
            + "FROM service_order o WHERE o.created_at &gt;= #{from} AND o.created_at &lt; #{to}" + ORDER_FILTERS
            + " GROUP BY o.status ORDER BY cnt DESC, o.status ASC</script>")
    List<Map<String, Object>> ordersByStatus(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                             @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                             @Param("channel") String channel);

    @Select("<script>SELECT COALESCE(o.service_mode, 'UNKNOWN') AS dim, COUNT(*) AS cnt, "
            + "COALESCE(SUM(o.total_amount_cent), 0) AS amountCent "
            + "FROM service_order o WHERE o.created_at &gt;= #{from} AND o.created_at &lt; #{to}" + ORDER_FILTERS
            + " GROUP BY COALESCE(o.service_mode, 'UNKNOWN') ORDER BY cnt DESC, dim ASC</script>")
    List<Map<String, Object>> ordersByServiceMode(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                                  @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                                  @Param("channel") String channel);

    // ---------- 咨询师看板 ----------

    @Select("SELECT COUNT(*) AS totalCounselors FROM counselor WHERE account_status = 'ACTIVE'")
    Map<String, Object> counselorSnapshot();

    @Select("SELECT COUNT(*) AS certApps, "
            + "COALESCE(SUM(CASE WHEN status = 'APPROVED' THEN 1 ELSE 0 END), 0) AS certApproved, "
            + "COALESCE(SUM(CASE WHEN status = 'REJECTED' THEN 1 ELSE 0 END), 0) AS certRejected, "
            + "COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS certPending "
            + "FROM counselor_cert WHERE COALESCE(submitted_at, created_at) >= #{from} AND COALESCE(submitted_at, created_at) < #{to}")
    Map<String, Object> counselorCertStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COALESCE(AVG(TIMESTAMPDIFF(SECOND, d.created_at, d.accepted_at)), 0) FROM dispatch_record d "
            + "WHERE d.accepted_at IS NOT NULL AND d.created_at >= #{from} AND d.created_at < #{to}")
    Double avgDispatchAcceptSeconds(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("<script>SELECT o.counselor_id AS counselorId, "
            + "COALESCE(c.name, CONCAT('咨询师 #', o.counselor_id)) AS counselorName, "
            + "COUNT(*) AS orderCount, COALESCE(SUM(o.paid_amount_cent), 0) AS paidAmountCent, "
            + "COALESCE(NULLIF(c.rating, ''), '0') AS rating "
            + "FROM service_order o LEFT JOIN counselor c ON c.id = o.counselor_id "
            + "WHERE o.paid_at &gt;= #{from} AND o.paid_at &lt; #{to} AND o.paid_amount_cent &gt; 0 "
            + "AND o.counselor_id IS NOT NULL AND o.status IN " + PAID_STATUS + ORDER_FILTERS
            + " GROUP BY o.counselor_id, c.name, c.rating ORDER BY orderCount DESC, o.counselor_id ASC LIMIT 10</script>")
    List<Map<String, Object>> topCounselors(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                            @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                            @Param("channel") String channel);

    // ---------- 倾听看板 ----------

    @Select("<script>SELECT COUNT(*) AS totalDispatches, "
            + "COALESCE(SUM(CASE WHEN d.status = 'ACCEPTED' THEN 1 ELSE 0 END), 0) AS accepted, "
            + "COALESCE(SUM(CASE WHEN d.status = 'FAILED_TIMEOUT' THEN 1 ELSE 0 END), 0) AS failedTimeout, "
            + "COALESCE(SUM(CASE WHEN d.status = 'CANCELED' THEN 1 ELSE 0 END), 0) AS canceled, "
            + "COALESCE(SUM(CASE WHEN d.status = 'WAITING' THEN 1 ELSE 0 END), 0) AS waiting, "
            + "COALESCE(AVG(CASE WHEN d.accepted_at IS NOT NULL THEN TIMESTAMPDIFF(SECOND, d.created_at, d.accepted_at) END), 0) AS avgAcceptSeconds "
            + "FROM dispatch_record d JOIN service_order o ON o.id = d.order_id "
            + "WHERE o.type = 'LISTENING' AND d.created_at &gt;= #{from} AND d.created_at &lt; #{to}"
            + "<if test='serviceMode != null'> AND o.service_mode = #{serviceMode}</if></script>")
    Map<String, Object> listeningDispatchStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                               @Param("serviceMode") String serviceMode);

    // ---------- 评价与投诉看板 ----------

    @Select("<script>SELECT COUNT(*) AS total, COALESCE(AVG(e.rating), 0) AS avgRating, "
            + "COALESCE(SUM(CASE WHEN e.rating &gt;= 4 THEN 1 ELSE 0 END), 0) AS goodCount "
            + "FROM evaluation e JOIN service_order o ON o.id = e.order_id "
            + "WHERE e.created_at &gt;= #{from} AND e.created_at &lt; #{to}" + ORDER_FILTERS + "</script>")
    Map<String, Object> evaluationStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                        @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                        @Param("channel") String channel);

    @Select("<script>SELECT e.rating AS rating, COUNT(*) AS cnt FROM evaluation e "
            + "JOIN service_order o ON o.id = e.order_id WHERE e.created_at &gt;= #{from} AND e.created_at &lt; #{to}"
            + ORDER_FILTERS + " GROUP BY e.rating ORDER BY e.rating ASC</script>")
    List<Map<String, Object>> evaluationDistribution(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                                     @Param("bizType") String bizType, @Param("serviceMode") String serviceMode,
                                                     @Param("channel") String channel);

    @Select("SELECT COUNT(*) AS total, "
            + "COALESCE(SUM(CASE WHEN status IN ('RESOLVED','REJECTED','CLOSED') THEN 1 ELSE 0 END), 0) AS resolvedCount, "
            + "COALESCE(SUM(CASE WHEN status IN ('OPEN','PROCESSING') THEN 1 ELSE 0 END), 0) AS openCount "
            + "FROM complaint_ticket WHERE created_at >= #{from} AND created_at < #{to}")
    Map<String, Object> complaintStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT type AS dim, COUNT(*) AS cnt FROM complaint_ticket "
            + "WHERE created_at >= #{from} AND created_at < #{to} GROUP BY type ORDER BY cnt DESC, type ASC")
    List<Map<String, Object>> complaintsByType(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // ---------- 财务看板 ----------

    @Select("SELECT COALESCE(SUM(CASE WHEN status = 'PAID' THEN amount_cent ELSE 0 END), 0) AS paidCent, "
            + "COALESCE(SUM(CASE WHEN status = 'PAID' THEN 1 ELSE 0 END), 0) AS paidCount, "
            + "COALESCE(SUM(CASE WHEN status IN ('REJECTED','FAILED') THEN 1 ELSE 0 END), 0) AS failedCount "
            + "FROM withdrawal WHERE created_at >= #{from} AND created_at < #{to}")
    Map<String, Object> withdrawalStats(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("<script>SELECT COUNT(*) AS diffCount, "
            + "COALESCE(SUM(ABS(d.expected_amount_cent - d.actual_amount_cent)), 0) AS diffAmountCent "
            + "FROM reconciliation_diff d JOIN reconciliation_batch b ON b.id = d.batch_id "
            + "WHERE d.status = 'OPEN' AND b.period_type = 'DAY' AND b.biz_date BETWEEN #{fromDate} AND #{toDate}"
            + "<if test='channel != null'> AND b.channel = #{channel}</if></script>")
    Map<String, Object> reconDiffSummary(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate,
                                         @Param("channel") String channel);
}