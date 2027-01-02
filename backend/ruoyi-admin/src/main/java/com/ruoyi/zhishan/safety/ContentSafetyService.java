package com.ruoyi.zhishan.safety;

import com.ruoyi.zhishan.admin.AdminTicketService;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.im.ImConversationRow;
import com.ruoyi.zhishan.im.SessionGuard;
import com.ruoyi.zhishan.safety.mapper.SafetyMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * TK-055 内容安全与消息留存（PRD 7.8 / 8.6、BDD-001-f-im-03 SC-041 / SC-042、API-SESSION-13）：
 * - 文本消息：危机高风险词（自伤 / 自杀）→ 放行消息 + 会话内危机干预热线卡片与求助入口 + 内容安全事件（OPEN）；
 *   站外联系方式（手机号 / 微信号 / QQ / 二维码 / 外链）与敏感词 → 拦截（400 COMMON_PARAM_INVALID，提示违规）+ 违规事件；
 *   开关 moderation.text 读取已发布配置 config_item，默认 true；图片 OCR / 语音转写默认关闭（未接入外部识别服务，开关口径与 7.3 配置表一致）。
 * - 用户投诉 / 举报（API-SESSION-13）：仅会话参与方可提交，复用 complaint_ticket / ticket_event（sourceType=USER_COMPLAINT / USER_REPORT，默认内容违规）。
 * - 留存清理：按 retention.months（默认 6，不少于 6 个月）清理超期 message / call_record；每日定时（zhishan.retention.cleanup-cron，默认 03:30）。
 * 兼容：保留 M0 骨架的纯内存 handle()/Result 口径（无参构造），供既有 SafetyAndCertTest / CoverageClosureTest 使用；
 * Spring 运行时使用带 SafetyMapper + SessionGuard 的完整实现。
 */
public class ContentSafetyService {
    private static final Logger log = LoggerFactory.getLogger(ContentSafetyService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter DAY_STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 兼容 M0 骨架常量（PRD 7.3 默认开关口径）。 */
    public static final String CRISIS_CARD = "危机干预热线卡片";
    public static final boolean DEFAULT_TEXT_WORD_FILTER = true;
    public static final boolean DEFAULT_IMAGE_OCR = false;
    public static final boolean DEFAULT_SPEECH_TRANSCRIPTION = false;
    public static final boolean DEFAULT_EXTERNAL_CONTACT = true;

    public static final String CONFIG_TEXT = "moderation.text";
    public static final String CONFIG_IMAGE_OCR = "moderation.image_ocr";
    public static final String CONFIG_VOICE_ASR = "moderation.voice_asr";
    public static final String CONFIG_RETENTION_MONTHS = "retention.months";
    public static final int MIN_RETENTION_MONTHS = 6;

    public static final String ACTION_CRISIS_CARD = "ALLOW_WITH_CRISIS_CARD";
    public static final String ACTION_BLOCK = "BLOCK";
    public static final String EVENT_OPEN = "OPEN";
    public static final String SOURCE_COMPLAINT = "USER_COMPLAINT";
    public static final String SOURCE_REPORT = "USER_REPORT";
    public static final List<String> COMPLAINT_SOURCES = List.of(SOURCE_COMPLAINT, SOURCE_REPORT);
    public static final int MAX_REASON_LEN = 500;
    public static final int MAX_EVIDENCE = 9;
    public static final int COMPLAINT_DAILY_LIMIT = 10;

    public static final String PROMPT_CRISIS = "我们注意到你提到了一些让人担心的话。你并不孤单，请及时联系危机干预热线或身边可信任的人。";
    public static final String PROMPT_OFF_SITE = "消息包含站外联系方式或导流内容，已被内容安全策略拦截，请勿引导站外交易或交换联系方式。";
    public static final String PROMPT_SENSITIVE = "消息包含不当内容，已被内容安全策略拦截，请文明沟通。";

    /** 一次文本筛查的结果（未命中返回 null）。 */
    public record Screening(String eventType, String ruleCode, String matchedText, String excerpt, String prompt) {
        public boolean crisis() { return ModerationLexicon.TYPE_CRISIS.equals(eventType); }
        public boolean blocked() { return !crisis(); }
    }

    /** 兼容 M0 骨架的无参单测结果口径；Spring 运行时使用上方 Screening + 数据库事件。 */
    public record Result(boolean delivered, boolean crisisCard, boolean blocked, String reason, boolean eventLogged) {}

    private final SafetyMapper mapper;
    private final SessionGuard guard;
    private final Clock clock;
    private final long ticketFirstResponseHours;
    private final long ticketResolveHours;
    private int events;
    private boolean crisisCardShown;

    /** 兼容 M0 骨架单测（无数据库/无事务代理）：handle() 仅做纯内存筛查计数。 */
    public ContentSafetyService() {
        this(null, null, Clock.systemUTC(), 24, 72);
    }

    public ContentSafetyService(SafetyMapper mapper, SessionGuard guard, Clock clock) {
        this(mapper, guard, clock, 24, 72);
    }

    public ContentSafetyService(SafetyMapper mapper, SessionGuard guard, Clock clock,
                                long ticketFirstResponseHours, long ticketResolveHours) {
        this.mapper = mapper;
        this.guard = guard;
        this.clock = clock;
        this.ticketFirstResponseHours = ticketFirstResponseHours <= 0 ? 24 : ticketFirstResponseHours;
        this.ticketResolveHours = ticketResolveHours <= 0 ? 72 : ticketResolveHours;
    }

    // ------------------------------------------------------------------ 兼容 M0 骨架（纯内存口径）

    public Result handle(String text) {
        Screening s = screen(null, "TEXT", text);
        if (s == null) return new Result(true, false, false, "", false);
        events++;
        if (s.crisis()) {
            crisisCardShown = true;
            return new Result(true, true, false, "", true);
        }
        return new Result(false, false, true, "请勿发送站外联系方式", true);
    }

    public int eventCount() { return events; }

    public boolean isCrisisCardShown() { return crisisCardShown; }

    // ------------------------------------------------------------------ 文本内容筛查

    /** 仅 TEXT 且 moderation.text=true 时生效；返回 null 表示通过。 */
    public Screening screen(String senderRole, String messageType, String text) {
        if (!"TEXT".equals(messageType) || text == null || text.isBlank()) return null;
        if (!textModerationEnabled()) return null;
        ModerationLexicon.Match match = ModerationLexicon.detect(text);
        if (match == null) return null;
        String prompt = match.crisis() ? PROMPT_CRISIS
                : (ModerationLexicon.TYPE_OFF_SITE.equals(match.eventType()) ? PROMPT_OFF_SITE : PROMPT_SENSITIVE);
        return new Screening(match.eventType(), match.ruleCode(), match.matchedText(), match.excerpt(), prompt);
    }

    public boolean textModerationEnabled() {
        if (mapper == null) return DEFAULT_TEXT_WORD_FILTER;
        return ModerationLexicon.bool(findConfig(CONFIG_TEXT), DEFAULT_TEXT_WORD_FILTER);
    }

    /** 已发布配置开关口径（与 PRD 7.3 / V17 默认值一致：text=true、image_ocr=false、voice_asr=false）。 */
    public Map<String, Object> moderationSwitches() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put(CONFIG_TEXT, textModerationEnabled());
        out.put(CONFIG_IMAGE_OCR, mapper == null ? DEFAULT_IMAGE_OCR : ModerationLexicon.bool(findConfig(CONFIG_IMAGE_OCR), DEFAULT_IMAGE_OCR));
        out.put(CONFIG_VOICE_ASR, mapper == null ? DEFAULT_SPEECH_TRANSCRIPTION : ModerationLexicon.bool(findConfig(CONFIG_VOICE_ASR), DEFAULT_SPEECH_TRANSCRIPTION));
        out.put(CONFIG_RETENTION_MONTHS, retentionMonths());
        return out;
    }

    // ------------------------------------------------------------------ 内容安全事件落库

    /** 放行类事件（危机干预卡片）：与消息写入同事务。 */
    @Transactional
    public long record(Screening s, long sessionId, Long orderId, long senderId, String senderRole,
                       Long messageId, Long targetUserId, String text) {
        return insertEvent(s, sessionId, orderId, senderId, senderRole, messageId, targetUserId, text);
    }

    /** 拦截类事件（站外导流 / 敏感词）：独立事务，外层抛出业务异常后事件仍保留供人工复核。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public long recordBlocked(Screening s, long sessionId, Long orderId, long senderId, String senderRole,
                              Long targetUserId, String text) {
        return insertEvent(s, sessionId, orderId, senderId, senderRole, null, targetUserId, text);
    }

    private long insertEvent(Screening s, long sessionId, Long orderId, long senderId, String senderRole,
                             Long messageId, Long targetUserId, String text) {
        LocalDateTime now = nowLocal();
        ContentSafetyEventRow row = new ContentSafetyEventRow();
        row.setSessionId(sessionId);
        row.setMessageId(messageId);
        row.setOrderId(orderId);
        row.setSenderId(senderId);
        row.setSenderRole(senderRole);
        row.setTargetUserId(targetUserId);
        row.setEventType(s.eventType());
        row.setRuleCode(s.ruleCode());
        row.setMatchedText(s.matchedText());
        row.setAction(s.crisis() ? ACTION_CRISIS_CARD : ACTION_BLOCK);
        row.setContentExcerpt(s.excerpt());
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("eventType", s.eventType());
        detail.put("ruleCode", s.ruleCode());
        detail.put("action", row.getAction());
        detail.put("senderRole", senderRole);
        detail.put("messageId", messageId);
        detail.put("prompt", s.prompt());
        row.setDetail(JsonUtil.toJson(detail));
        row.setStatus(EVENT_OPEN);
        row.setCreatedAt(now);
        mapper.insertEvent(row);
        return row.getId() == null ? 0L : row.getId();
    }

    /** 会话内最近一次危机干预卡片（无则 null；随消息列表返回，刷新后仍可见）。 */
    public Map<String, Object> crisisCardForSession(long sessionId) {
        if (mapper == null) return null;
        ContentSafetyEventRow event = mapper.findLatestCrisisEvent(sessionId);
        if (event == null) return null;
        return ModerationLexicon.crisisCard(event.getId(), iso(event.getCreatedAt()));
    }

    public Map<String, Object> safetyView(long eventId, Screening s, LocalDateTime at) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", s.eventType());
        out.put("ruleCode", s.ruleCode());
        out.put("action", s.crisis() ? ACTION_CRISIS_CARD : ACTION_BLOCK);
        out.put("eventId", eventId);
        out.put("prompt", s.prompt());
        out.put("createdAt", iso(at));
        if (s.crisis()) out.put("crisisCard", ModerationLexicon.crisisCard(eventId, iso(at)));
        return out;
    }

    // ------------------------------------------------------------------ 用户投诉 / 举报（API-SESSION-13）

    @Transactional
    public Map<String, Object> submitComplaint(long userId, long sessionId, Map<String, Object> body) {
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow conv = p.conv();
        Map<String, Object> in = body == null ? Map.of() : body;
        String reason = trimToNull(asString(in.get("reason")));
        if (reason == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写投诉或举报原因");
        if (reason.length() > MAX_REASON_LEN) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "投诉或举报原因不能超过 " + MAX_REASON_LEN + " 字");
        }
        List<String> evidence = parseEvidence(in.get("evidence"));
        String sourceType = up(trimToNull(asString(in.get("sourceType"))));
        if (sourceType == null) sourceType = SOURCE_COMPLAINT;
        if (!COMPLAINT_SOURCES.contains(sourceType)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "sourceType 不合法");
        }
        String type = up(trimToNull(asString(in.get("type"))));
        if (type == null) type = "CONTENT_VIOLATION";
        if (!AdminTicketService.TICKET_TYPES.contains(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
        }
        LocalDateTime now = nowLocal();
        if (mapper.countUserComplaintsSince(userId, now.minusHours(24)) >= COMPLAINT_DAILY_LIMIT) {
            throw new ApiException(ErrorCode.COMMON_RATE_LIMITED, "今日投诉或举报提交次数已达上限，请明天再试");
        }
        String attachments = evidence.isEmpty() ? null : JsonUtil.toJson(evidence);
        String title = SOURCE_REPORT.equals(sourceType) ? "会话举报" : "会话投诉";
        ComplaintTicketRow row = null;
        for (int attempt = 0; attempt < 3 && row == null; attempt++) {
            ComplaintTicketRow candidate = new ComplaintTicketRow();
            candidate.setTicketNo("TC" + now.format(DAY_STAMP) + randomHex(6));
            candidate.setUserId(userId);
            candidate.setSourceType(sourceType);
            candidate.setOrderId(conv.getOrderId());
            candidate.setSessionId(sessionId);
            candidate.setType(type);
            candidate.setTitle(title);
            candidate.setContent(reason);
            candidate.setAttachments(attachments);
            candidate.setStatus("OPEN");
            candidate.setSlaFirstResponseAt(now.plusHours(ticketFirstResponseHours));
            candidate.setSlaResolveAt(now.plusHours(ticketResolveHours));
            candidate.setCreatedAt(now);
            candidate.setUpdatedAt(now);
            try {
                mapper.insertComplaintTicket(candidate);
                row = candidate;
            } catch (DuplicateKeyException e) {
                if (attempt == 2) throw e;
            }
        }
        mapper.insertTicketEvent(row.getId(), userId, reason, attachments, now);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ticketId", row.getId());
        out.put("ticketNo", row.getTicketNo());
        out.put("sessionId", sessionId);
        out.put("orderId", row.getOrderId());
        out.put("sourceType", sourceType);
        out.put("sourceTypeLabel", SOURCE_REPORT.equals(sourceType) ? "用户举报" : "用户投诉");
        out.put("type", type);
        out.put("typeLabel", typeLabel(type));
        out.put("title", title);
        out.put("reason", reason);
        out.put("evidence", evidence);
        out.put("status", "OPEN");
        out.put("statusLabel", "待处理");
        out.put("createdAt", iso(now));
        out.put("slaFirstResponseAt", iso(row.getSlaFirstResponseAt()));
        out.put("slaResolveAt", iso(row.getSlaResolveAt()));
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("status", "OPEN");
        step.put("label", "待处理");
        step.put("at", iso(now));
        out.put("progress", List.of(step));
        return out;
    }

    private static List<String> parseEvidence(Object raw) {
        if (raw == null) return List.of();
        List<String> items = new ArrayList<>();
        if (raw instanceof List<?> list) {
            if (list.size() > MAX_EVIDENCE) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证据最多 " + MAX_EVIDENCE + " 条");
            }
            for (Object o : list) {
                String s = trimToNull(o == null ? null : String.valueOf(o));
                if (s == null || s.length() > 500) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证据内容不合法（每条 1–500 字）");
                }
                items.add(s);
            }
            return items;
        }
        if (raw instanceof String str) {
            String s = trimToNull(str);
            if (s == null) return List.of();
            if (s.length() > 500) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "证据内容不能超过 500 字");
            return List.of(s);
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "evidence 需为字符串或字符串数组");
    }

    private static String typeLabel(String type) {
        return switch (type) {
            case "SERVICE_ATTITUDE" -> "服务态度";
            case "FAKE_QUALIFICATION" -> "资质造假";
            case "CONTENT_VIOLATION" -> "内容违规";
            case "REFUND_DISPUTE" -> "退款纠纷";
            default -> "其他";
        };
    }

    // ------------------------------------------------------------------ 留存清理

    public int retentionMonths() {
        if (mapper == null) return MIN_RETENTION_MONTHS;
        String raw = findConfig(CONFIG_RETENTION_MONTHS);
        int months = MIN_RETENTION_MONTHS;
        if (raw != null && !raw.isBlank()) {
            try {
                months = Integer.parseInt(raw.trim());
            } catch (NumberFormatException ignored) {
                months = MIN_RETENTION_MONTHS;
            }
        }
        return Math.max(MIN_RETENTION_MONTHS, months);
    }

    /** 清理早于 retention.months 个月的 message / call_record；保留会话、订单与内容安全事件。 */
    @Transactional
    public Map<String, Object> cleanupRetention() {
        int months = retentionMonths();
        LocalDateTime now = nowLocal();
        LocalDateTime cutoff = now.minusMonths(months);
        int messages = mapper.deleteMessagesBefore(cutoff);
        int calls = mapper.deleteCallRecordsBefore(cutoff);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("retentionMonths", months);
        out.put("cutoff", iso(cutoff));
        out.put("messagesDeleted", messages);
        out.put("callRecordsDeleted", calls);
        out.put("executedAt", iso(now));
        return out;
    }

    @Scheduled(cron = "${zhishan.retention.cleanup-cron:0 30 3 * * *}")
    public void scheduledCleanup() {
        try {
            cleanupRetention();
        } catch (Exception e) {
            log.warn("retention cleanup failed: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------ 工具

    private String findConfig(String key) {
        try {
            return mapper == null ? null : mapper.findConfigValue(key);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }

    private static String asString(Object v) { return v == null ? null : String.valueOf(v); }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String up(String s) { return s == null ? null : s.trim().toUpperCase(Locale.ROOT); }

    private static String randomHex(int len) {
        String hex = java.util.UUID.randomUUID().toString().replace("-", "");
        return hex.substring(0, Math.min(len, hex.length())).toUpperCase(Locale.ROOT);
    }
}