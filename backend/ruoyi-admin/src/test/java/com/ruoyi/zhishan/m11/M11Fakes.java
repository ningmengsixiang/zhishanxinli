package com.ruoyi.zhishan.m11;

import com.ruoyi.zhishan.admin.AdminAuditLogRow;
import com.ruoyi.zhishan.admin.AdminRoleRow;
import com.ruoyi.zhishan.admin.AdminUserRow;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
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
}