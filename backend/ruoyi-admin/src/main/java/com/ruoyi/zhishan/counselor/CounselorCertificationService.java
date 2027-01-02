package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.pii.PhoneCipher;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 咨询师认证服务（TK-008；API-COUNSELOR-12-GET / POST；PRD 5.1；TC-044..047）。
 * - 六类认证：实名认证 REAL_NAME + 5 类职业认证 PUBLIC_WELFARE / LISTENER / COUNSELOR / SUPERVISOR / PSYCHIATRIST。
 * - 提交 → status=PENDING + 生成 review_task（biz_type=REAL_NAME_CERT / PROFESSIONAL_CERT）；
 *   驳回需原因码+说明（REVIEW_REASON_REQUIRED）；驳回后可重提，新记录 parent_id 关联原申请（TC-046）；
 *   审核决定用「WHERE status='PENDING'」乐观更新，重复审核返回 REVIEW_STATE_CONFLICT 且不再写 review_log（TC-047）。
 * - 未通过前不能上架商品 / 接收派单：canListProduct = canReceiveDispatch = 实名已通过 && 任一职业认证已通过（TC-044）。
 * - 实名身份证号不落明文：payload 仅存 idNumberCipher（AES-256-GCM）+ idNumberMasked。
 */
public final class CounselorCertificationService {
    public static final String STATUS_NONE = "NONE";
    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    private final CounselorAccountService accounts;
    private final CounselorCertMapper certs;
    private final ReviewMapper reviews;
    private final PhoneCipher phoneCipher;
    private final Clock clock;

    public CounselorCertificationService(CounselorAccountService accounts, CounselorCertMapper certs,
                                         ReviewMapper reviews, PhoneCipher phoneCipher, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.certs = Objects.requireNonNull(certs);
        this.reviews = Objects.requireNonNull(reviews);
        this.phoneCipher = Objects.requireNonNull(phoneCipher);
        this.clock = Objects.requireNonNull(clock);
    }

    /** 审核通过 / 驳回 / 未提交 的聚合状态（工作台与认证页共用）。 */
    public record CertState(boolean realNameVerified, boolean professionalVerified,
                            boolean canListProduct, boolean canReceiveDispatch) {}

    public CertState certState(long counselorId) {
        Map<CounselorCertType, CounselorCertRow> latest = latestByType(certs.findByCounselor(counselorId));
        boolean realName = isApproved(latest.get(CounselorCertType.REAL_NAME));
        boolean professional = false;
        for (CounselorCertType type : CounselorCertType.professionalTypes()) {
            if (isApproved(latest.get(type))) professional = true;
        }
        return new CertState(realName, professional, realName && professional, realName && professional);
    }

    /** API-COUNSELOR-12-GET：认证列表（可选 type 过滤）；无记录类型 status=NONE。 */
    public Map<String, Object> list(long userId, String typeFilter) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        CounselorCertType only = null;
        if (typeFilter != null && !typeFilter.isBlank()) {
            only = CounselorCertType.parse(typeFilter);
            if (only == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证类型不合法");
        }
        Map<CounselorCertType, CounselorCertRow> latest = latestByType(certs.findByCounselor(counselor.id()));
        List<Map<String, Object>> items = new ArrayList<>();
        for (CounselorCertType type : CounselorCertType.values()) {
            if (only != null && type != only) continue;
            items.add(view(type, latest.get(type)));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("certifications", items);
        out.put("summary", summary(latest));
        return out;
    }

    /** API-COUNSELOR-12-POST：提交实名 / 职业认证（body: {type, payload}）。 */
    public Map<String, Object> submit(long userId, Map<String, Object> req) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        Map<String, Object> body = req == null ? Map.of() : req;
        CounselorCertType type = CounselorCertType.parse(str(body.get("type")));
        if (type == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证类型不合法");
        Object rawPayload = body.get("payload");
        if (!(rawPayload instanceof Map<?, ?> rawMap) || rawMap.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料 payload 不能为空");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) rawMap;
        Map<String, Object> sanitized = type == CounselorCertType.REAL_NAME
                ? sanitizeRealName(payload) : sanitizeProfessional(payload);

        CounselorCertRow latest = certs.findLatest(counselor.id(), type.name());
        if (latest != null) {
            if (APPROVED.equals(latest.getStatus())) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该认证已通过，无需重复提交");
            }
            if (PENDING.equals(latest.getStatus())) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证审核中，请勿重复提交");
            }
        }
        Instant now = clock.instant();
        String payloadJson = JsonUtil.toJson(sanitized);
        if (payloadJson.length() > 16384) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料过大");
        }
        CounselorCertRow row = new CounselorCertRow();
        row.setCounselorId(counselor.id());
        row.setType(type.name());
        row.setStatus(PENDING);
        row.setPayload(payloadJson);
        row.setParentId(latest != null && REJECTED.equals(latest.getStatus()) ? latest.getId() : null);
        row.setNotified(0);
        row.setSubmittedAt(now);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        certs.insert(row);

        ReviewTaskRow task = new ReviewTaskRow();
        task.setTaskNo("RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        task.setBizType(type.reviewTarget().name());
        task.setBizId(row.getId());
        task.setSubmitterId(userId);
        task.setStatus(PENDING);
        task.setSnapshot(payloadJson);
        reviews.insertTask(task);

        Map<String, Object> out = view(type, row);
        out.put("summary", summary(latestByType(certs.findByCounselor(counselor.id()))));
        return out;
    }

    /** 审核通过（管理员 / 审核员动作；重复审核抛 REVIEW_STATE_CONFLICT，不写审核日志）。 */
    public Map<String, Object> approve(long certId, long adminId) {
        return decide(certId, adminId, APPROVED, null, null);
    }

    /** 驳回：原因码 + 说明必填（TC-046）。 */
    public Map<String, Object> reject(long certId, long adminId, String reasonCode, String reasonText) {
        if (reasonCode == null || reasonCode.isBlank() || reasonText == null || reasonText.isBlank()) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
        }
        return decide(certId, adminId, REJECTED, reasonCode.trim(), reasonText.trim());
    }

    private Map<String, Object> decide(long certId, long adminId, String decision, String reasonCode, String reasonText) {
        CounselorCertRow row = certs.findById(certId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证记录不存在");
        if (!PENDING.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        }
        CounselorCertType type = CounselorCertType.parse(row.getType());
        if (type == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证类型不合法");
        Instant now = clock.instant();
        int updated = certs.decide(certId, decision, reasonText, reasonCode,
                APPROVED.equals(decision) ? now : null, now, 1, now);
        if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该记录已被处理，请刷新");
        String bizType = type.reviewTarget().name();
        reviews.decideTask(bizType, certId, decision, adminId, reasonCode, reasonText, now);
        Long taskId = reviews.findLatestTaskId(bizType, certId);
        ReviewLogRow log = new ReviewLogRow();
        log.setTaskId(taskId == null ? 0L : taskId);
        log.setAction(decision);
        log.setAdminId(adminId);
        log.setReasonCode(reasonCode);
        log.setReasonText(reasonText);
        log.setBeforeSnapshot(JsonUtil.toJson(Map.of("certId", certId, "status", PENDING)));
        log.setAfterSnapshot(JsonUtil.toJson(Map.of("certId", certId, "status", decision)));
        log.setCreatedAt(now);
        reviews.insertLog(log);

        CounselorCertRow updatedRow = copy(row);
        updatedRow.setStatus(decision);
        updatedRow.setRejectReason(reasonText);
        updatedRow.setReasonCode(reasonCode);
        updatedRow.setApprovedAt(APPROVED.equals(decision) ? now : null);
        updatedRow.setReviewedAt(now);
        updatedRow.setNotified(1);
        updatedRow.setUpdatedAt(now);
        return view(type, updatedRow);
    }

    private Map<String, Object> summary(Map<CounselorCertType, CounselorCertRow> latest) {
        List<String> verified = new ArrayList<>();
        int pending = 0;
        int rejected = 0;
        for (CounselorCertType type : CounselorCertType.values()) {
            CounselorCertRow row = latest.get(type);
            if (row == null) continue;
            if (APPROVED.equals(row.getStatus())) verified.add(type.name());
            if (PENDING.equals(row.getStatus())) pending++;
            if (REJECTED.equals(row.getStatus())) rejected++;
        }
        boolean realNameVerified = verified.contains(CounselorCertType.REAL_NAME.name());
        boolean professionalVerified = verified.stream().anyMatch(v -> !CounselorCertType.REAL_NAME.name().equals(v));
        boolean can = realNameVerified && professionalVerified;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("verifiedTypes", verified);
        out.put("realNameVerified", realNameVerified);
        out.put("professionalVerified", professionalVerified);
        out.put("pendingCount", pending);
        out.put("rejectedCount", rejected);
        out.put("canListProduct", can);
        out.put("canReceiveDispatch", can);
        return out;
    }

    private Map<String, Object> view(CounselorCertType type, CounselorCertRow row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", type.name());
        out.put("label", type.label());
        out.put("professional", type.professional());
        if (row == null) {
            out.put("status", STATUS_NONE);
            out.put("recordId", null);
            out.put("payload", Map.of());
            out.put("rejectReason", null);
            out.put("rejectReasonCode", null);
            out.put("submittedAt", null);
            out.put("approvedAt", null);
            out.put("reviewedAt", null);
            out.put("parentId", null);
            out.put("notified", false);
            return out;
        }
        Map<String, Object> payload = JsonUtil.toMap(row.getPayload());
        payload.remove("idNumberCipher");
        out.put("status", row.getStatus());
        out.put("recordId", row.getId());
        out.put("payload", payload);
        out.put("rejectReason", row.getRejectReason());
        out.put("rejectReasonCode", row.getReasonCode());
        out.put("submittedAt", row.getSubmittedAt() == null ? null : row.getSubmittedAt().toString());
        out.put("approvedAt", row.getApprovedAt() == null ? null : row.getApprovedAt().toString());
        out.put("reviewedAt", row.getReviewedAt() == null ? null : row.getReviewedAt().toString());
        out.put("parentId", row.getParentId());
        out.put("notified", row.getNotified() != null && row.getNotified() == 1);
        return out;
    }

    private static Map<CounselorCertType, CounselorCertRow> latestByType(List<CounselorCertRow> rows) {
        Map<CounselorCertType, CounselorCertRow> latest = new LinkedHashMap<>();
        if (rows == null) return latest;
        for (CounselorCertRow row : rows) {
            CounselorCertType type = CounselorCertType.parse(row.getType());
            if (type != null) latest.put(type, row);
        }
        return latest;
    }

    private static boolean isApproved(CounselorCertRow row) {
        return row != null && APPROVED.equals(row.getStatus());
    }

    // ---------- payload 校验与脱敏 ----------

    private Map<String, Object> sanitizeRealName(Map<String, Object> payload) {
        String realName = requiredText(payload, "realName", "真实姓名", 30);
        if (realName.length() < 2) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "真实姓名需为 2-30 个字符");
        String idNumber = requiredText(payload, "idNumber", "身份证号", 18).toUpperCase();
        if (!isValidIdNumber(idNumber)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "身份证号格式不正确");
        }
        String idFrontUrl = requiredText(payload, "idFrontUrl", "身份证头像面", 255);
        String idBackUrl = requiredText(payload, "idBackUrl", "身份证国徽面", 255);
        Map<String, Object> sanitized = new LinkedHashMap<>();
        sanitized.put("realName", realName);
        sanitized.put("idNumberMasked", maskIdNumber(idNumber));
        sanitized.put("idNumberCipher", phoneCipher.encrypt(idNumber));
        sanitized.put("idFrontUrl", idFrontUrl);
        sanitized.put("idBackUrl", idBackUrl);
        if (payload.get("validFrom") != null) sanitized.put("validFrom", optionalText(payload.get("validFrom"), "有效期起", 20));
        if (payload.get("validTo") != null) sanitized.put("validTo", optionalText(payload.get("validTo"), "有效期止", 20));
        return sanitized;
    }

    private Map<String, Object> sanitizeProfessional(Map<String, Object> payload) {
        validateShape(payload, 0);
        List<String> images = validateImages(payload.get("certImages"));
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : payload.entrySet()) {
            if ("certImages".equals(e.getKey()) || e.getKey() == null) continue;
            sanitized.put(e.getKey(), e.getValue() == null ? null : normalizeScalar(e.getValue()));
        }
        sanitized.put("certImages", images);
        return sanitized;
    }

    private static List<String> validateImages(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty() || list.size() > 9) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请上传 1-9 张证书图片（certImages）");
        }
        List<String> urls = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String s) || s.isBlank() || s.length() > 255) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证书图片地址不合法");
            }
            urls.add(s.trim());
        }
        return urls;
    }

    private static void validateShape(Object value, int depth) {
        if (depth > 4) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料嵌套过深");
        if (value == null || value instanceof Number || value instanceof Boolean) return;
        if (value instanceof String s) {
            if (s.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料字段过长");
            return;
        }
        if (value instanceof List<?> list) {
            if (list.size() > 30) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料条目过多");
            for (Object o : list) validateShape(o, depth + 1);
            return;
        }
        if (value instanceof Map<?, ?> map) {
            if (map.size() > 40) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料字段过多");
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!(e.getKey() instanceof String) || ((String) e.getKey()).length() > 64) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料字段名不合法");
                }
                validateShape(e.getValue(), depth + 1);
            }
            return;
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "认证资料包含不支持的数据类型");
    }

    private static Object normalizeScalar(Object value) {
        if (value instanceof Double d && d == Math.rint(d) && !Double.isInfinite(d)) return d.longValue();
        return value;
    }

    private static String requiredText(Map<String, Object> payload, String key, String label, int max) {
        Object raw = payload.get(key);
        if (!(raw instanceof String s) || s.isBlank()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能为空");
        }
        String value = s.trim();
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        return value;
    }

    private static String optionalText(Object raw, String label, int max) {
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "格式不合法");
        String value = s.trim();
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        return value;
    }

    static boolean isValidIdNumber(String id) {
        if (id == null || !id.matches("\\d{17}[\\dX]")) return false;
        int[] weights = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
        char[] check = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
        int sum = 0;
        for (int i = 0; i < 17; i++) sum += (id.charAt(i) - '0') * weights[i];
        return check[sum % 11] == id.charAt(17);
    }

    private static String maskIdNumber(String id) {
        return id.substring(0, 3) + "***********" + id.substring(id.length() - 4);
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static CounselorCertRow copy(CounselorCertRow src) {
        CounselorCertRow row = new CounselorCertRow();
        row.setId(src.getId());
        row.setCounselorId(src.getCounselorId());
        row.setType(src.getType());
        row.setStatus(src.getStatus());
        row.setPayload(src.getPayload());
        row.setRejectReason(src.getRejectReason());
        row.setReasonCode(src.getReasonCode());
        row.setParentId(src.getParentId());
        row.setNotified(src.getNotified());
        row.setSubmittedAt(src.getSubmittedAt());
        row.setApprovedAt(src.getApprovedAt());
        row.setReviewedAt(src.getReviewedAt());
        row.setCreatedAt(src.getCreatedAt());
        row.setUpdatedAt(src.getUpdatedAt());
        return row;
    }
}