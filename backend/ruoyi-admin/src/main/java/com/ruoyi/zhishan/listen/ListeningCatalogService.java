package com.ruoyi.zhishan.listen;

import com.ruoyi.zhishan.account.AccountProfileService;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.evaluation.OrderEvaluationService;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 倾听目录（TK-032；API-LISTEN-01 倾诉列表与筛选 / API-LISTEN-02 倾诉师详情与服务包；TC-026）。
 * 口径（DCF-010）：
 * - 可见倾听师：账号 ACTIVE + 姓名非空 + switch_listen=true + work_status ∈ {ONLINE, BUSY} + REAL_NAME/LISTENER 认证通过；
 *   仅 ONLINE 且存在上架服务包时 canInitiate=true（BUSY 展示「忙碌中」且不可发起）。
 * - 筛选：gender ∈ MALE/FEMALE；ageRange ∈ AccountProfileService.AGE_RANGES；specialties 多选（任一命中）；
 *   sort ∈ COMPREHENSIVE（默认：在线优先→评分→服务人次）/ PRICE_ASC / PRICE_DESC / RATING_DESC；
 *   cursor 形如 l:<offset>，分页 PAGE_SIZE=10。
 * - 卡片展示：头像/姓名/签名/签名标签/在线状态/响应率/服务人次/评分/城市/年龄段/学历/擅长/最低价与对应时长。
 */
public class ListeningCatalogService {
    public static final int PAGE_SIZE = 10;
    public static final String DEFAULT_SORT = "COMPREHENSIVE";
    private static final Map<String, String> CERT_LABELS = Map.of(
            "REAL_NAME", "实名认证",
            "LISTENER", "倾听师",
            "COUNSELOR", "心理咨询师",
            "SUPERVISOR", "督导师",
            "PSYCHIATRIST", "精神科医师",
            "PUBLIC_WELFARE", "公益咨询师");

    private final ListenMapper listenMapper;
    private final CounselorCertMapper certMapper;
    private final OrderEvaluationService evaluationService;
    private final Clock clock;

    public ListeningCatalogService(ListenMapper listenMapper, CounselorCertMapper certMapper,
                                   OrderEvaluationService evaluationService, Clock clock) {
        this.listenMapper = listenMapper;
        this.certMapper = certMapper;
        this.evaluationService = evaluationService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-LISTEN-01

    public Map<String, Object> list(String sortRaw, String genderRaw, String ageRangeRaw, String specialtiesRaw,
                                    String cursorRaw) {
        String sort = normalizeSort(sortRaw);
        String gender = normalizeGender(genderRaw);
        String ageRange = normalizeAgeRange(ageRangeRaw);
        List<String> specialties = parseSpecialties(specialtiesRaw);
        int offset = parseCursor(cursorRaw);

        ListeningQuery q = new ListeningQuery();
        q.setSort(sort);
        q.setGender(gender);
        q.setAgeRange(ageRange);
        q.setSpecialties(specialties);
        q.setOffset(offset);
        q.setLimit(PAGE_SIZE);

        long total = listenMapper.countListeningCounselors(q);
        List<CounselorRow> rows = listenMapper.searchListeningCounselors(q);
        List<Map<String, Object>> items = new ArrayList<>();
        for (CounselorRow c : rows) items.add(cardView(c));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("nextCursor", offset + items.size() < total ? "l:" + (offset + items.size()) : null);
        out.put("sort", sort);
        out.put("filters", Map.of("gender", gender == null ? "" : gender,
                "ageRange", ageRange == null ? "" : ageRange,
                "specialties", specialties));
        return out;
    }

    // ------------------------------------------------------------------ API-LISTEN-02

    public Map<String, Object> detail(long counselorId) {
        CounselorRow c = listenMapper.findListeningCounselor(counselorId);
        if (c == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "倾诉师不存在");
        List<ListeningPackageRow> packages = listenMapper.listOnSalePackages(counselorId);
        Map<String, Object> out = baseView(c, packages);
        out.put("bio", c.getBio());
        List<Map<String, Object>> pkgs = new ArrayList<>();
        for (ListeningPackageRow p : packages) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("packageId", p.getId());
            pm.put("name", p.getName());
            pm.put("priceCent", p.priceCentValue());
            pm.put("durationMin", p.durationMinValue());
            pm.put("isWelfare", p.welfare());
            pm.put("status", p.getStatus());
            pkgs.add(pm);
        }
        out.put("packages", pkgs);
        out.put("evaluations", evaluationService.list(counselorId, null));
        List<Map<String, Object>> certs = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (CounselorCertRow cert : certMapper.findByCounselor(counselorId)) {
            if (!"APPROVED".equals(cert.getStatus()) || !seen.add(cert.getType())) continue;
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("type", cert.getType());
            cm.put("label", CERT_LABELS.getOrDefault(cert.getType(), cert.getType()));
            cm.put("approvedAt", cert.getApprovedAt() == null ? null : cert.getApprovedAt().toString());
            certs.add(cm);
        }
        out.put("certificates", certs);
        return out;
    }

    // ------------------------------------------------------------------ 视图

    private Map<String, Object> cardView(CounselorRow c) {
        List<ListeningPackageRow> packages = listenMapper.listOnSalePackages(c.getId());
        return baseView(c, packages);
    }

    private Map<String, Object> baseView(CounselorRow c, List<ListeningPackageRow> packages) {
        boolean online = "ONLINE".equals(c.getWorkStatus());
        boolean hasPackage = packages != null && !packages.isEmpty();
        ListeningPackageRow cheapest = null;
        for (ListeningPackageRow p : packages == null ? List.<ListeningPackageRow>of() : packages) {
            if (cheapest == null || p.priceCentValue() < cheapest.priceCentValue()
                    || (p.priceCentValue() == cheapest.priceCentValue() && p.durationMinValue() < cheapest.durationMinValue())) {
                cheapest = p;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("counselorId", c.getId());
        m.put("name", c.getName());
        m.put("avatar", c.getAvatar());
        m.put("bio", c.getBio());
        m.put("workStatus", c.getWorkStatus());
        m.put("workStatusLabel", statusLabel(c.getWorkStatus()));
        m.put("canInitiate", online && hasPackage);
        m.put("gender", c.getGender());
        m.put("ageRange", c.getAgeRange());
        m.put("education", c.getEducation());
        m.put("city", c.getCity());
        m.put("yearsExp", c.getYearsExp());
        m.put("auditBadgeYear", c.getAuditBadgeYear());
        m.put("rating", c.getRating());
        m.put("serviceCount", parseInt(c.getServiceCount()));
        m.put("responseRate", responseRate(c.getId()));
        m.put("welfareCount", listenMapper.countWelfareCompleted(c.getId()));
        m.put("titleTags", parseJsonListValue(c.getTitleTags()));
        m.put("specialties", parseJsonListValue(c.getSpecialties()));
        m.put("tags", parseJsonListValue(c.getTags()));
        m.put("priceCent", cheapest == null ? null : cheapest.priceCentValue());
        m.put("durationMin", cheapest == null ? null : cheapest.durationMinValue());
        m.put("packageCount", packages == null ? 0 : packages.size());
        return m;
    }

    private Integer responseRate(long counselorId) {
        int accepted = listenMapper.countDispatchByCounselorAndStatus(counselorId, DispatchRecordRow.STATUS_ACCEPTED);
        int timeout = listenMapper.countDispatchByCounselorAndStatus(counselorId, DispatchRecordRow.STATUS_FAILED_TIMEOUT);
        int total = accepted + timeout;
        if (total == 0) return null;
        return (int) Math.round(accepted * 100.0 / total);
    }

    private static String statusLabel(String workStatus) {
        if ("ONLINE".equals(workStatus)) return "在线";
        if ("BUSY".equals(workStatus)) return "忙碌中";
        return "离线";
    }

    private static String normalizeSort(String raw) {
        if (raw == null || raw.isBlank()) return DEFAULT_SORT;
        String s = raw.trim();
        return switch (s) {
            case "综合排序", "推荐" -> DEFAULT_SORT;
            case "价格从低到高" -> "PRICE_ASC";
            case "价格从高到低" -> "PRICE_DESC";
            case "评分从高到低" -> "RATING_DESC";
            default -> {
                String up = s.toUpperCase(Locale.ROOT);
                if ("COMPREHENSIVE".equals(up) || "RECOMMEND".equals(up) || "DEFAULT".equals(up)) yield DEFAULT_SORT;
                if ("PRICE_ASC".equals(up) || "PRICE_DESC".equals(up) || "RATING_DESC".equals(up)) yield up;
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID,
                        "sort 仅支持 COMPREHENSIVE / PRICE_ASC / PRICE_DESC / RATING_DESC");
            }
        };
    }

    private static String normalizeGender(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if ("男".equals(raw.trim())) up = "MALE";
        if ("女".equals(raw.trim())) up = "FEMALE";
        if (!"MALE".equals(up) && !"FEMALE".equals(up)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "gender 仅支持 MALE / FEMALE");
        }
        return up;
    }

    private static String normalizeAgeRange(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if (!AccountProfileService.AGE_RANGES.contains(up)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "ageRange 不合法");
        }
        return up;
    }

    private static List<String> parseSpecialties(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String part : raw.split("[,，]")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            if (t.length() > 20) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "擅长方向单个标签不超过 20 字");
            if (!out.contains(t)) out.add(t);
        }
        if (out.size() > 10) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "擅长方向最多选择 10 个");
        return out;
    }

    private static int parseCursor(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String c = raw.trim();
        if (!c.startsWith("l:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int v = Integer.parseInt(c.substring(2));
            if (v < 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    /** 轻量 JSON 数组解析：仅支持字符串数组（titleTags/specialties/tags 均为 JSON 字符串数组）。 */
    public static List<String> parseJsonListValue(String json) {
        List<String> out = new ArrayList<>();
        if (json == null || json.isBlank()) return out;
        String s = json.trim();
        if (s.startsWith("[")) s = s.substring(1);
        if (s.endsWith("]")) s = s.substring(0, s.length() - 1);
        for (String part : s.split(",")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            if ((t.startsWith("\"") && t.endsWith("\"")) || (t.startsWith("'") && t.endsWith("'"))) {
                t = t.substring(1, t.length() - 1);
            }
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static Integer parseInt(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}