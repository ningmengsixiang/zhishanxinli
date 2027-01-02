package com.ruoyi.zhishan.m7;

import com.ruoyi.zhishan.wallet.WalletAccountRow;
import com.ruoyi.zhishan.wallet.WalletTransactionRow;
import com.ruoyi.zhishan.wallet.WithdrawalRow;
import com.ruoyi.zhishan.wallet.mapper.WalletMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** M7 钱包 Mapper 内存实现（语义与 WalletMapper SQL 对齐：原子防负、幂等键唯一、状态/阶段条件更新）。 */
public final class M7Fakes {
    private M7Fakes() { }

    public static final class WalletMapperFake implements WalletMapper {
        public final Map<Long, WalletAccountRow> accounts = new LinkedHashMap<>();
        public final Map<Long, WalletTransactionRow> transactions = new LinkedHashMap<>();
        public final Map<Long, WithdrawalRow> withdrawals = new LinkedHashMap<>();
        private long accountSeq;
        private long txSeq;
        private long withdrawalSeq;

        @Override public WalletAccountRow findAccountById(long id) { return accounts.get(id); }

        @Override public WalletAccountRow findAccountByCounselorId(long counselorId) {
            for (WalletAccountRow a : accounts.values()) if (a.getCounselorId() != null && a.getCounselorId() == counselorId) return a;
            return null;
        }

        @Override public int insertAccount(WalletAccountRow row) {
            row.setId(++accountSeq);
            if (row.getPlatformBalanceCent() == null) row.setPlatformBalanceCent(0L);
            if (row.getWechatBalanceCent() == null) row.setWechatBalanceCent(0L);
            if (row.getFrozenCent() == null) row.setFrozenCent(0L);
            if (row.getVersion() == null) row.setVersion(0);
            accounts.put(row.getId(), row);
            return 1;
        }

        @Override public int addPlatformBalance(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null) return 0;
            a.setPlatformBalanceCent(a.platform() + amount);
            bump(a, now);
            return 1;
        }

        @Override public int addWechatBalance(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null) return 0;
            a.setWechatBalanceCent(a.wechat() + amount);
            bump(a, now);
            return 1;
        }

        @Override public int freezePlatform(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null || a.platform() < amount) return 0;
            a.setPlatformBalanceCent(a.platform() - amount);
            a.setFrozenCent(a.frozen() + amount);
            bump(a, now);
            return 1;
        }

        @Override public int freezeWechat(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null || a.wechat() < amount) return 0;
            a.setWechatBalanceCent(a.wechat() - amount);
            a.setFrozenCent(a.frozen() + amount);
            bump(a, now);
            return 1;
        }

        @Override public int releasePlatform(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null || a.frozen() < amount) return 0;
            a.setPlatformBalanceCent(a.platform() + amount);
            a.setFrozenCent(a.frozen() - amount);
            bump(a, now);
            return 1;
        }

        @Override public int releaseWechat(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null || a.frozen() < amount) return 0;
            a.setWechatBalanceCent(a.wechat() + amount);
            a.setFrozenCent(a.frozen() - amount);
            bump(a, now);
            return 1;
        }

        @Override public int consumeFrozen(long id, long amount, LocalDateTime now) {
            WalletAccountRow a = accounts.get(id);
            if (a == null || a.frozen() < amount) return 0;
            a.setFrozenCent(a.frozen() - amount);
            bump(a, now);
            return 1;
        }

        private void bump(WalletAccountRow a, LocalDateTime now) {
            a.setVersion((a.getVersion() == null ? 0 : a.getVersion()) + 1);
            a.setUpdatedAt(now);
        }

        @Override public int insertTransaction(WalletTransactionRow row) {
            for (WalletTransactionRow t : transactions.values()) {
                if (row.getIdempotencyKey() != null && Objects.equals(t.getIdempotencyKey(), row.getIdempotencyKey())) {
                    throw new org.springframework.dao.DuplicateKeyException("duplicate wallet transaction idempotency_key");
                }
            }
            row.setId(++txSeq);
            transactions.put(row.getId(), row);
            return 1;
        }

        @Override public WalletTransactionRow findTransactionByIdempotencyKey(String key) {
            if (key == null) return null;
            for (WalletTransactionRow t : transactions.values()) if (key.equals(t.getIdempotencyKey())) return t;
            return null;
        }

        @Override public List<WalletTransactionRow> listTransactions(long accountId, String balanceType, int limit, int offset) {
            List<WalletTransactionRow> out = new ArrayList<>();
            for (WalletTransactionRow t : transactions.values()) {
                if (t.getAccountId() == null || t.getAccountId() != accountId) continue;
                if (balanceType != null && !balanceType.equals(t.getBalanceType())) continue;
                out.add(t);
            }
            out.sort(Comparator.comparing(WalletTransactionRow::getId).reversed());
            return slice(out, offset, limit);
        }

        @Override public long countTransactions(long accountId, String balanceType) {
            long n = 0;
            for (WalletTransactionRow t : transactions.values()) {
                if (t.getAccountId() == null || t.getAccountId() != accountId) continue;
                if (balanceType != null && !balanceType.equals(t.getBalanceType())) continue;
                n++;
            }
            return n;
        }

        @Override public int insertWithdrawal(WithdrawalRow row) {
            for (WithdrawalRow w : withdrawals.values()) {
                if (row.getIdempotencyKey() != null && Objects.equals(w.getIdempotencyKey(), row.getIdempotencyKey())) {
                    throw new org.springframework.dao.DuplicateKeyException("duplicate withdrawal idempotency_key");
                }
            }
            row.setId(++withdrawalSeq);
            withdrawals.put(row.getId(), row);
            return 1;
        }

        @Override public int updateWithdrawNo(long id, String withdrawNo) {
            WithdrawalRow w = withdrawals.get(id);
            if (w == null) return 0;
            w.setWithdrawNo(withdrawNo);
            return 1;
        }

        @Override public WithdrawalRow findWithdrawalById(long id) { return withdrawals.get(id); }

        @Override public WithdrawalRow findWithdrawalByIdempotencyKey(String key) {
            if (key == null) return null;
            for (WithdrawalRow w : withdrawals.values()) if (key.equals(w.getIdempotencyKey())) return w;
            return null;
        }

        @Override public List<WithdrawalRow> listWithdrawals(long counselorId, int limit, int offset) {
            List<WithdrawalRow> out = new ArrayList<>();
            for (WithdrawalRow w : withdrawals.values()) {
                if (w.getCounselorId() != null && w.getCounselorId() == counselorId) out.add(w);
            }
            out.sort(Comparator.comparing(WithdrawalRow::getId).reversed());
            return slice(out, offset, limit);
        }

        @Override public long countWithdrawals(long counselorId) {
            long n = 0;
            for (WithdrawalRow w : withdrawals.values()) if (w.getCounselorId() != null && w.getCounselorId() == counselorId) n++;
            return n;
        }

        @Override public long countWithdrawalsSince(long counselorId, LocalDateTime since) {
            long n = 0;
            for (WithdrawalRow w : withdrawals.values()) {
                if (w.getCounselorId() == null || w.getCounselorId() != counselorId) continue;
                if (w.getCreatedAt() != null && !w.getCreatedAt().isBefore(since)) n++;
            }
            return n;
        }

        @Override public int moveToSecondReview(long id, long reviewerId, LocalDateTime now) {
            WithdrawalRow w = withdrawals.get(id);
            if (w == null || !WithdrawalRow.STATUS_PENDING.equals(w.getStatus())
                    || !WithdrawalRow.STAGE_FIRST.equals(w.getReviewStage())) return 0;
            w.setReviewStage(WithdrawalRow.STAGE_SECOND);
            w.setFirstReviewerId(reviewerId);
            w.setReviewedAt(now);
            return 1;
        }

        @Override public int finishWithdrawal(long id, String status, long reviewerId, String reason, String channelTxnNo,
                                              LocalDateTime paidAt, LocalDateTime now, String expectedStage) {
            WithdrawalRow w = withdrawals.get(id);
            if (w == null || !WithdrawalRow.STATUS_PENDING.equals(w.getStatus())
                    || !Objects.equals(w.getReviewStage(), expectedStage)) return 0;
            if (w.getFirstReviewerId() == null) w.setFirstReviewerId(reviewerId);
            else w.setSecondReviewerId(reviewerId);
            w.setStatus(status);
            w.setReviewStage(WithdrawalRow.STAGE_DONE);
            w.setRejectReason(reason);
            w.setChannelTxnNo(channelTxnNo);
            w.setReviewedAt(now);
            w.setPaidAt(paidAt);
            return 1;
        }

        private static <T> List<T> slice(List<T> list, int offset, int limit) {
            if (offset >= list.size()) return new ArrayList<>();
            return new ArrayList<>(list.subList(offset, Math.min(list.size(), offset + limit)));
        }
    }
}
