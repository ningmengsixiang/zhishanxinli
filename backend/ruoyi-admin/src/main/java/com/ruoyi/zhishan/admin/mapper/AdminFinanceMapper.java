package com.ruoyi.zhishan.admin.mapper;

import com.ruoyi.zhishan.admin.AdminBillItem;
import com.ruoyi.zhishan.admin.AdminExportTaskRow;
import com.ruoyi.zhishan.admin.AdminReconBatchRow;
import com.ruoyi.zhishan.admin.AdminReconDiffRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * M11-TK048 财务对账与受控导出 Mapper：
 * withdrawal 管理端查询（跨咨询师）、支付/退款渠道流水、加时/佣金/提现/钱包汇总、
 * reconciliation_batch / reconciliation_diff / export_task 持久化与审核统计。
 */
@Mapper
public interface AdminFinanceMapper {

    String WITHDRAWAL_COLS = "id, withdraw_no AS withdrawNo, counselor_id AS counselorId, account_id AS accountId, "
            + "balance_type AS balanceType, amount_cent AS amountCent, fee_cent AS feeCent, "
            + "actual_amount_cent AS actualAmountCent, bank_info AS bankInfo, status, review_stage AS reviewStage, "
            + "need_second_review AS needSecondReview, first_reviewer_id AS firstReviewerId, "
            + "second_reviewer_id AS secondReviewerId, reject_reason AS rejectReason, "
            + "channel_txn_no AS channelTxnNo, idempotency_key AS idempotencyKey, created_at AS createdAt, "
            + "reviewed_at AS reviewedAt, paid_at AS paidAt";

    // ---------- withdrawal 管理端查询 ----------

    @Select("<script>SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE 1=1 "
            + "<if test='status != null'> AND status = #{status}</if>"
            + "<if test='since != null'> AND created_at &gt;= #{since}</if>"
            + "<if test='minAmountCent != null'> AND amount_cent &gt;= #{minAmountCent}</if>"
            + "<if test='maxAmountCent != null'> AND amount_cent &lt;= #{maxAmountCent}</if>"
            + " ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<WithdrawalRow> listWithdrawals(@Param("status") String status, @Param("since") LocalDateTime since,
                                        @Param("minAmountCent") Long minAmountCent, @Param("maxAmountCent") Long maxAmountCent,
                                        @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM withdrawal WHERE 1=1 "
            + "<if test='status != null'> AND status = #{status}</if>"
            + "<if test='since != null'> AND created_at &gt;= #{since}</if>"
            + "<if test='minAmountCent != null'> AND amount_cent &gt;= #{minAmountCent}</if>"
            + "<if test='maxAmountCent != null'> AND amount_cent &lt;= #{maxAmountCent}</if></script>")
    long countWithdrawals(@Param("status") String status, @Param("since") LocalDateTime since,
                          @Param("minAmountCent") Long minAmountCent, @Param("maxAmountCent") Long maxAmountCent);

    @Select("SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE id = #{id}")
    WithdrawalRow findWithdrawalById(long id);

    @Select("SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE withdraw_no = #{withdrawNo}")
    WithdrawalRow findWithdrawalByNo(String withdrawNo);

    // ---------- 本地账 / 渠道流水 ----------

    @Select("SELECT 'PAY' AS refType, payment_no AS refNo, amount_cent AS amountCent FROM payment_record "
            + "WHERE status = 'SUCCESS' AND channel = #{channel} AND paid_at >= #{from} AND paid_at < #{to} ORDER BY id ASC")
    List<AdminBillItem> listPaymentBills(@Param("channel") String channel, @Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to);

    @Select("SELECT 'REFUND' AS refType, r.refund_no AS refNo, r.amount_cent AS amountCent FROM refund_order r "
            + "LEFT JOIN payment_record p ON p.id = r.payment_id WHERE r.status = 'REFUNDED' AND p.channel = #{channel} "
            + "AND r.updated_at >= #{from} AND r.updated_at < #{to} ORDER BY r.id ASC")
    List<AdminBillItem> listRefundBills(@Param("channel") String channel, @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to);

    @Select("SELECT COALESCE(SUM(amount_cent), 0) FROM extra_time_request WHERE status = 'ACCEPTED' "
            + "AND responded_at >= #{from} AND responded_at < #{to}")
    long sumExtraTimeIncomeCent(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COALESCE(SUM(paid_amount_cent - (paid_amount_cent * (10000 - commission_rate_bp) DIV 10000)), 0) "
            + "FROM service_order WHERE paid_at >= #{from} AND paid_at < #{to} AND paid_amount_cent > 0 "
            + "AND status IN ('PENDING_CONSULT','PENDING_SERVE','SERVING','PENDING_EVALUATE','COMPLETED')")
    long sumCommissionCent(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COALESCE(SUM(amount_cent), 0) FROM withdrawal WHERE status = 'PAID' "
            + "AND paid_at >= #{from} AND paid_at < #{to}")
    long sumPaidWithdrawalCent(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Select("SELECT COALESCE(SUM(platform_balance_cent), 0) AS platformCent, "
            + "COALESCE(SUM(wechat_balance_cent), 0) AS wechatCent, COALESCE(SUM(frozen_cent), 0) AS frozenCent "
            + "FROM wallet_account")
    Map<String, Object> sumWalletBalances();

    // ---------- reconciliation_batch / reconciliation_diff ----------

    String RECON_BATCH_COLS = "id, batch_no AS batchNo, channel, biz_date AS bizDate, period_type AS periodType, "
            + "total_count AS totalCount, total_amount_cent AS totalAmountCent, local_amount_cent AS localAmountCent, "
            + "channel_amount_cent AS channelAmountCent, diff_count AS diffCount, status, created_at AS createdAt";

    @Select("<script>SELECT " + RECON_BATCH_COLS + " FROM reconciliation_batch WHERE period_type = 'DAY' "
            + "AND biz_date BETWEEN #{from} AND #{to} "
            + "<if test='channel != null'> AND channel = #{channel}</if> ORDER BY biz_date ASC, channel ASC, id ASC</script>")
    List<AdminReconBatchRow> listReconBatches(@Param("channel") String channel, @Param("from") LocalDate from,
                                              @Param("to") LocalDate to);

    @Select("SELECT " + RECON_BATCH_COLS + " FROM reconciliation_batch "
            + "WHERE channel = #{channel} AND biz_date = #{bizDate} AND period_type = #{periodType}")
    AdminReconBatchRow findReconBatch(@Param("channel") String channel, @Param("bizDate") LocalDate bizDate,
                                      @Param("periodType") String periodType);

    @Insert("INSERT INTO reconciliation_batch (channel, biz_date, period_type, total_count, total_amount_cent, "
            + "local_amount_cent, channel_amount_cent, diff_count, status, created_at) VALUES (#{channel}, #{bizDate}, "
            + "#{periodType}, #{totalCount}, #{totalAmountCent}, #{localAmountCent}, #{channelAmountCent}, #{diffCount}, "
            + "#{status}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertReconBatch(AdminReconBatchRow row);

    @Update("UPDATE reconciliation_batch SET batch_no = #{batchNo} WHERE id = #{id}")
    int updateReconBatchNo(@Param("id") long id, @Param("batchNo") String batchNo);

    @Insert("INSERT INTO reconciliation_diff (batch_id, ref_type, ref_no, expected_amount_cent, actual_amount_cent, "
            + "diff_type, status, created_at) VALUES (#{batchId}, #{refType}, #{refNo}, #{expectedAmountCent}, "
            + "#{actualAmountCent}, #{diffType}, #{status}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertReconDiff(AdminReconDiffRow row);

    @Select("<script>SELECT d.id, d.batch_id AS batchId, b.batch_no AS batchNo, b.channel, b.biz_date AS bizDate, "
            + "d.ref_type AS refType, d.ref_no AS refNo, d.expected_amount_cent AS expectedAmountCent, "
            + "d.actual_amount_cent AS actualAmountCent, d.diff_type AS diffType, d.status, d.created_at AS createdAt "
            + "FROM reconciliation_diff d JOIN reconciliation_batch b ON b.id = d.batch_id "
            + "WHERE b.period_type = 'DAY' AND b.biz_date BETWEEN #{from} AND #{to} "
            + "<if test='channel != null'> AND b.channel = #{channel}</if> ORDER BY d.id ASC</script>")
    List<AdminReconDiffRow> listReconDiffs(@Param("channel") String channel, @Param("from") LocalDate from,
                                           @Param("to") LocalDate to);

    // ---------- export_task / 审核统计 ----------

    String EXPORT_COLS = "id, task_no AS taskNo, report_type AS reportType, filters, reason, requested_by AS requestedBy, "
            + "requested_by_name AS requestedByName, status, file_name AS fileName, row_count AS rowCount, truncated, "
            + "watermark, content, created_at AS createdAt, finished_at AS finishedAt";

    @Insert("INSERT INTO export_task (report_type, filters, reason, requested_by, requested_by_name, status, file_name, "
            + "row_count, truncated, watermark, content, created_at, finished_at) VALUES (#{reportType}, #{filters}, "
            + "#{reason}, #{requestedBy}, #{requestedByName}, #{status}, #{fileName}, #{rowCount}, #{truncated}, "
            + "#{watermark}, #{content}, #{createdAt}, #{finishedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertExportTask(AdminExportTaskRow row);

    @Update("UPDATE export_task SET task_no = #{taskNo} WHERE id = #{id}")
    int updateExportTaskNo(@Param("id") long id, @Param("taskNo") String taskNo);

    @Select("SELECT " + EXPORT_COLS + " FROM export_task WHERE id = #{id}")
    AdminExportTaskRow findExportTaskById(long id);

    @Select("SELECT COUNT(*) FROM export_task WHERE requested_by = #{requestedBy} AND created_at >= #{since}")
    int countExportTasksSince(@Param("requestedBy") long requestedBy, @Param("since") LocalDateTime since);

    @Select("SELECT biz_type AS bizType, status AS status, COUNT(*) AS cnt FROM review_task GROUP BY biz_type, status "
            + "ORDER BY biz_type ASC, status ASC")
    List<Map<String, Object>> countReviewTaskStats();
}