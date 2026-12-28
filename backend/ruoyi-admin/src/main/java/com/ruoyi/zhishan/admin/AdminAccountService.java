package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.admin.mapper.AdminAccountMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorRow;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK043 用户与咨询师管理（API-ADMIN-04~08）：
 * - 用户列表脱敏（phoneMasked；不返回明文/密文/哈希）、keyword/phoneSuffix/status 筛选；用户详情聚合订单/测评/评价/登录日志；
 * - 冻结/解冻用户（USER_WRITE，必填原因码+说明，USER_FREEZE/USER_UNFREEZE 审计，冻结后用户登录被 AUTH_ACCOUNT_FROZEN 拦截）；
 * - 咨询师列表（certType/accountStatus 筛选、认证摘要）与详情（认证/档案/商品/订单/评价/钱包摘要 tabs）；
 * - 限制接单/解除/冻结/解冻（USER_WRITE，COUNSELOR_RESTRICT 审计含 subAction；RESTRICTED 不阻断既有订单履约，FROZEN 阻断咨询师端访问）。
 */
public class AdminAccountService {
    private static final int PAGE_SIZE = 20;
    private static final List<String> CERT_TYPES = List.of(
            "REAL_NAME", "PUBLIC_WELFARE", "LISTENER", "COUNSELOR", "SUPERVISOR", "PSYCHIATRIST");
    private static final List<String> USER_STATUSES = List.of("ACTIVE", "FROZEN");
    private static final List<String> COUNSELOR_STATUSES = List.of("ACTIVE", "RESTRICTED", "FROZEN");

    private final AdminService admin;
    private final AdminAccountMapper mapper;
    private final PhoneCipher phoneCipher;
    private final Clock clock;

    public AdminAccountService(AdminService admin, AdminAccountMapper mapper, PhoneCipher phoneCipher, Clock clock) {
        this.admin = admin;
        this.mapper = Objects.requireNonNull(mapper);
        this.phoneCipher = Objects.requireNonNull(phoneCipher);
        this.clock = Objects.requireNonNull(clock);
    }

    // ============================================================ 用户管理

    public Map<String, Object> listUsers(String keywordRaw, String phoneSuffixRaw, String statusRaw, String pageRaw) {
        admin.requirePermission("USER_READ");
        int page = parsePage(pageRaw);
        String keyword = trimToNull(keywordRaw);
        if (keyword != null && keyword.length() > 64) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "keyword 不能超过 64 字");
        String phoneSuffix = trimToNull(phoneSuffixRaw);
        if (phoneSuffix != null && !phoneSuffix.matches("\\d{4,11}")) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "phoneSuffix 不合法");
        }
        String status = up(statusRaw);
        if (status != null && !USER_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        List<AdminAppUserRow> rows = mapper.listUsers(keyword, status);
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (AdminAppUserRow r : rows) {
            String plain = plainPhone(r.getPhoneCipher());
            if (phoneSuffix != null && (plain == null || !plain.endsWith(phoneSuffix))) continue;
            filtered.add(userView(r, plain));
        }
        int total = filtered.size();
        int from = Math.min((page - 1) * PAGE_SIZE, total);
        int to = Math.min(from + PAGE_SIZE, total);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", new ArrayList<>(filtered.subList(from, to)));
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", to < total);
        return out;
    }

    public Map<String, Object> userDetail(long id) {
        admin.requirePermission("USER_READ");
        AdminAppUserRow row = mapper.findUserById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "用户不存在");
        String plain = plainPhone(row.getPhoneCipher());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", userView(row, plain));
        out.put("orders", pageBlock(mapper.countOrdersByUser(id), mapper.listOrdersByUser(id)));
        out.put("assessments", pageBlock(mapper.countAssessmentsByUser(id), mapper.listAssessmentsByUser(id)));
        out.put("evaluations", pageBlock(mapper.countEvaluationsByUser(id), mapper.listEvaluationsByUser(id)));
        out.put("loginLogs", mapper.listLoginLogsByUser(id));
        return out;
    }

    @Transactional
    public Map<String, Object> userStatus(long id, Map<String, Object> rawBody, String traceId) {
        admin.requirePermission("USER_WRITE");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String action = up(str(body.get("action")));
        if (!"FREEZE".equals(action) && !"UNFREEZE".equals(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String reasonCode = requireReason(body.get("reasonCode"), "reasonCode", 64);
        String reasonNote = requireReason(body.get("reasonNote"), "reasonNote", 255);
        AdminAppUserRow row = mapper.findUserById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "用户不存在");
        String before = row.getStatus() == null ? "ACTIVE" : row.getStatus();
        String after;
        if ("FREEZE".equals(action)) {
            if (!"ACTIVE".equals(before)) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "用户状态不允许该操作");
            after = "FROZEN";
            mapper.updateUserStatus(id, after, reasonCode + ":" + reasonNote);
        } else {
            if (!"FROZEN".equals(before)) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "用户状态不允许该操作");
            after = "ACTIVE";
            mapper.updateUserStatus(id, after, null);
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("reasonCode", reasonCode);
        detail.put("reasonNote", reasonNote);
        detail.put("before", before);
        detail.put("after", after);
        admin.recordAudit("FREEZE".equals(action) ? "USER_FREEZE" : "USER_UNFREEZE", "USER", String.valueOf(id),
                JsonUtil.toJson(detail), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", id);
        out.put("status", after);
        return out;
    }

    // ============================================================ 咨询师管理

    public Map<String, Object> listCounselors(String certTypeRaw, String accountStatusRaw, String pageRaw) {
        admin.requirePermission("COUNSELOR_READ");
        int page = parsePage(pageRaw);
        String certType = up(certTypeRaw);
        if (certType != null && !CERT_TYPES.contains(certType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "certType 不合法");
        }
        String accountStatus = up(accountStatusRaw);
        if (accountStatus != null && !COUNSELOR_STATUSES.contains(accountStatus)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "accountStatus 不合法");
        }
        int total = mapper.countCounselors(certType, accountStatus);
        int offset = (page - 1) * PAGE_SIZE;
        List<CounselorRow> rows = mapper.listCounselors(certType, accountStatus, offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (CounselorRow r : rows) items.add(counselorView(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + items.size() < total);
        return out;
    }

    public Map<String, Object> counselorDetail(long id) {
        admin.requirePermission("COUNSELOR_READ");
        CounselorRow row = mapper.findCounselorById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselor", counselorView(row));
        out.put("tabs", List.of("BASIC", "CERT", "PROFILE", "PRODUCT", "ORDER", "EVALUATION", "WALLET"));
        out.put("certs", mapper.listCerts(id));
        out.put("profileItems", mapper.listProfileItems(id));
        out.put("products", mapper.listProducts(id));
        out.put("orders", pageBlock(mapper.countOrdersByCounselor(id), mapper.listOrdersByCounselor(id)));
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("total", mapper.countEvaluationsByCounselor(id));
        ev.put("averageRating", mapper.avgRatingByCounselor(id));
        ev.put("items", mapper.listEvaluationsByCounselor(id));
        out.put("evaluations", ev);
        out.put("wallet", mapper.findWalletByCounselor(id));
        return out;
    }

    @Transactional
    public Map<String, Object> counselorRestrict(long id, Map<String, Object> rawBody, String traceId) {
        admin.requirePermission("USER_WRITE");
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String action = up(str(body.get("action")));
        if (action == null || !List.of("RESTRICT", "UNRESTRICT", "FREEZE", "UNFREEZE").contains(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String reasonCode = requireReason(body.get("reasonCode"), "reasonCode", 64);
        String reasonNote = requireReason(body.get("reasonNote"), "reasonNote", 255);
        CounselorRow row = mapper.findCounselorById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        String before = row.getAccountStatus() == null ? CounselorAccount.ACCOUNT_ACTIVE : row.getAccountStatus();
        String after = switch (action) {
            case "RESTRICT" -> {
                if (!CounselorAccount.ACCOUNT_ACTIVE.equals(before)) throw conflict();
                yield CounselorAccount.ACCOUNT_RESTRICTED;
            }
            case "UNRESTRICT" -> {
                if (!CounselorAccount.ACCOUNT_RESTRICTED.equals(before)) throw conflict();
                yield CounselorAccount.ACCOUNT_ACTIVE;
            }
            case "FREEZE" -> {
                if (CounselorAccount.ACCOUNT_FROZEN.equals(before)) throw conflict();
                yield CounselorAccount.ACCOUNT_FROZEN;
            }
            default -> { // UNFREEZE
                if (!CounselorAccount.ACCOUNT_FROZEN.equals(before)) throw conflict();
                yield CounselorAccount.ACCOUNT_ACTIVE;
            }
        };
        mapper.updateCounselorStatus(id, after);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("subAction", action);
        detail.put("reasonCode", reasonCode);
        detail.put("reasonNote", reasonNote);
        detail.put("before", before);
        detail.put("after", after);
        admin.recordAudit("COUNSELOR_RESTRICT", "COUNSELOR", String.valueOf(id), JsonUtil.toJson(detail), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", id);
        out.put("accountStatus", after);
        return out;
    }

    // ============================================================ helpers

    private static ApiException conflict() {
        return new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "咨询师账号状态不允许该操作");
    }

    private Map<String, Object> userView(AdminAppUserRow r, String plainPhone) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", r.getId());
        m.put("nickname", r.getNickname());
        m.put("avatar", r.getAvatar());
        m.put("gender", r.getGender());
        m.put("ageRange", r.getAgeRange());
        m.put("city", r.getCity());
        m.put("phoneMasked", mask(plainPhone));
        m.put("status", r.getStatus());
        m.put("frozenReason", r.getFrozenReason());
        m.put("lastLoginAt", r.getLastLoginAt());
        m.put("registeredAt", r.getRegisteredAt());
        return m;
    }

    private Map<String, Object> counselorView(CounselorRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("counselorId", r.getId());
        m.put("userId", r.getUserId());
        m.put("name", r.getName());
        m.put("avatar", r.getAvatar());
        m.put("gender", r.getGender());
        m.put("ageRange", r.getAgeRange());
        m.put("city", r.getCity());
        m.put("yearsExp", r.getYearsExp());
        m.put("education", r.getEducation());
        m.put("bio", r.getBio());
        m.put("rating", r.getRating());
        m.put("serviceCount", r.getServiceCount());
        m.put("workStatus", r.getWorkStatus());
        m.put("accountStatus", r.getAccountStatus() == null ? CounselorAccount.ACCOUNT_ACTIVE : r.getAccountStatus());
        m.put("certs", mapper.listCertBrief(r.getId()));
        return m;
    }

    private static Map<String, Object> pageBlock(int total, List<Map<String, Object>> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("items", items);
        return m;
    }

    private String plainPhone(String cipher) {
        if (cipher == null || cipher.isBlank()) return null;
        try {
            return phoneCipher.decrypt(cipher);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String mask(String plain) {
        if (plain == null || plain.length() < 7) return null;
        return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 4);
    }

    private static int parsePage(String raw) {
        if (raw == null || raw.isBlank()) return 1;
        try {
            int p = Integer.parseInt(raw.trim());
            if (p < 1) throw new NumberFormatException();
            return p;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private static String requireReason(Object raw, String field, int maxLen) {
        if (!(raw instanceof String s) || s.isBlank()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 不能为空");
        }
        String v = s.trim();
        if (v.length() > maxLen) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 不能超过 " + maxLen + " 字");
        }
        return v;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }

    private static String up(String v) {
        if (v == null) return null;
        String s = v.trim();
        return s.isEmpty() ? null : s.toUpperCase(Locale.ROOT);
    }
}
