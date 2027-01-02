package com.ruoyi.zhishan.s3;

import com.ruoyi.zhishan.account.AccountCancelLogRow;
import com.ruoyi.zhishan.account.mapper.AccountCancelLogMapper;
import com.ruoyi.zhishan.account.mapper.UnfinishedOrderMapper;
import com.ruoyi.zhishan.counselor.CounselorAlbumRow;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorProfileItemRow;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorAlbumMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorProfileItemMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import com.ruoyi.zhishan.counselor.mapper.WorkbenchMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** S3 L1/L2 测试用内存 Mapper 假实现（与 MyBatis 接口同签名，语义对齐 SQL 乐观更新条件）。 */
public final class S3Fakes {
    private S3Fakes() {}

    public static final class UnfinishedOrdersFake implements UnfinishedOrderMapper {
        public int unfinished;
        @Override public int countUnfinished(long userId, List<String> statuses) { return unfinished; }
    }

    public static final class CancelLogsFake implements AccountCancelLogMapper {
        public final List<AccountCancelLogRow> rows = new ArrayList<>();
        private long seq = 0;
        @Override public int insert(AccountCancelLogRow row) { row.setId(++seq); rows.add(row); return 1; }
        @Override public int countByUser(long userId) {
            return (int) rows.stream().filter(r -> r.getUserId() != null && r.getUserId() == userId).count();
        }
    }

    public static final class CounselorsFake implements CounselorMapper {
        public final Map<Long, CounselorRow> byId = new HashMap<>();
        private long seq = 0;
        @Override public CounselorRow findById(long id) { return byId.containsKey(id) ? copy(byId.get(id)) : null; }
        @Override public CounselorRow findByUserId(long userId) {
            for (CounselorRow row : byId.values()) if (row.getUserId() != null && row.getUserId() == userId) return copy(row);
            return null;
        }
        @Override public int insert(CounselorRow row) { row.setId(++seq); byId.put(row.getId(), copy(row)); return 1; }
        @Override public int updateWorkStatus(long id, String workStatus, String switchConsult, String switchListen, String switchDispatch) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setWorkStatus(workStatus); row.setSwitchConsult(switchConsult);
            row.setSwitchListen(switchListen); row.setSwitchDispatch(switchDispatch);
            return 1;
        }
        @Override public int updateChatSettings(long id, String presaleEnabled, String messageNotify,
                                                String firstReply, String offlineReply, String notifyShowDetail,
                                                String notifyVisitorRemind, String notifySound, String notifyVibrate) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setPresaleEnabled(presaleEnabled); row.setMessageNotify(messageNotify);
            row.setFirstReply(firstReply); row.setOfflineReply(offlineReply);
            row.setNotifyShowDetail(notifyShowDetail); row.setNotifyVisitorRemind(notifyVisitorRemind);
            row.setNotifySound(notifySound); row.setNotifyVibrate(notifyVibrate);
            return 1;
        }
        @Override public int updateBasics(long id, String name, String avatar, String bio) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setName(name); row.setAvatar(avatar); row.setBio(bio);
            return 1;
        }
        @Override public int incrementServiceCount(long id) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setServiceCount(String.valueOf(Integer.parseInt(row.getServiceCount() == null || row.getServiceCount().isBlank() ? "0" : row.getServiceCount()) + 1));
            return 1;
        }
        @Override public int updateProfileBasics(long id, String name, String gender, String ageRange, String education, String city, String yearsExp) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            if (name != null) row.setName(name);
            row.setGender(gender); row.setAgeRange(ageRange); row.setEducation(education);
            row.setCity(city); row.setYearsExp(yearsExp);
            return 1;
        }
        @Override public int updateTitleTags(long id, String titleTags) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setTitleTags(titleTags);
            return 1;
        }
        @Override public int updateSpecialties(long id, String specialties) {
            CounselorRow row = byId.get(id);
            if (row == null) return 0;
            row.setSpecialties(specialties);
            return 1;
        }
        private static CounselorRow copy(CounselorRow s) {
            CounselorRow r = new CounselorRow();
            r.setId(s.getId()); r.setUserId(s.getUserId()); r.setName(s.getName()); r.setAvatar(s.getAvatar());
            r.setGender(s.getGender()); r.setAgeRange(s.getAgeRange()); r.setEducation(s.getEducation()); r.setBio(s.getBio()); r.setCity(s.getCity()); r.setYearsExp(s.getYearsExp()); r.setAuditBadgeYear(s.getAuditBadgeYear()); r.setRating(s.getRating()); r.setServiceCount(s.getServiceCount()); r.setTags(s.getTags()); r.setWorkStatus(s.getWorkStatus());
            r.setAccountStatus(s.getAccountStatus()); r.setSwitchConsult(s.getSwitchConsult());
            r.setSwitchListen(s.getSwitchListen()); r.setSwitchDispatch(s.getSwitchDispatch());
            r.setPresaleEnabled(s.getPresaleEnabled()); r.setMessageNotify(s.getMessageNotify());
            r.setFirstReply(s.getFirstReply()); r.setOfflineReply(s.getOfflineReply());
            r.setNotifyShowDetail(s.getNotifyShowDetail()); r.setNotifyVisitorRemind(s.getNotifyVisitorRemind());
            r.setNotifySound(s.getNotifySound()); r.setNotifyVibrate(s.getNotifyVibrate());
            r.setTitleTags(s.getTitleTags()); r.setSpecialties(s.getSpecialties());
            return r;
        }
    }

    public static final class CertsFake implements CounselorCertMapper {
        public final Map<Long, CounselorCertRow> byId = new HashMap<>();
        private long seq = 0;
        @Override public CounselorCertRow findById(long id) { return byId.containsKey(id) ? copy(byId.get(id)) : null; }
        @Override public CounselorCertRow findLatest(long counselorId, String type) {
            CounselorCertRow best = null;
            for (CounselorCertRow row : byId.values()) {
                if (row.getCounselorId() == counselorId && type.equals(row.getType())) {
                    if (best == null || row.getId() > best.getId()) best = row;
                }
            }
            return best == null ? null : copy(best);
        }
        @Override public List<CounselorCertRow> findByCounselor(long counselorId) {
            List<CounselorCertRow> out = new ArrayList<>();
            for (CounselorCertRow row : byId.values()) if (row.getCounselorId() == counselorId) out.add(copy(row));
            out.sort(Comparator.comparing(CounselorCertRow::getId));
            return out;
        }
        @Override public int insert(CounselorCertRow row) { row.setId(++seq); byId.put(row.getId(), copy(row)); return 1; }
        @Override public int decide(long id, String status, String rejectReason, String reasonCode, Instant approvedAt,
                                    Instant reviewedAt, int notified, Instant updatedAt) {
            CounselorCertRow row = byId.get(id);
            if (row == null || !"PENDING".equals(row.getStatus())) return 0;
            row.setStatus(status); row.setRejectReason(rejectReason); row.setReasonCode(reasonCode);
            row.setApprovedAt(approvedAt); row.setReviewedAt(reviewedAt); row.setNotified(notified);
            row.setUpdatedAt(updatedAt);
            return 1;
        }
        private static CounselorCertRow copy(CounselorCertRow s) {
            CounselorCertRow r = new CounselorCertRow();
            r.setId(s.getId()); r.setCounselorId(s.getCounselorId()); r.setType(s.getType()); r.setStatus(s.getStatus());
            r.setPayload(s.getPayload()); r.setRejectReason(s.getRejectReason()); r.setReasonCode(s.getReasonCode());
            r.setParentId(s.getParentId()); r.setNotified(s.getNotified()); r.setSubmittedAt(s.getSubmittedAt());
            r.setApprovedAt(s.getApprovedAt()); r.setReviewedAt(s.getReviewedAt());
            r.setCreatedAt(s.getCreatedAt()); r.setUpdatedAt(s.getUpdatedAt());
            return r;
        }
    }

    public static final class ReviewsFake implements ReviewMapper {
        public final List<ReviewTaskRow> tasks = new ArrayList<>();
        public final List<ReviewLogRow> logs = new ArrayList<>();
        private long taskSeq = 0;
        private long logSeq = 0;
        @Override public int insertTask(ReviewTaskRow row) { row.setId(++taskSeq); row.setVersion(0); tasks.add(row); return 1; }
        @Override public int decideTask(String bizType, long bizId, String status, long adminId, String reasonCode,
                                        String reasonText, Instant reviewedAt) {
            for (int i = tasks.size() - 1; i >= 0; i--) {
                ReviewTaskRow t = tasks.get(i);
                if (bizType.equals(t.getBizType()) && t.getBizId() == bizId && "PENDING".equals(t.getStatus())) {
                    t.setStatus(status); t.setAssigneeAdminId(adminId); t.setReasonCode(reasonCode);
                    t.setReasonText(reasonText); t.setReviewedAt(reviewedAt);
                    t.setVersion((t.getVersion() == null ? 0 : t.getVersion()) + 1);
                    return 1;
                }
            }
            return 0;
        }
        @Override public Long findLatestTaskId(String bizType, long bizId) {
            for (int i = tasks.size() - 1; i >= 0; i--) {
                ReviewTaskRow t = tasks.get(i);
                if (bizType.equals(t.getBizType()) && t.getBizId() == bizId) return t.getId();
            }
            return null;
        }
        @Override public int insertLog(ReviewLogRow row) { row.setId(++logSeq); logs.add(row); return 1; }
        @Override public int countLogsByTask(long taskId) {
            return (int) logs.stream().filter(l -> l.getTaskId() != null && l.getTaskId() == taskId).count();
        }
    }

    public static final class ProfilesFake implements CounselorProfileItemMapper {
        public final Map<Long, CounselorProfileItemRow> byId = new HashMap<>();
        private long seq = 0;
        @Override public CounselorProfileItemRow findById(long id) { return byId.containsKey(id) ? copy(byId.get(id)) : null; }
        @Override public List<CounselorProfileItemRow> findByCounselor(long counselorId) {
            List<CounselorProfileItemRow> out = new ArrayList<>();
            for (CounselorProfileItemRow row : byId.values()) if (row.getCounselorId() == counselorId) out.add(copy(row));
            out.sort(Comparator.comparing(CounselorProfileItemRow::getCategory)
                    .thenComparingInt(r -> r.getSort() == null ? 0 : r.getSort())
                    .thenComparingLong(CounselorProfileItemRow::getId));
            return out;
        }
        @Override public int insert(CounselorProfileItemRow row) { row.setId(++seq); byId.put(row.getId(), copy(row)); return 1; }
        @Override public int updateContent(long id, String payload, String auditStatus, Instant updatedAt) {
            CounselorProfileItemRow row = byId.get(id);
            if (row == null) return 0;
            row.setPayload(payload); row.setAuditStatus(auditStatus); row.setRejectReason(null);
            row.setReasonCode(null); row.setUpdatedAt(updatedAt);
            return 1;
        }
        @Override public int decide(long id, String auditStatus, String rejectReason, String reasonCode, Instant updatedAt) {
            CounselorProfileItemRow row = byId.get(id);
            if (row == null || !"PENDING".equals(row.getAuditStatus())) return 0;
            row.setAuditStatus(auditStatus); row.setRejectReason(rejectReason); row.setReasonCode(reasonCode);
            row.setUpdatedAt(updatedAt);
            return 1;
        }
        private static CounselorProfileItemRow copy(CounselorProfileItemRow s) {
            CounselorProfileItemRow r = new CounselorProfileItemRow();
            r.setId(s.getId()); r.setCounselorId(s.getCounselorId()); r.setCategory(s.getCategory());
            r.setPayload(s.getPayload()); r.setAuditStatus(s.getAuditStatus()); r.setSort(s.getSort());
            r.setRejectReason(s.getRejectReason()); r.setReasonCode(s.getReasonCode());
            r.setCreatedAt(s.getCreatedAt()); r.setUpdatedAt(s.getUpdatedAt());
            return r;
        }
    }

    public static final class AlbumsFake implements CounselorAlbumMapper {
        public final Map<Long, CounselorAlbumRow> byId = new HashMap<>();
        private long seq = 0;
        @Override public List<CounselorAlbumRow> findByCounselor(long counselorId) {
            List<CounselorAlbumRow> out = new ArrayList<>();
            for (CounselorAlbumRow row : byId.values()) if (row.getCounselorId() == counselorId) out.add(copy(row));
            out.sort(Comparator.comparingInt((CounselorAlbumRow r) -> r.getSortOrder() == null ? 0 : r.getSortOrder())
                    .thenComparingLong(CounselorAlbumRow::getId));
            return out;
        }
        @Override public CounselorAlbumRow findById(long id) { return byId.containsKey(id) ? copy(byId.get(id)) : null; }
        @Override public int insert(CounselorAlbumRow row) { row.setId(++seq); byId.put(row.getId(), copy(row)); return 1; }
        @Override public int delete(long id, long counselorId) {
            CounselorAlbumRow row = byId.get(id);
            if (row == null || row.getCounselorId() != counselorId) return 0;
            byId.remove(id);
            return 1;
        }
        @Override public int updateSort(long id, int sortOrder, Instant updatedAt) {
            CounselorAlbumRow row = byId.get(id);
            if (row == null) return 0;
            row.setSortOrder(sortOrder); row.setUpdatedAt(updatedAt);
            return 1;
        }
        @Override public int setCover(long counselorId, long id, Instant updatedAt) {
            for (CounselorAlbumRow row : byId.values()) {
                if (row.getCounselorId() == counselorId) {
                    row.setIsCover(row.getId() == id ? 1 : 0);
                    row.setUpdatedAt(updatedAt);
                }
            }
            return 1;
        }
        @Override public int updateTitle(long id, String title, Instant updatedAt) {
            CounselorAlbumRow row = byId.get(id);
            if (row == null) return 0;
            row.setTitle(title); row.setUpdatedAt(updatedAt);
            return 1;
        }
        @Override public int maxSort(long counselorId) {
            int max = 0;
            for (CounselorAlbumRow row : byId.values()) {
                if (row.getCounselorId() == counselorId && row.getSortOrder() != null) max = Math.max(max, row.getSortOrder());
            }
            return max;
        }
        private static CounselorAlbumRow copy(CounselorAlbumRow s) {
            CounselorAlbumRow r = new CounselorAlbumRow();
            r.setId(s.getId()); r.setCounselorId(s.getCounselorId()); r.setImageUrl(s.getImageUrl());
            r.setTitle(s.getTitle()); r.setSortOrder(s.getSortOrder()); r.setIsCover(s.getIsCover());
            r.setCreatedAt(s.getCreatedAt()); r.setUpdatedAt(s.getUpdatedAt());
            return r;
        }
    }

    public static final class WorkbenchFake implements WorkbenchMapper {
        public int pendingPay;
        public int pendingConsult;
        public int pendingEvaluate;
        public int allOrders;
        public int listening;
        public long todayIncomeCent;
        public int todayConsults;
        @Override public int countConsultPendingPay(long counselorId) { return pendingPay; }
        @Override public int countConsultPending(long counselorId) { return pendingConsult; }
        @Override public int countConsultPendingEvaluate(long counselorId) { return pendingEvaluate; }
        @Override public int countConsultAll(long counselorId) { return allOrders; }
        @Override public int countListeningAll(long counselorId) { return listening; }
        @Override public long sumTodayIncomeCent(long counselorId, Instant start, Instant end) { return todayIncomeCent; }
        @Override public int countTodayConsult(long counselorId, Instant start, Instant end) { return todayConsults; }
    }
}