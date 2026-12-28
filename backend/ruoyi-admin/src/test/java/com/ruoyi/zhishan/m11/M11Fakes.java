package com.ruoyi.zhishan.m11;

import com.ruoyi.zhishan.admin.AdminAppUserRow;
import com.ruoyi.zhishan.admin.AdminReviewItem;
import com.ruoyi.zhishan.admin.mapper.AdminCatalogMapper;
import com.ruoyi.zhishan.admin.mapper.AdminReviewMapper;
import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import com.ruoyi.zhishan.admin.AdminAuditLogRow;
import com.ruoyi.zhishan.admin.AdminTodoRow;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.mapper.AdminAccountMapper;
import com.ruoyi.zhishan.admin.mapper.AdminDashboardMapper;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.counselor.CounselorRow;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** M11 管理端测试假 Mapper：内存角色/管理员/审计/登录日志。 */
public final class M11Fakes {
    private M11Fakes() { }

    public static final class AdminMapperFake implements AdminMapper {
        public final AtomicLong roleSeq = new AtomicLong(0);
        public final AtomicLong adminSeq = new AtomicLong(0);
        public final AtomicLong auditSeq = new AtomicLong(0);
        public final Map<Long, AdminRoleRow> roles = new LinkedHashMap<>();
        public final Map<Long, AdminUserRow> admins = new LinkedHashMap<>();
        public final List<AdminAuditLogRow> audits = new CopyOnWriteArrayList<>();
        public final List<String> loginLogs = new CopyOnWriteArrayList<>();

        public AdminRoleRow seedRole(String code, String name, String permissions) {
            AdminRoleRow r = new AdminRoleRow();
            r.setId(roleSeq.incrementAndGet());
            r.setCode(code); r.setName(name); r.setPermissions(permissions);
            r.setCreatedAt(LocalDateTime.of(2026, 12, 28, 9, 0)); r.setUpdatedAt(r.getCreatedAt());
            roles.put(r.getId(), r);
            return r;
        }

        public AdminUserRow seedAdmin(String login, String hash, String display, AdminRoleRow role, String status) {
            AdminUserRow a = new AdminUserRow();
            a.setId(adminSeq.incrementAndGet());
            a.setLoginName(login); a.setPasswordHash(hash); a.setDisplayName(display);
            a.setRoleId(role.getId()); a.setStatus(status);
            a.setFailedCount(0); a.setCreatedAt(LocalDateTime.of(2026, 12, 28, 9, 0)); a.setUpdatedAt(a.getCreatedAt());
            join(a);
            admins.put(a.getId(), a);
            return a;
        }

        private void join(AdminUserRow a) {
            AdminRoleRow r = roles.get(a.getRoleId());
            if (r != null) {
                a.setRoleCode(r.getCode()); a.setRoleName(r.getName()); a.setPermissions(r.getPermissions());
            }
        }

        private AdminUserRow copy(AdminUserRow a) {
            if (a == null) return null;
            AdminUserRow c = new AdminUserRow();
            c.setId(a.getId()); c.setLoginName(a.getLoginName()); c.setPasswordHash(a.getPasswordHash());
            c.setDisplayName(a.getDisplayName()); c.setRoleId(a.getRoleId()); c.setStatus(a.getStatus());
            c.setFailedCount(a.getFailedCount()); c.setLockedUntil(a.getLockedUntil()); c.setLastLoginAt(a.getLastLoginAt());
            c.setCreatedAt(a.getCreatedAt()); c.setUpdatedAt(a.getUpdatedAt());
            join(c);
            return c;
        }

        @Override public AdminRoleRow findRoleByCode(String code) {
            return roles.values().stream().filter(r -> r.getCode().equals(code)).findFirst().orElse(null);
        }

        @Override public AdminRoleRow findRoleById(long id) { return roles.get(id); }

        @Override public List<AdminRoleRow> listRoles(int offset, int limit) {
            List<AdminRoleRow> all = new ArrayList<>(roles.values());
            all.sort(Comparator.comparing(AdminRoleRow::getId));
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countRoles() { return roles.size(); }

        @Override public int insertRole(AdminRoleRow row) {
            row.setId(roleSeq.incrementAndGet());
            roles.put(row.getId(), row);
            return 1;
        }

        @Override public int updateRolePermissions(long id, String permissions, LocalDateTime now) {
            AdminRoleRow r = roles.get(id);
            if (r == null) return 0;
            r.setPermissions(permissions); r.setUpdatedAt(now);
            return 1;
        }

        @Override public AdminUserRow findAdminByLogin(String loginName) {
            return admins.values().stream().filter(a -> a.getLoginName().equals(loginName))
                    .map(this::copy).findFirst().orElse(null);
        }

        @Override public AdminUserRow findAdminById(long id) { return copy(admins.get(id)); }

        @Override public List<AdminUserRow> listAdmins(int offset, int limit) {
            List<AdminUserRow> all = admins.values().stream().sorted(Comparator.comparing(AdminUserRow::getId))
                    .map(this::copy).toList();
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countAdmins() { return admins.size(); }

        @Override public int insertAdmin(AdminUserRow row) {
            row.setId(adminSeq.incrementAndGet());
            admins.put(row.getId(), row);
            return 1;
        }

        @Override public int updateAdminStatus(long id, String status, LocalDateTime now) {
            AdminUserRow a = admins.get(id);
            if (a == null) return 0;
            a.setStatus(status); a.setUpdatedAt(now);
            return 1;
        }

        @Override public int updateLoginSuccess(long id, LocalDateTime now) {
            AdminUserRow a = admins.get(id);
            if (a == null) return 0;
            a.setFailedCount(0); a.setLockedUntil(null); a.setLastLoginAt(now); a.setUpdatedAt(now);
            return 1;
        }

        @Override public int updateLoginFailure(long id, int failedCount, LocalDateTime lockedUntil, LocalDateTime now) {
            AdminUserRow a = admins.get(id);
            if (a == null) return 0;
            a.setFailedCount(failedCount); a.setLockedUntil(lockedUntil); a.setUpdatedAt(now);
            return 1;
        }

        @Override public int insertAudit(AdminAuditLogRow row) {
            row.setId(auditSeq.incrementAndGet());
            audits.add(row);
            return 1;
        }

        @Override public List<AdminAuditLogRow> listAudits(String action, String adminName, int offset, int limit) {
            List<AdminAuditLogRow> all = audits.stream()
                    .filter(a -> action == null || action.equals(a.getAction()))
                    .filter(a -> adminName == null || adminName.equals(a.getAdminName()))
                    .sorted(Comparator.comparing(AdminAuditLogRow::getId).reversed()).toList();
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countAudits(String action, String adminName) {
            return (int) audits.stream()
                    .filter(a -> action == null || action.equals(a.getAction()))
                    .filter(a -> adminName == null || adminName.equals(a.getAdminName())).count();
        }

        @Override public int insertLoginLog(String loginName, boolean success, LocalDateTime now) {
            loginLogs.add(loginName + "|" + success);
            return 1;
        }
    }

    /** TK-042 工作台聚合 Mapper 假实现：概览指标为显式字段，待办列表为内存行。 */
    public static final class AdminDashboardMapperFake implements AdminDashboardMapper {
        public int todayOrders;
        public long todayPaidCent;
        public long todayRefundCent;
        public int todayNewUsers;
        public int onlineCounselors;
        public int onlineListeners;
        public final List<AdminTodoRow> certs = new ArrayList<>();
        public final List<AdminTodoRow> profiles = new ArrayList<>();
        public final List<AdminTodoRow> products = new ArrayList<>();
        public final List<AdminTodoRow> contents = new ArrayList<>();
        public final List<AdminTodoRow> withdrawals = new ArrayList<>();
        public final List<AdminTodoRow> refunds = new ArrayList<>();
        public final List<AdminTodoRow> dispatches = new ArrayList<>();

        public AdminTodoRow todo(long id, String title, LocalDateTime submitted, LocalDateTime deadline) {
            AdminTodoRow r = new AdminTodoRow();
            r.setId(id); r.setTitle(title); r.setSubmittedAt(submitted); r.setDeadlineAt(deadline);
            return r;
        }

        @Override public int countTodayOrders(LocalDateTime start, LocalDateTime end) { return todayOrders; }
        @Override public long sumTodayPaidCent(LocalDateTime start, LocalDateTime end) { return todayPaidCent; }
        @Override public long sumTodayRefundCent(LocalDateTime start, LocalDateTime end) { return todayRefundCent; }
        @Override public int countTodayNewUsers(LocalDateTime start, LocalDateTime end) { return todayNewUsers; }
        @Override public int countOnlineCounselors() { return onlineCounselors; }
        @Override public int countOnlineListeners() { return onlineListeners; }
        @Override public int countPendingCerts() { return certs.size(); }
        @Override public int countPendingProfileItems() { return profiles.size(); }
        @Override public int countPendingProducts() { return products.size(); }
        @Override public int countDraftContents() { return contents.size(); }
        @Override public int countPendingWithdrawals() { return withdrawals.size(); }
        @Override public int countPendingRefunds() { return refunds.size(); }
        @Override public int countAbnormalDispatches(LocalDateTime now) { return dispatches.size(); }
        @Override public List<AdminTodoRow> listPendingCerts(int limit) { return certs; }
        @Override public List<AdminTodoRow> listPendingProfileItems(int limit) { return profiles; }
        @Override public List<AdminTodoRow> listPendingProducts(int limit) { return products; }
        @Override public List<AdminTodoRow> listDraftContents(int limit) { return contents; }
        @Override public List<AdminTodoRow> listPendingWithdrawals(int limit) { return withdrawals; }
        @Override public List<AdminTodoRow> listPendingRefunds(int limit) { return refunds; }
        @Override public List<AdminTodoRow> listAbnormalDispatches(LocalDateTime now, int limit) { return dispatches; }
    }

    /** TK-043 用户/咨询师管理 Mapper 假实现：内存用户、咨询师、详情列表。 */
    public static final class AdminAccountMapperFake implements AdminAccountMapper {
        public final List<AdminAppUserRow> users = new ArrayList<>();
        public final Map<Long, List<Map<String, Object>>> userOrders = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> userAssessments = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> userEvaluations = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> userLogs = new LinkedHashMap<>();
        public final List<CounselorRow> counselors = new ArrayList<>();
        public final Map<Long, List<Map<String, Object>>> certBriefs = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> certs = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> profileItems = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> products = new LinkedHashMap<>();
        public final Map<Long, Integer> counselorOrderCounts = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> counselorOrders = new LinkedHashMap<>();
        public final Map<Long, Integer> evaluationCounts = new LinkedHashMap<>();
        public final Map<Long, Double> avgRatings = new LinkedHashMap<>();
        public final Map<Long, List<Map<String, Object>>> counselorEvaluations = new LinkedHashMap<>();
        public final Map<Long, Map<String, Object>> wallets = new LinkedHashMap<>();

        @Override public List<AdminAppUserRow> listUsers(String keyword, String status) {
            List<AdminAppUserRow> out = new ArrayList<>();
            for (AdminAppUserRow u : users) {
                if (status != null && !status.equals(u.getStatus())) continue;
                if (keyword != null && (u.getNickname() == null || !u.getNickname().contains(keyword))
                        && (u.getCity() == null || !u.getCity().contains(keyword))
                        && !String.valueOf(u.getId()).contains(keyword)) continue;
                out.add(u);
            }
            return out;
        }
        @Override public AdminAppUserRow findUserById(long id) {
            return users.stream().filter(u -> u.getId() == id).findFirst().orElse(null);
        }
        @Override public int updateUserStatus(long id, String status, String frozenReason) {
            AdminAppUserRow u = findUserById(id);
            if (u == null) return 0;
            u.setStatus(status); u.setFrozenReason(frozenReason);
            return 1;
        }
        @Override public List<Map<String, Object>> listOrdersByUser(long userId) { return userOrders.getOrDefault(userId, List.of()); }
        @Override public int countOrdersByUser(long userId) { return userOrders.getOrDefault(userId, List.of()).size(); }
        @Override public List<Map<String, Object>> listAssessmentsByUser(long userId) { return userAssessments.getOrDefault(userId, List.of()); }
        @Override public int countAssessmentsByUser(long userId) { return userAssessments.getOrDefault(userId, List.of()).size(); }
        @Override public List<Map<String, Object>> listEvaluationsByUser(long userId) { return userEvaluations.getOrDefault(userId, List.of()); }
        @Override public int countEvaluationsByUser(long userId) { return userEvaluations.getOrDefault(userId, List.of()).size(); }
        @Override public List<Map<String, Object>> listLoginLogsByUser(long userId) { return userLogs.getOrDefault(userId, List.of()); }
        @Override public List<CounselorRow> listCounselors(String certType, String accountStatus, int offset, int limit) {
            List<CounselorRow> filtered = new ArrayList<>();
            for (CounselorRow c : counselors) {
                if (accountStatus != null && !accountStatus.equals(c.getAccountStatus())) continue;
                if (certType != null && certBriefs.getOrDefault(c.getId(), List.of()).stream()
                        .noneMatch(m -> certType.equals(m.get("type")) && "APPROVED".equals(m.get("status")))) continue;
                filtered.add(c);
            }
            if (offset >= filtered.size()) return List.of();
            return new ArrayList<>(filtered.subList(offset, Math.min(filtered.size(), offset + limit)));
        }
        @Override public int countCounselors(String certType, String accountStatus) {
            return listCounselors(certType, accountStatus, 0, 1000).size();
        }
        @Override public CounselorRow findCounselorById(long id) {
            return counselors.stream().filter(c -> c.getId() == id).findFirst().orElse(null);
        }
        @Override public int updateCounselorStatus(long id, String status) {
            CounselorRow c = findCounselorById(id);
            if (c == null) return 0;
            c.setAccountStatus(status);
            return 1;
        }
        @Override public List<Map<String, Object>> listCertBrief(long counselorId) { return certBriefs.getOrDefault(counselorId, List.of()); }
        @Override public List<Map<String, Object>> listCerts(long counselorId) { return certs.getOrDefault(counselorId, List.of()); }
        @Override public List<Map<String, Object>> listProfileItems(long counselorId) { return profileItems.getOrDefault(counselorId, List.of()); }
        @Override public List<Map<String, Object>> listProducts(long counselorId) { return products.getOrDefault(counselorId, List.of()); }
        @Override public int countOrdersByCounselor(long counselorId) { return counselorOrderCounts.getOrDefault(counselorId, 0); }
        @Override public List<Map<String, Object>> listOrdersByCounselor(long counselorId) { return counselorOrders.getOrDefault(counselorId, List.of()); }
        @Override public int countEvaluationsByCounselor(long counselorId) { return evaluationCounts.getOrDefault(counselorId, 0); }
        @Override public double avgRatingByCounselor(long counselorId) { return avgRatings.getOrDefault(counselorId, 0d); }
        @Override public List<Map<String, Object>> listEvaluationsByCounselor(long counselorId) { return counselorEvaluations.getOrDefault(counselorId, List.of()); }
        @Override public Map<String, Object> findWalletByCounselor(long counselorId) { return wallets.get(counselorId); }
    }


    // ---------------------------------------------------------------- TK-044 审核队列假 Mapper

    public static final class AdminReviewMapperFake implements AdminReviewMapper {
        public final Map<String, AdminReviewItem> items = new LinkedHashMap<>();
        public final Map<String, List<Map<String, Object>>> history = new LinkedHashMap<>();
        public final Map<Long, ReviewTaskRow> tasks = new LinkedHashMap<>();
        public List<String> lastTargetTypes;
        public String lastStatus;
        public String lastId;

        public AdminReviewItem seed(AdminReviewItem r) {
            items.put(r.getId(), r);
            return r;
        }

        private List<AdminReviewItem> filtered(List<String> targetTypes, String reviewStatus, String id) {
            lastTargetTypes = targetTypes; lastStatus = reviewStatus; lastId = id;
            List<AdminReviewItem> out = new ArrayList<>();
            for (AdminReviewItem r : items.values()) {
                if (id != null && !id.equals(r.getId())) continue;
                if (reviewStatus != null && !reviewStatus.equals(r.getReviewStatus())) continue;
                if (targetTypes != null && !targetTypes.isEmpty() && !targetTypes.contains(r.getTargetType())) continue;
                out.add(r);
            }
            out.sort(Comparator.comparing(AdminReviewItem::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(AdminReviewItem::getId));
            return out;
        }

        @Override public List<AdminReviewItem> listReviews(List<String> targetTypes, String reviewStatus, String id,
                                                           int offset, int limit) {
            List<AdminReviewItem> all = filtered(targetTypes, reviewStatus, id);
            int from = Math.min(offset, all.size());
            int to = Math.min(from + limit, all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override public int countReviews(List<String> targetTypes, String reviewStatus, String id) {
            return filtered(targetTypes, reviewStatus, id).size();
        }

        @Override public AdminReviewItem findById(String id) {
            return items.get(id);
        }

        @Override public ReviewTaskRow findTask(long id) {
            return tasks.get(id);
        }

        @Override public List<Map<String, Object>> listHistory(String targetType, long bizId) {
            return history.getOrDefault(targetType + ":" + bizId, List.of());
        }
    }


    // ---------------------------------------------------------------- TK-045 测评管理假 Mapper

    public static final class AdminCatalogMapperFake implements AdminCatalogMapper {
        public final Map<Long, AssessmentDefinitionRow> assessments = new LinkedHashMap<>();

        @Override public List<AssessmentDefinitionRow> listAssessments(String status, int offset, int limit) {
            List<AssessmentDefinitionRow> all = new ArrayList<>();
            for (AssessmentDefinitionRow d : assessments.values()) {
                if (status != null && !status.equals(d.getStatus())) continue;
                all.add(d);
            }
            all.sort(Comparator.comparing(AssessmentDefinitionRow::getSort, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(AssessmentDefinitionRow::getId));
            int from = Math.min(offset, all.size());
            int to = Math.min(from + limit, all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override public int countAssessments(String status) {
            int n = 0;
            for (AssessmentDefinitionRow d : assessments.values()) if (status == null || status.equals(d.getStatus())) n++;
            return n;
        }

        @Override public AssessmentDefinitionRow findAssessment(long id) {
            return assessments.get(id);
        }

        @Override public int updateAssessmentStatus(long id, String status, String expected,
                                                    LocalDateTime now) {
            AssessmentDefinitionRow d = assessments.get(id);
            if (d == null || !expected.equals(d.getStatus())) return 0;
            d.setStatus(status); d.setUpdatedAt(now);
            return 1;
        }
    }
}
