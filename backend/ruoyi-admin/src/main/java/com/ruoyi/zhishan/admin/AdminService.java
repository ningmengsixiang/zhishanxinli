package com.ruoyi.zhishan.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.zhishan.admin.mapper.AdminMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11 管理端底座服务（TK-041）：
 * API-ADMIN-01/02 登录/退出/当前管理员与权限菜单；API-ADMIN-30 审计日志查询；
 * API-ADMIN-31 管理员账号列表/新增/禁用；API-ADMIN-32 角色与权限矩阵查询/新增/编辑。
 * 本地验证码固定 8888（DCF-015）；连续失败 5 次锁定 15 分钟；口令 PBKDF2。
 */
@Service
public class AdminService {
    public static final String LOCAL_CAPTCHA = "8888";
    public static final int MAX_FAILED = 5;
    public static final int LOCK_MINUTES = 15;
    public static final int PAGE_SIZE = 20;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AdminMapper mapper;
    private final AdminTokenService tokens;
    private final Clock clock;

    public AdminService(AdminMapper mapper, AdminTokenService tokens, Clock clock) {
        this.mapper = mapper;
        this.tokens = tokens;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-ADMIN-01/02

    @Transactional(noRollbackFor = ApiException.class)
    public Map<String, Object> login(Map<String, Object> body, String traceId) {
        Map<String, Object> b = body == null ? Map.of() : body;
        String loginName = trim(b.get("loginName"));
        String password = b.get("password") == null ? null : String.valueOf(b.get("password"));
        String captcha = trim(b.get("captcha"));
        if (loginName == null || password == null || password.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "loginName/password 不能为空");
        }
        if (!LOCAL_CAPTCHA.equals(captcha)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "验证码错误");
        }
        LocalDateTime now = nowLocal();
        AdminUserRow admin = mapper.findAdminByLogin(loginName);
        if (admin == null) {
            mapper.insertLoginLog(loginName, false, now);
            audit(null, loginName, "LOGIN", "ADMIN", null, "{\"success\":false,\"reason\":\"unknown\"}", traceId);
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "账号或密码错误");
        }
        if ("DISABLED".equals(admin.getStatus())) {
            mapper.insertLoginLog(loginName, false, now);
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "账号已禁用");
        }
        if (admin.getLockedUntil() != null && admin.getLockedUntil().isAfter(now)) {
            mapper.insertLoginLog(loginName, false, now);
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "账号已锁定 15 分钟");
        }
        if (!AdminPasswordHasher.verify(password, admin.getPasswordHash())) {
            int failed = (admin.getFailedCount() == null ? 0 : admin.getFailedCount()) + 1;
            LocalDateTime lockedUntil = failed >= MAX_FAILED ? now.plusMinutes(LOCK_MINUTES) : null;
            mapper.updateLoginFailure(admin.getId(), failed, lockedUntil, now);
            mapper.insertLoginLog(loginName, false, now);
            audit(null, loginName, "LOGIN", "ADMIN", String.valueOf(admin.getId()),
                    "{\"success\":false,\"failedCount\":" + failed + "}", traceId);
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN,
                    failed >= MAX_FAILED ? "账号已锁定 15 分钟" : "账号或密码错误");
        }
        mapper.updateLoginSuccess(admin.getId(), now);
        mapper.insertLoginLog(loginName, true, now);
        String token = tokens.issue(admin.getId(), admin.getRoleCode());
        audit(admin.getId(), admin.getLoginName(), "LOGIN", "ADMIN", String.valueOf(admin.getId()),
                "{\"success\":true}", traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("adminToken", token);
        out.put("admin", adminView(admin, now));
        out.put("menus", menus(permissions(admin.getPermissions())));
        return out;
    }

    public Map<String, Object> me() {
        AdminUserRow admin = currentAdmin();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("admin", adminView(admin, nowLocal()));
        out.put("menus", menus(permissions(admin.getPermissions())));
        return out;
    }

    @Transactional
    public Map<String, Object> logout(String traceId) {
        AdminContextHolder.AdminContext ctx = AdminContextHolder.require();
        AdminUserRow admin = mapper.findAdminById(ctx.adminId());
        tokens.revoke(ctx.token());
        audit(ctx.adminId(), admin == null ? "admin" : admin.getLoginName(), "LOGOUT", "ADMIN",
                String.valueOf(ctx.adminId()), null, traceId);
        return Map.of("loggedOut", true);
    }

    // ------------------------------------------------------------------ API-ADMIN-30 审计日志

    public Map<String, Object> listAudits(String actionRaw, String adminNameRaw, String cursor) {
        requirePermission("AUDIT_READ");
        int offset = parseCursor(cursor, "a");
        String action = up(actionRaw);
        if (action != null && !isAuditAction(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String adminName = trim(adminNameRaw);
        int total = mapper.countAudits(action, adminName);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AdminAuditLogRow r : mapper.listAudits(action, adminName, offset, PAGE_SIZE)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("auditId", r.getId());
            m.put("adminId", r.getAdminId());
            m.put("adminName", r.getAdminName());
            m.put("action", r.getAction());
            m.put("targetType", r.getTargetType());
            m.put("targetId", r.getTargetId());
            m.put("detail", r.getDetail());
            m.put("traceId", r.getTraceId());
            m.put("createdAt", iso(r.getCreatedAt()));
            items.add(m);
        }
        return page(items, total, offset, "a");
    }

    // ------------------------------------------------------------------ API-ADMIN-31 管理员账号

    public Map<String, Object> listAdmins(String cursor) {
        requirePermission("ADMIN_READ");
        int offset = parseCursor(cursor, "u");
        int total = mapper.countAdmins();
        List<Map<String, Object>> items = new ArrayList<>();
        for (AdminUserRow a : mapper.listAdmins(offset, PAGE_SIZE)) items.add(adminView(a, nowLocal()));
        return page(items, total, offset, "u");
    }

    @Transactional
    public Map<String, Object> createAdmin(Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = requirePermission("ADMIN_WRITE");
        Map<String, Object> b = body == null ? Map.of() : body;
        String loginName = trim(b.get("loginName"));
        String password = b.get("password") == null ? null : String.valueOf(b.get("password"));
        String displayName = trim(b.get("displayName"));
        String roleCode = up(b.get("roleCode"));
        if (loginName == null || loginName.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "loginName 不合法");
        }
        if (password == null || password.length() < 8) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "password 至少 8 位");
        }
        if (displayName == null || displayName.length() > 64) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "displayName 不合法");
        }
        if (roleCode == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "roleCode 不能为空");
        AdminRoleRow role = mapper.findRoleByCode(roleCode);
        if (role == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "角色不存在");
        if (mapper.findAdminByLogin(loginName) != null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "登录名已存在");
        }
        LocalDateTime now = nowLocal();
        AdminUserRow row = new AdminUserRow();
        row.setLoginName(loginName);
        row.setPasswordHash(AdminPasswordHasher.hash(password));
        row.setDisplayName(displayName);
        row.setRoleId(role.getId());
        row.setStatus("ACTIVE");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        mapper.insertAdmin(row);
        AdminUserRow saved = mapper.findAdminById(row.getId());
        audit(ctx.adminId(), operatorName(ctx), "ROLE_UPDATE", "ADMIN", String.valueOf(saved.getId()),
                "{\"subAction\":\"ADMIN_CREATE\",\"loginName\":\"" + loginName + "\",\"roleCode\":\"" + roleCode + "\"}",
                traceId);
        return adminView(saved, now);
    }

    @Transactional
    public Map<String, Object> updateAdminStatus(long id, Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = requirePermission("ADMIN_WRITE");
        AdminUserRow admin = mapper.findAdminById(id);
        if (admin == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "管理员不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String status = up(b.get("status"));
        if (!"ACTIVE".equals(status) && !"DISABLED".equals(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        if (id == ctx.adminId() && "DISABLED".equals(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "不能禁用当前登录账号");
        }
        String reason = trim(b.get("reason"));
        if (reason != null && reason.length() > 255) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 255 字");
        }
        mapper.updateAdminStatus(id, status, nowLocal());
        audit(ctx.adminId(), operatorName(ctx), "ROLE_UPDATE", "ADMIN", String.valueOf(id),
                "{\"subAction\":\"ADMIN_STATUS\",\"status\":\"" + status + "\"}", traceId);
        return adminView(mapper.findAdminById(id), nowLocal());
    }

    // ------------------------------------------------------------------ API-ADMIN-32 角色与权限

    public Map<String, Object> listRoles(String cursor) {
        requirePermission("ADMIN_READ");
        int offset = parseCursor(cursor, "r");
        int total = mapper.countRoles();
        List<Map<String, Object>> items = new ArrayList<>();
        for (AdminRoleRow r : mapper.listRoles(offset, PAGE_SIZE)) items.add(roleView(r));
        return page(items, total, offset, "r");
    }

    @Transactional
    public Map<String, Object> createRole(Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = requirePermission("ROLE_WRITE");
        Map<String, Object> b = body == null ? Map.of() : body;
        String code = up(b.get("code"));
        String name = trim(b.get("name"));
        List<String> perms = parsePermissionsInput(b.get("permissions"));
        if (code == null || !code.matches("[A-Z][A-Z0-9_]{1,31}")) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "code 不合法");
        }
        if (name == null || name.length() > 64) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "name 不合法");
        if (mapper.findRoleByCode(code) != null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "角色编码已存在");
        LocalDateTime now = nowLocal();
        AdminRoleRow row = new AdminRoleRow();
        row.setCode(code); row.setName(name); row.setPermissions(writePermissions(perms));
        row.setCreatedAt(now); row.setUpdatedAt(now);
        mapper.insertRole(row);
        audit(ctx.adminId(), operatorName(ctx), "ROLE_UPDATE", "ROLE", String.valueOf(row.getId()),
                "{\"subAction\":\"ROLE_CREATE\",\"code\":\"" + code + "\"}", traceId);
        return roleView(mapper.findRoleById(row.getId()));
    }

    @Transactional
    public Map<String, Object> updateRolePermissions(long id, Map<String, Object> body, String traceId) {
        AdminContextHolder.AdminContext ctx = requirePermission("ROLE_WRITE");
        AdminRoleRow role = mapper.findRoleById(id);
        if (role == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "角色不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        if (!b.containsKey("permissions")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "permissions 不能为空");
        List<String> perms = parsePermissionsInput(b.get("permissions"));
        LocalDateTime now = nowLocal();
        mapper.updateRolePermissions(id, writePermissions(perms), now);
        audit(ctx.adminId(), operatorName(ctx), "ROLE_UPDATE", "ROLE", String.valueOf(id),
                "{\"subAction\":\"ROLE_PERMISSIONS\",\"code\":\"" + role.getCode() + "\"}", traceId);
        return roleView(mapper.findRoleById(id));
    }

    // ------------------------------------------------------------------ helpers

    public AdminContextHolder.AdminContext requirePermission(String permission) {
        AdminContextHolder.AdminContext ctx = AdminContextHolder.require();
        AdminUserRow admin = mapper.findAdminById(ctx.adminId());
        if (admin == null || !"ACTIVE".equals(admin.getStatus())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
        }
        List<String> perms = permissions(admin.getPermissions());
        if (!perms.contains("*") && !perms.contains(permission)) {
            // TC-ADMIN-02/12：管理端无权限访问接口统一 404，不返回资源信息、不暴露对象/接口存在（沿用固定错误码，不新增 NOT_FOUND 码）。
            throw ApiException.hiddenNotFound();
        }
        return ctx;
    }

    /** 业务管理服务写管理端审计（记录当前登录管理员；TK-043 起复用）。 */
    public void recordAudit(String action, String targetType, String targetId, String detail, String traceId) {
        AdminContextHolder.AdminContext ctx = AdminContextHolder.require();
        AdminUserRow admin = mapper.findAdminById(ctx.adminId());
        audit(ctx.adminId(), admin == null ? "admin" : admin.getLoginName(), action, targetType, targetId, detail, traceId);
    }

    /** 当前登录管理员是否具备某权限点（用于工作台按权限裁剪指标/待办/入口，TK-042）。 */
    public boolean hasPermission(String permission) {
        AdminContextHolder.AdminContext ctx = AdminContextHolder.require();
        AdminUserRow admin = mapper.findAdminById(ctx.adminId());
        if (admin == null || !"ACTIVE".equals(admin.getStatus())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
        }
        List<String> perms = permissions(admin.getPermissions());
        return perms.contains("*") || perms.contains(permission);
    }

    private AdminUserRow currentAdmin() {
        AdminContextHolder.AdminContext ctx = AdminContextHolder.require();
        AdminUserRow admin = mapper.findAdminById(ctx.adminId());
        if (admin == null || !"ACTIVE".equals(admin.getStatus())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
        }
        return admin;
    }

    private String operatorName(AdminContextHolder.AdminContext ctx) {
        AdminUserRow a = mapper.findAdminById(ctx.adminId());
        return a == null ? "admin" : a.getLoginName();
    }

    private Map<String, Object> adminView(AdminUserRow a, LocalDateTime now) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("adminId", a.getId());
        m.put("loginName", a.getLoginName());
        m.put("displayName", a.getDisplayName());
        m.put("roleCode", a.getRoleCode());
        m.put("roleName", a.getRoleName());
        m.put("status", a.getStatus());
        m.put("permissions", permissions(a.getPermissions()));
        m.put("lastLoginAt", iso(a.getLastLoginAt()));
        m.put("locked", a.getLockedUntil() != null && a.getLockedUntil().isAfter(now));
        m.put("createdAt", iso(a.getCreatedAt()));
        m.put("updatedAt", iso(a.getUpdatedAt()));
        return m;
    }

    private Map<String, Object> roleView(AdminRoleRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("roleId", r.getId());
        m.put("code", r.getCode());
        m.put("name", r.getName());
        m.put("permissions", permissions(r.getPermissions()));
        m.put("createdAt", iso(r.getCreatedAt()));
        m.put("updatedAt", iso(r.getUpdatedAt()));
        return m;
    }

    private Map<String, Object> page(List<Map<String, Object>> items, int total, int offset, String prefix) {
        int nextOffset = offset + items.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? prefix + ":" + nextOffset : null);
        return out;
    }

    private List<String> menus(List<String> perms) {
        List<String> menus = new ArrayList<>();
        boolean all = perms.contains("*");
        if (all || perms.contains("DASHBOARD_READ")) menus.add("工作台");
        if (all || perms.contains("USER_READ")) menus.add("用户管理");
        if (all || perms.contains("COUNSELOR_READ")) menus.add("咨询师管理");
        if (all || perms.contains("REVIEW_READ")) menus.add("审核队列");
        if (all || perms.contains("CONTENT_READ")) menus.add("内容与运营位");
        if (all || perms.contains("ASSESSMENT_READ")) menus.add("测评管理");
        if (all || perms.contains("ORDER_READ")) menus.add("订单管理");
        if (all || perms.contains("TICKET_READ")) menus.add("投诉工单");
        if (all || perms.contains("WITHDRAWAL_READ")) menus.add("提现审核");
        if (all || perms.contains("CONFIG_READ")) menus.add("系统配置");
        if (all || perms.contains("AUDIT_READ")) menus.add("审计日志");
        if (all || perms.contains("ADMIN_READ")) menus.add("管理员与角色");
        return menus;
    }

    private List<String> permissions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return JSON.readValue(json, new TypeReference<List<String>>() { });
        } catch (Exception e) {
            throw new ApiException(ErrorCode.SYSTEM_INTERNAL_ERROR, "角色权限配置异常");
        }
    }

    private List<String> parsePermissionsInput(Object raw) {
        if (!(raw instanceof List<?> list)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "permissions 需为数组");
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            if (o == null) continue;
            String p = String.valueOf(o).trim().toUpperCase(Locale.ROOT);
            if (!p.isEmpty() && !out.contains(p)) out.add(p);
        }
        if (out.size() > 64) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "permissions 数量过多");
        return out;
    }

    private String writePermissions(List<String> perms) {
        try {
            return JSON.writeValueAsString(perms);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.SYSTEM_INTERNAL_ERROR, "角色权限序列化失败");
        }
    }

    private boolean isAuditAction(String action) {
        try {
            com.ruoyi.zhishan.common.enums.AdminAuditAction.valueOf(action);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void audit(Long adminId, String adminName, String action, String targetType, String targetId,
                       String detail, String traceId) {
        AdminAuditLogRow row = new AdminAuditLogRow();
        row.setAdminId(adminId); row.setAdminName(adminName); row.setAction(action);
        row.setTargetType(targetType); row.setTargetId(targetId); row.setDetail(detail);
        row.setTraceId(traceId); row.setCreatedAt(nowLocal());
        mapper.insertAudit(row);
    }

    private int parseCursor(String cursor, String prefix) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        String head = prefix + ":";
        if (!c.startsWith(head)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int v = Integer.parseInt(c.substring(head.length()));
            if (v < 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    private LocalDateTime nowLocal() { return LocalDateTime.ofInstant(clock.instant(), SHANGHAI); }

    private String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }

    private String trim(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private String up(Object v) {
        String s = trim(v);
        return s == null ? null : s.toUpperCase(Locale.ROOT);
    }
}