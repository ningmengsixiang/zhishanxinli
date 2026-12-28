package com.ruoyi.zhishan.feedback;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.feedback.mapper.FeedbackMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/**
 * M11-TK056 意见反馈与关于我们：
 * - 反馈提交：意见反馈 / 投诉建议切换，内容必填（≤1000 字）、图片可选（≤9 张）、姓名/联系方式可选；
 *   复用 complaint_ticket（source_type=USER_FEEDBACK / USER_SUGGESTION，type=OTHER）+ ticket_event（SUBMIT/USER），
 *   进入管理端现有工单队列处理并回写状态/回复，用户可在反馈记录查看进度。
 * - 反馈记录：仅本人可见，按提交时间倒序分页（PAGE_SIZE=20），含状态、处理结果、官方回复与时间线。
 * - 关于我们：品牌 logo、版本号、品牌介绍、客服电话、工作日、注销账号入口与帮助入口。
 * 口径差异见 DCF-030；不新增 API-001 op / 固定错误码 / 审计枚举。
 */
public class FeedbackService {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY_STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    public static final int PAGE_SIZE = 20;
    public static final int MAX_CONTENT = 1000;
    public static final int MAX_IMAGES = 9;
    public static final String TYPE_FEEDBACK = "FEEDBACK";
    public static final String TYPE_COMPLAINT_SUGGESTION = "COMPLAINT_SUGGESTION";
    public static final List<String> TYPES = List.of(TYPE_FEEDBACK, TYPE_COMPLAINT_SUGGESTION);
    public static final String SOURCE_FEEDBACK = "USER_FEEDBACK";
    public static final String SOURCE_SUGGESTION = "USER_SUGGESTION";
    private static final Map<String, String> STATUS_LABELS = Map.of(
            "OPEN", "待处理", "PROCESSING", "处理中", "RESOLVED", "已解决", "REJECTED", "已驳回", "CLOSED", "已关闭");
    private static final Map<String, String> EVENT_LABELS = Map.of(
            "SUBMIT", "已提交", "ACCEPT", "已受理", "RESOLVE", "已解决", "REJECT", "已驳回", "CLOSE", "已关闭", "REPLY", "已回复");
    public static final String BRAND_NAME = "智善心理";
    public static final String BRAND_LOGO_URL = "/static/brand/zhishan-logo.png";
    public static final String BRAND_VERSION = "心理咨询 V1.0";
    public static final String BRAND_INTRO = "智善心理在线提供心理咨询、在线倾听、情绪自测、心理百科等一站式心理健康服务，连接专业咨询师与每一位需要陪伴的人。";
    public static final String SERVICE_PHONE = "0537-2215666";
    public static final String WORKDAYS = "工作日 9:00–17:00";

    private final FeedbackMapper mapper;
    private final Clock clock;
    private final long ticketFirstResponseHours;
    private final long ticketResolveHours;

    public FeedbackService(FeedbackMapper mapper, Clock clock, long ticketFirstResponseHours, long ticketResolveHours) {
        this.mapper = mapper;
        this.clock = clock;
        this.ticketFirstResponseHours = ticketFirstResponseHours;
        this.ticketResolveHours = ticketResolveHours;
    }

    // ------------------------------------------------------------ 提交

    @Transactional
    public Map<String, Object> submit(long userId, Map<String, Object> rawBody) {
        Map<String, Object> body = rawBody == null ? Map.of() : rawBody;
        String content = trimToNull(asString(body.get("content")));
        if (content == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "反馈内容不能为空");
        if (content.length() > MAX_CONTENT) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "反馈内容不能超过 " + MAX_CONTENT + " 字");
        }
        String type = feedbackType(body.get("type"));
        List<String> images = parseImages(body.get("images"));
        String name = trimToNull(asString(body.get("name")));
        if (name != null && name.length() > 50) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "姓名不能超过 50 字");
        }
        String contact = trimToNull(asString(body.get("contact")));
        if (contact != null && contact.length() > 100) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "联系方式不能超过 100 字");
        }
        if (name == null) {
            String nickname = mapper.findUserNickname(userId);
            name = trimToNull(nickname) == null ? "用户" : nickname;
        }
        LocalDateTime now = nowLocal();
        String attachments = images.isEmpty() ? null : JsonUtil.toJson(images);
        String sourceType = TYPE_FEEDBACK.equals(type) ? SOURCE_FEEDBACK : SOURCE_SUGGESTION;
        String title = TYPE_FEEDBACK.equals(type) ? "意见反馈" : "投诉建议";
        FeedbackTicketRow saved = null;
        for (int attempt = 0; attempt < 3 && saved == null; attempt++) {
            FeedbackTicketRow row = new FeedbackTicketRow();
            row.setTicketNo("FB" + now.format(DAY_STAMP) + randomHex(6));
            row.setUserId(userId);
            row.setSourceType(sourceType);
            row.setType("OTHER");
            row.setTitle(title);
            row.setContent(content);
            row.setAttachments(attachments);
            row.setContactName(name);
            row.setContactContact(contact);
            row.setStatus("OPEN");
            row.setSlaFirstResponseAt(now.plusHours(ticketFirstResponseHours));
            row.setSlaResolveAt(now.plusHours(ticketResolveHours));
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            try {
                mapper.insertFeedbackTicket(row);
                saved = row;
            } catch (DuplicateKeyException e) {
                if (attempt == 2) throw e;
            }
        }
        mapper.insertSubmitEvent(saved.getId(), userId, content, attachments, now);

        Map<String, Object> out = view(saved, mapper.listEvents(saved.getId()));
        out.put("success", true);
        out.put("message", "提交成功");
        return out;
    }

    // ------------------------------------------------------------ 反馈记录

    public Map<String, Object> list(long userId, String pageRaw) {
        int page = parsePage(pageRaw);
        int total = mapper.countByUser(userId);
        int offset = (page - 1) * PAGE_SIZE;
        List<Map<String, Object>> items = new ArrayList<>();
        for (FeedbackTicketRow row : mapper.listByUser(userId, offset, PAGE_SIZE)) {
            items.add(view(row, mapper.listEvents(row.getId())));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", offset + items.size() < total);
        return out;
    }

    public Map<String, Object> detail(long userId, String idRaw) {
        long id = parseId(idRaw, "反馈记录不存在");
        FeedbackTicketRow row = mapper.findOwned(id, userId);
        if (row == null) throw ApiException.hiddenNotFound();
        return view(row, mapper.listEvents(row.getId()));
    }

    // ------------------------------------------------------------ 关于我们

    public Map<String, Object> about(long userId) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("brandName", BRAND_NAME);
        out.put("logoUrl", BRAND_LOGO_URL);
        out.put("version", BRAND_VERSION);
        out.put("brandIntro", BRAND_INTRO);
        out.put("servicePhone", SERVICE_PHONE);
        out.put("workdays", WORKDAYS);
        out.put("workHours", Map.of("days", "工作日", "time", "9:00–17:00"));
        Map<String, Object> cancel = new LinkedHashMap<>();
        cancel.put("label", "注销您的账号");
        cancel.put("action", "OPEN_CANCEL_ACCOUNT");
        cancel.put("path", "/pages/account/cancel");
        cancel.put("endpoint", "POST /api/v1/app/users/me/cancel");
        cancel.put("confirmRequired", true);
        out.put("cancelAccountEntry", cancel);
        List<Map<String, Object>> help = new ArrayList<>();
        help.add(entry("HELP_CENTER", "帮助中心", "/pages/help/index", null));
        help.add(entry("CONTACT_SERVICE", "联系客服", "/pages/help/contact", SERVICE_PHONE));
        help.add(entry("FEEDBACK", "意见反馈", "/pages/feedback/index", null));
        help.add(entry("ABOUT_US", "关于我们", "/pages/about/index", null));
        out.put("helpEntries", help);
        out.put("versionNumber", "V1.0");
        out.put("generatedAt", iso(nowLocal()));
        return out;
    }

    private static Map<String, Object> entry(String key, String label, String path, String phone) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("path", path);
        if (phone != null) m.put("phone", phone);
        return m;
    }

    // ------------------------------------------------------------ 视图

    private Map<String, Object> view(FeedbackTicketRow r, List<FeedbackEventRow> events) {
        String feedbackType = SOURCE_SUGGESTION.equals(r.getSourceType()) ? TYPE_COMPLAINT_SUGGESTION : TYPE_FEEDBACK;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("feedbackId", r.getId());
        out.put("ticketId", r.getId());
        out.put("ticketNo", r.getTicketNo());
        out.put("type", feedbackType);
        out.put("typeLabel", TYPE_FEEDBACK.equals(feedbackType) ? "意见反馈" : "投诉建议");
        out.put("content", r.getContent());
        out.put("images", JsonUtil.toList(r.getAttachments()));
        out.put("name", r.getContactName());
        out.put("contactMasked", maskContact(r.getContactContact()));
        out.put("status", r.getStatus());
        out.put("statusLabel", STATUS_LABELS.getOrDefault(r.getStatus(), r.getStatus()));
        out.put("conclusion", r.getConclusion());
        out.put("reply", r.getReplyText());
        out.put("repliedAt", iso(r.getRepliedAt()));
        out.put("resolvedAt", iso(r.getResolvedAt()));
        out.put("closedAt", iso(r.getClosedAt()));
        out.put("createdAt", iso(r.getCreatedAt()));
        out.put("updatedAt", iso(r.getUpdatedAt()));
        out.put("slaFirstResponseAt", iso(r.getSlaFirstResponseAt()));
        out.put("slaResolveAt", iso(r.getSlaResolveAt()));
        out.put("progress", progress(r));
        List<Map<String, Object>> timeline = new ArrayList<>();
        for (FeedbackEventRow e : (events == null ? List.<FeedbackEventRow>of() : events)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("action", e.getAction());
            m.put("actionLabel", EVENT_LABELS.getOrDefault(e.getAction(), e.getAction()));
            m.put("operatorType", e.getOperatorType());
            m.put("operatorName", e.getOperatorName());
            m.put("content", e.getContent());
            m.put("attachments", JsonUtil.toList(e.getAttachments()));
            m.put("at", iso(e.getCreatedAt()));
            timeline.add(m);
        }
        out.put("timeline", timeline);
        return out;
    }

    private static List<Map<String, Object>> progress(FeedbackTicketRow r) {
        List<Map<String, Object>> steps = new ArrayList<>();
        steps.add(step("OPEN", "待处理", r.getCreatedAt()));
        if (r.getFirstRespondedAt() != null) steps.add(step("PROCESSING", "处理中", r.getFirstRespondedAt()));
        if (r.getResolvedAt() != null) {
            boolean rejected = "REJECTED".equals(r.getStatus());
            steps.add(step(rejected ? "REJECTED" : "RESOLVED", rejected ? "已驳回" : "已解决", r.getResolvedAt()));
        }
        if (r.getClosedAt() != null) steps.add(step("CLOSED", "已关闭", r.getClosedAt()));
        return steps;
    }

    private static Map<String, Object> step(String status, String label, LocalDateTime at) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", status);
        m.put("label", label);
        m.put("at", iso(at));
        return m;
    }

    // ------------------------------------------------------------ 校验与工具

    private static String feedbackType(Object raw) {
        String v = up(asString(raw));
        if (v == null) return TYPE_FEEDBACK;
        if ("COMPLAINT".equals(v) || "SUGGESTION".equals(v)) v = TYPE_COMPLAINT_SUGGESTION;
        if (!TYPES.contains(v)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 需为 FEEDBACK 或 COMPLAINT_SUGGESTION");
        }
        return v;
    }

    private static List<String> parseImages(Object raw) {
        if (raw == null) return List.of();
        List<String> items = new ArrayList<>();
        if (raw instanceof List<?> list) {
            if (list.size() > MAX_IMAGES) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片最多 " + MAX_IMAGES + " 张");
            }
            for (Object o : list) {
                String s = trimToNull(o == null ? null : String.valueOf(o));
                if (s == null || s.length() > 500) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片地址不合法（每条 1–500 字）");
                }
                items.add(s);
            }
            return items;
        }
        if (raw instanceof String str) {
            String s = trimToNull(str);
            if (s == null) return List.of();
            if (s.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片地址不能超过 500 字");
            return List.of(s);
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "images 需为字符串或字符串数组");
    }

    static String maskContact(String contact) {
        String s = trimToNull(contact);
        if (s == null) return null;
        if (s.length() <= 2) return "*".repeat(s.length());
        int at = s.indexOf('@');
        if (at > 1) {
            String local = s.substring(0, at);
            String domain = s.substring(at);
            return local.charAt(0) + "***" + local.charAt(local.length() - 1) + domain;
        }
        String digits = s.replaceAll("[^0-9]", "");
        if (digits.length() == 11) return s.replaceFirst("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
        if (digits.length() >= 7) {
            int keep = Math.min(3, digits.length() / 2);
            return s.substring(0, keep) + "***" + s.substring(s.length() - keep);
        }
        return s.charAt(0) + "***" + s.charAt(s.length() - 1);
    }

    private static int parsePage(String raw) {
        String s = trimToNull(raw);
        if (s == null) return 1;
        try {
            int page = Integer.parseInt(s);
            if (page < 1) throw new NumberFormatException("page < 1");
            return page;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "page 不合法");
        }
    }

    private static long parseId(String raw, String msg) {
        try {
            long id = Long.parseLong(raw == null ? "" : raw.trim());
            if (id <= 0) throw new NumberFormatException("id <= 0");
            return id;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, msg);
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static String asString(Object v) { return v == null ? null : String.valueOf(v); }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String up(String s) { return s == null ? null : s.trim().toUpperCase(Locale.ROOT); }

    private static String randomHex(int len) {
        String hex = UUID.randomUUID().toString().replace("-", "");
        return hex.substring(0, Math.min(len, hex.length())).toUpperCase(Locale.ROOT);
    }
}