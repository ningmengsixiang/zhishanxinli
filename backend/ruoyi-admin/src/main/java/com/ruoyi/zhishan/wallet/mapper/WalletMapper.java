package com.ruoyi.zhishan.wallet.mapper;

import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WalletTransactionRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** M7 钱包 Mapper：wallet_account / wallet_transaction / withdrawal（金额整数分，原子增减防负）。 */
@Mapper
public interface WalletMapper {

    String ACCOUNT_COLS = "id, counselor_id AS counselorId, platform_balance_cent AS platformBalanceCent, "
            + "wechat_balance_cent AS wechatBalanceCent, frozen_cent AS frozenCent, version, "
            + "created_at AS createdAt, updated_at AS updatedAt";
    String TX_COLS = "id, account_id AS accountId, counselor_id AS counselorId, biz_type AS bizType, "
            + "balance_type AS balanceType, amount_cent AS amountCent, balance_after_cent AS balanceAfterCent, "
            + "order_id AS orderId, withdrawal_id AS withdrawalId, remark, idempotency_key AS idempotencyKey, "
            + "created_at AS createdAt";
    String WITHDRAWAL_COLS = "id, withdraw_no AS withdrawNo, counselor_id AS counselorId, account_id AS accountId, "
            + "balance_type AS balanceType, amount_cent AS amountCent, fee_cent AS feeCent, "
            + "actual_amount_cent AS actualAmountCent, bank_info AS bankInfo, status, review_stage AS reviewStage, "
            + "need_second_review AS needSecondReview, first_reviewer_id AS firstReviewerId, "
            + "second_reviewer_id AS secondReviewerId, reject_reason AS rejectReason, "
            + "channel_txn_no AS channelTxnNo, idempotency_key AS idempotencyKey, created_at AS createdAt, "
            + "reviewed_at AS reviewedAt, paid_at AS paidAt";

    // ---------- wallet_account ----------

    @Select("SELECT " + ACCOUNT_COLS + " FROM wallet_account WHERE id = #{id}")
    WalletAccountRow findAccountById(long id);

    @Select("SELECT " + ACCOUNT_COLS + " FROM wallet_account WHERE counselor_id = #{counselorId}")
    WalletAccountRow findAccountByCounselorId(long counselorId);

    @Insert("INSERT INTO wallet_account (counselor_id, platform_balance_cent, wechat_balance_cent, frozen_cent, version, "
            + "created_at, updated_at) VALUES (#{counselorId}, #{platformBalanceCent}, #{wechatBalanceCent}, #{frozenCent}, "
            + "#{version}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertAccount(WalletAccountRow row);

    @Update("UPDATE wallet_account SET platform_balance_cent = platform_balance_cent + #{amount}, version = version + 1, "
            + "updated_at = #{now} WHERE id = #{id}")
    int addPlatformBalance(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET wechat_balance_cent = wechat_balance_cent + #{amount}, version = version + 1, "
            + "updated_at = #{now} WHERE id = #{id}")
    int addWechatBalance(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET platform_balance_cent = platform_balance_cent - #{amount}, "
            + "frozen_cent = frozen_cent + #{amount}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND platform_balance_cent >= #{amount}")
    int freezePlatform(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET wechat_balance_cent = wechat_balance_cent - #{amount}, "
            + "frozen_cent = frozen_cent + #{amount}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND wechat_balance_cent >= #{amount}")
    int freezeWechat(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET platform_balance_cent = platform_balance_cent + #{amount}, "
            + "frozen_cent = frozen_cent - #{amount}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND frozen_cent >= #{amount}")
    int releasePlatform(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET wechat_balance_cent = wechat_balance_cent + #{amount}, "
            + "frozen_cent = frozen_cent - #{amount}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND frozen_cent >= #{amount}")
    int releaseWechat(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    @Update("UPDATE wallet_account SET frozen_cent = frozen_cent - #{amount}, version = version + 1, updated_at = #{now} "
            + "WHERE id = #{id} AND frozen_cent >= #{amount}")
    int consumeFrozen(@Param("id") long id, @Param("amount") long amount, @Param("now") LocalDateTime now);

    // ---------- wallet_transaction ----------

    @Insert("INSERT INTO wallet_transaction (account_id, counselor_id, biz_type, balance_type, amount_cent, balance_after_cent, "
            + "order_id, withdrawal_id, remark, idempotency_key, created_at) VALUES (#{accountId}, #{counselorId}, #{bizType}, "
            + "#{balanceType}, #{amountCent}, #{balanceAfterCent}, #{orderId}, #{withdrawalId}, #{remark}, #{idempotencyKey}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertTransaction(WalletTransactionRow row);

    @Select("SELECT " + TX_COLS + " FROM wallet_transaction WHERE idempotency_key = #{key}")
    WalletTransactionRow findTransactionByIdempotencyKey(String key);

    @Select("<script>SELECT " + TX_COLS + " FROM wallet_transaction WHERE account_id = #{accountId} "
            + "<if test=\"balanceType != null\"> AND balance_type = #{balanceType} </if>"
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<WalletTransactionRow> listTransactions(@Param("accountId") long accountId, @Param("balanceType") String balanceType,
                                                @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM wallet_transaction WHERE account_id = #{accountId} "
            + "<if test=\"balanceType != null\"> AND balance_type = #{balanceType} </if></script>")
    long countTransactions(@Param("accountId") long accountId, @Param("balanceType") String balanceType);

    // ---------- withdrawal ----------

    @Insert("INSERT INTO withdrawal (counselor_id, account_id, balance_type, amount_cent, fee_cent, actual_amount_cent, "
            + "bank_info, status, review_stage, need_second_review, idempotency_key, created_at) VALUES (#{counselorId}, "
            + "#{accountId}, #{balanceType}, #{amountCent}, #{feeCent}, #{actualAmountCent}, #{bankInfo}, #{status}, "
            + "#{reviewStage}, #{needSecondReview}, #{idempotencyKey}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertWithdrawal(WithdrawalRow row);

    @Update("UPDATE withdrawal SET withdraw_no = #{withdrawNo} WHERE id = #{id}")
    int updateWithdrawNo(@Param("id") long id, @Param("withdrawNo") String withdrawNo);

    @Select("SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE id = #{id}")
    WithdrawalRow findWithdrawalById(long id);

    @Select("SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE idempotency_key = #{key}")
    WithdrawalRow findWithdrawalByIdempotencyKey(String key);

    @Select("<script>SELECT " + WITHDRAWAL_COLS + " FROM withdrawal WHERE counselor_id = #{counselorId} "
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}</script>")
    List<WithdrawalRow> listWithdrawals(@Param("counselorId") long counselorId, @Param("limit") int limit,
                                        @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM withdrawal WHERE counselor_id = #{counselorId}")
    long countWithdrawals(long counselorId);

    @Select("SELECT COUNT(*) FROM withdrawal WHERE counselor_id = #{counselorId} AND created_at >= #{since}")
    long countWithdrawalsSince(@Param("counselorId") long counselorId, @Param("since") LocalDateTime since);

    @Update("UPDATE withdrawal SET review_stage = 'SECOND', first_reviewer_id = #{reviewerId}, reviewed_at = #{now} "
            + "WHERE id = #{id} AND status = 'PENDING' AND review_stage = 'FIRST'")
    int moveToSecondReview(@Param("id") long id, @Param("reviewerId") long reviewerId, @Param("now") LocalDateTime now);

    @Update("UPDATE withdrawal SET status = #{status}, review_stage = 'DONE', "
            + "first_reviewer_id = CASE WHEN first_reviewer_id IS NULL THEN #{reviewerId} ELSE first_reviewer_id END, "
            + "second_reviewer_id = CASE WHEN first_reviewer_id IS NOT NULL THEN #{reviewerId} ELSE second_reviewer_id END, "
            + "reject_reason = #{reason}, reviewed_at = #{now}, channel_txn_no = #{channelTxnNo}, paid_at = #{paidAt} "
            + "WHERE id = #{id} AND status = 'PENDING' AND review_stage = #{expectedStage}")
    int finishWithdrawal(@Param("id") long id, @Param("status") String status, @Param("reviewerId") long reviewerId,
                         @Param("reason") String reason, @Param("channelTxnNo") String channelTxnNo,
                         @Param("paidAt") LocalDateTime paidAt, @Param("now") LocalDateTime now,
                         @Param("expectedStage") String expectedStage);
}
