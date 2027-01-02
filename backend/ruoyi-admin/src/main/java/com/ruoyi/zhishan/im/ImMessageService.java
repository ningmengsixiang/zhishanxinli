package com.ruoyi.zhishan.im;

import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.notify.NotifyEventPublisher;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.safety.ContentSafetyService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/**
 * IM 消息服务（TK-023 消息收发与存储、TK-024 撤回 / 已读 / 未读、TK-025 会话守卫；API-SESSION-03 / 04 / 05 / 06）。
 * 口径（PRD 7.3 / SDD §5.3）：
 * - 文本：1–1000 字；图片：1–9 张（已上传 URL）；语音：1–60 秒（url + durationSec）；通话记录 / 订单卡片 / 系统提示仅系统可写。
 * - clientMsgId 为会话内唯一幂等键：同一 clientMsgId 重发返回首次结果（duplicate=true），不产生第二条消息。
 * - seq 为会话内服务端序号（MAX(seq)+1，唯一键 (session_id, seq) 兜底，冲突重试至多 3 次）。
 * - 撤回：仅发送者、2 分钟内（可配 zhishan.im.recall-minutes）、仅 TEXT / IMAGE / VOICE；撤回后原文保留在库、接口不再返回，
 *   对外展示「对方撤回了一条消息」，并在 state_transition_log 记审计（entity_type='MESSAGE'，SENT→RECALLED）。
 * - 发送守卫：参与方 → 只读（SESSION_READ_ONLY）→ 服务时段（订单会话仅 SERVING，否则 CALL_OUTSIDE_SERVICE；售前 OPEN 可发）。
 * - 售前私聊：用户侧每日每会话 TEXT 条数上限 dailyMessageLimit（默认 20，可配 zhishan.presale.daily-message-limit），超出 COMMON_RATE_LIMITED。
 */
public class ImMessageService {
    public static final int MAX_TEXT_LEN = 1000;
    public static final int MAX_IMAGES = 9;
    public static final int MAX_VOICE_SEC = 60;
    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 50;
    public static final String RECALLED_TEXT = "对方撤回了一条消息";
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final ImMapper mapper;
    private final SessionGuard guard;
    private final int recallMinutes;
    private final int presaleDailyLimit;
    private final Clock clock;
    /** M8 推送占位：新消息 → NEW_MESSAGE；默认 noop 兼容旧装配。 */
    private final NotifyEventPublisher events;
    /** TK-055 内容安全（文本敏感词 / 站外导流 / 危机干预）；旧单测构造可为 null（等价关闭）。 */
    private final ContentSafetyService safety;
    /** DCF-044 售前私聊自动回复（首次私聊回复 / 离线自动回复）；旧单测构造可为 null（关闭自动回复）。 */
    private final CounselorMapper counselorMapper;

    public ImMessageService(ImMapper mapper, SessionGuard guard, int recallMinutes, int presaleDailyLimit, Clock clock) {
        this(mapper, guard, recallMinutes, presaleDailyLimit, clock, NotifyEventPublisher.noop(), null);
    }

    public ImMessageService(ImMapper mapper, SessionGuard guard, int recallMinutes, int presaleDailyLimit, Clock clock,
                            NotifyEventPublisher events) {
        this(mapper, guard, recallMinutes, presaleDailyLimit, clock, events, null);
    }

    public ImMessageService(ImMapper mapper, SessionGuard guard, int recallMinutes, int presaleDailyLimit, Clock clock,
                            NotifyEventPublisher events, ContentSafetyService safety) {
        this(mapper, guard, recallMinutes, presaleDailyLimit, clock, events, safety, null);
    }

    public ImMessageService(ImMapper mapper, SessionGuard guard, int recallMinutes, int presaleDailyLimit, Clock clock,
                            NotifyEventPublisher events, ContentSafetyService safety, CounselorMapper counselorMapper) {
        this.mapper = mapper;
        this.guard = guard;
        this.recallMinutes = recallMinutes <= 0 ? 2 : recallMinutes;
        this.presaleDailyLimit = presaleDailyLimit <= 0 ? 20 : presaleDailyLimit;
        this.clock = clock;
        this.events = events == null ? NotifyEventPublisher.noop() : events;
        this.safety = safety;
        this.counselorMapper = counselorMapper;
    }

    public int recallMinutes() { return recallMinutes; }

    // ------------------------------------------------------------------ 发送消息（API-SESSION-04）

    @Transactional
    public Map<String, Object> send(long userId, long sessionId, Map<String, Object> body, String idemHeader) {
        Map<String, Object> in = body == null ? Map.of() : body;
        // 同会话并发发送串行化：首条语句锁 conversation 行（当前读），后续 MAX(seq) 基于最新已提交快照，seq 不重不漏。
        mapper.lockConversation(sessionId);
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow conv = p.conv();
        guard.requireSendable(conv);
        String clientMsgId = trimToNull(asString(in.get("clientMsgId")));
        if (clientMsgId == null) clientMsgId = trimToNull(idemHeader);
        if (clientMsgId == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少 clientMsgId");
        if (clientMsgId.length() > 128) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "clientMsgId 过长");

        ImMessageRow existing = mapper.findByClientMsgId(sessionId, clientMsgId);
        if (existing != null) return view(existing, true);

        Payload payload = parsePayload(in);
        ContentSafetyService.Screening screen = safety == null ? null : safety.screen(p.role(), payload.type(), payload.text());
        if (screen != null && screen.blocked()) {
            safety.recordBlocked(screen, sessionId, conv.getOrderId(), userId, p.role(), conv.getUserId(), payload.text());
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, screen.prompt());
        }
        LocalDateTime now = nowLocal();
        if (ImConversationRow.TYPE_PRESALE.equals(conv.getType()) && SessionGuard.ROLE_USER.equals(p.role())) {
            int sentToday = mapper.countUserTextSince(sessionId, userId, now.toLocalDate().atStartOfDay());
            if (sentToday >= presaleDailyLimit) {
                throw new ApiException(ErrorCode.COMMON_RATE_LIMITED,
                        "今日售前咨询消息已达上限（" + presaleDailyLimit + " 条），请明天再试或直接预约咨询");
            }
        }

        ImMessageRow row = null;
        for (int attempt = 0; attempt < 3 && row == null; attempt++) {
            ImMessageRow candidate = new ImMessageRow();
            candidate.setSessionId(sessionId);
            candidate.setSeq(mapper.maxSeq(sessionId) + 1);
            candidate.setSenderId(userId);
            candidate.setSenderRole(p.role());
            candidate.setType(payload.type());
            candidate.setContent(payload.stored());
            candidate.setClientMsgId(clientMsgId);
            candidate.setCreatedAt(now);
            try {
                mapper.insertMessage(candidate);
                row = candidate;
            } catch (DuplicateKeyException e) {
                // 同 clientMsgId 并发重发（重发幂等）或同 seq 并发写入（序号冲突重算）
                ImMessageRow dup = mapper.findByClientMsgId(sessionId, clientMsgId);
                if (dup != null) return view(dup, true);
                if (attempt == 2) throw e;
            }
        }
        if (row == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "消息发送失败，请重试");
        }
        mapper.touchConversation(sessionId, now);
        events.publish("NEW_MESSAGE", "MESSAGE", row.getId(),
                "{\"messageId\":" + row.getId() + ",\"sessionId\":" + sessionId + ",\"senderId\":" + userId + "}");
        maybeAutoReply(conv, p, now);
        Map<String, Object> out = view(row, false);
        if (screen != null && screen.crisis()) {
            long eventId = safety.record(screen, sessionId, conv.getOrderId(), userId, p.role(), row.getId(),
                    conv.getUserId(), payload.text());
            out.put("safety", safety.safetyView(eventId, screen, now));
            out.put("crisisCard", safety.crisisCardForSession(sessionId));
        }
        return out;
    }

    /** DCF-044：用户向咨询师发出售前私聊消息后，按咨询师设置写入一条自动回复（离线优先，其次首次私聊回复）。 */
    private void maybeAutoReply(ImConversationRow conv, SessionGuard.Participant p, LocalDateTime now) {
        if (counselorMapper == null || !ImConversationRow.TYPE_PRESALE.equals(conv.getType())
                || !SessionGuard.ROLE_USER.equals(p.role()) || conv.getCounselorId() == null) {
            return;
        }
        CounselorRow c = counselorMapper.findById(conv.getCounselorId());
        if (c == null || c.getUserId() == null) return;
        boolean offline = !"ONLINE".equalsIgnoreCase(c.getWorkStatus()) && !"BUSY".equalsIgnoreCase(c.getWorkStatus());
        String offlineReply = c.getOfflineReply() == null ? "" : c.getOfflineReply().trim();
        String firstReply = c.getFirstReply() == null ? "" : c.getFirstReply().trim();
        String reply = null;
        if (offline && !offlineReply.isEmpty()) {
            reply = offlineReply;
        } else if (!firstReply.isEmpty() && mapper.countBySenderRole(conv.getId(), SessionGuard.ROLE_COUNSELOR) == 0) {
            reply = firstReply;
        }
        if (reply == null) return;
        if (reply.length() > MAX_TEXT_LEN) reply = reply.substring(0, MAX_TEXT_LEN);
        String stored = JsonUtil.toJson(Map.of("text", reply));
        for (int attempt = 0; attempt < 3; attempt++) {
            ImMessageRow auto = new ImMessageRow();
            auto.setSessionId(conv.getId());
            auto.setSeq(mapper.maxSeq(conv.getId()) + 1);
            auto.setSenderId(c.getUserId());
            auto.setSenderRole(SessionGuard.ROLE_COUNSELOR);
            auto.setType(ImMessageRow.TYPE_TEXT);
            auto.setContent(stored);
            auto.setClientMsgId("auto-" + UUID.randomUUID());
            auto.setCreatedAt(now);
            try {
                mapper.insertMessage(auto);
                mapper.touchConversation(conv.getId(), now);
                return;
            } catch (DuplicateKeyException e) {
                if (attempt == 2) return;
            }
        }
    }

    // ------------------------------------------------------------------ 撤回消息（API-SESSION-05）

    @Transactional
    public Map<String, Object> recall(long userId, long messageId) {
        ImMessageRow msg = mapper.findMessage(messageId);
        if (msg == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "消息不存在");
        SessionGuard.Participant p = guard.requireParticipant(userId, msg.getSessionId());
        if (msg.getSenderId() == null || msg.getSenderId() != userId) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅可撤回自己发送的消息");
        }
        String type = msg.getType() == null ? "" : msg.getType();
        if (!ImMessageRow.TYPE_TEXT.equals(type) && !ImMessageRow.TYPE_IMAGE.equals(type)
                && !ImMessageRow.TYPE_VOICE.equals(type)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该类型消息不支持撤回");
        }
        LocalDateTime now = nowLocal();
        if (msg.getRecalledAt() == null) {
            if (msg.getCreatedAt() != null && now.isAfter(msg.getCreatedAt().plusMinutes(recallMinutes))) {
                throw new ApiException(ErrorCode.MESSAGE_RECALL_EXPIRED, "消息已超过撤回时间");
            }
            mapper.markRecalled(messageId, now);
            mapper.logRecall(messageId, userId, p.role(), now);
            msg.setRecalledAt(now);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("messageId", msg.getId());
        out.put("sessionId", msg.getSessionId());
        out.put("seq", msg.getSeq());
        out.put("recalled", true);
        out.put("recalledAt", iso(msg.getRecalledAt()));
        out.put("displayText", RECALLED_TEXT);
        return out;
    }

    // ------------------------------------------------------------------ 标记已读（API-SESSION-06）

    @Transactional
    public Map<String, Object> markRead(long userId, long sessionId, Object lastSeqRaw) {
        guard.requireParticipant(userId, sessionId);
        Integer lastSeq = asInt(lastSeqRaw);
        if (lastSeq == null || lastSeq < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "lastSeq 需为非负整数");
        int max = mapper.maxSeq(sessionId);
        int target = Math.min(lastSeq, max);
        LocalDateTime now = nowLocal();
        mapper.upsertRead(sessionId, userId, target, now);
        Integer effective = mapper.findLastReadSeq(sessionId, userId);
        int lastRead = effective == null ? target : Math.max(0, effective);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", sessionId);
        out.put("lastReadSeq", lastRead);
        out.put("unread", mapper.countUnread(sessionId, lastRead, userId));
        out.put("readAt", iso(now));
        return out;
    }

    // ------------------------------------------------------------------ 消息列表（API-SESSION-03）

    @Transactional(readOnly = true)
    public Map<String, Object> list(long userId, long sessionId, String cursorRaw, String limitRaw, String seqRaw) {
        guard.requireParticipant(userId, sessionId);
        int limit = DEFAULT_LIMIT;
        if (limitRaw != null && !limitRaw.isBlank()) {
            Integer parsed = asInt(limitRaw);
            if (parsed == null || parsed < 1 || parsed > MAX_LIMIT) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "limit 需为 1–" + MAX_LIMIT);
            }
            limit = parsed;
        }
        Integer afterSeq = null;
        if (seqRaw != null && !seqRaw.isBlank()) {
            afterSeq = asInt(seqRaw);
            if (afterSeq == null || afterSeq < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "seq 不合法");
        }

        int total = mapper.countMessages(sessionId);
        int latestSeq = mapper.maxSeq(sessionId);
        List<ImMessageRow> rows;
        boolean hasMore;
        if (afterSeq != null) {
            // 增量拉取：seq 之后的消息（升序），用于弱网重连补偿
            rows = mapper.listAfter(sessionId, afterSeq, limit);
            hasMore = !rows.isEmpty() && rows.get(rows.size() - 1).getSeq() < latestSeq;
        } else if (cursorRaw != null && !cursorRaw.isBlank()) {
            int beforeSeq = parseCursor(cursorRaw);
            rows = new ArrayList<>(mapper.listBefore(sessionId, beforeSeq, limit));
            Collections.reverse(rows);
            hasMore = !rows.isEmpty() && mapper.countBefore(sessionId, rows.get(0).getSeq()) > 0;
        } else {
            rows = new ArrayList<>(mapper.listLatest(sessionId, limit));
            Collections.reverse(rows);
            hasMore = !rows.isEmpty() && total > rows.size();
        }
        String nextCursor = (afterSeq == null && hasMore && !rows.isEmpty()) ? "m:" + rows.get(0).getSeq() : null;
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImMessageRow r : rows) items.add(view(r, false));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", sessionId);
        out.put("items", items);
        out.put("total", total);
        out.put("limit", limit);
        out.put("latestSeq", latestSeq);
        out.put("hasMore", hasMore);
        out.put("nextCursor", nextCursor);
        if (safety != null) {
            Map<String, Object> crisisCard = safety.crisisCardForSession(sessionId);
            if (crisisCard != null) out.put("crisisCard", crisisCard);
        }
        return out;
    }

    // ------------------------------------------------------------------ 视图 / 校验

    public static Map<String, Object> view(ImMessageRow m, boolean duplicate) {
        boolean recalled = m.getRecalledAt() != null;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("messageId", m.getId());
        out.put("sessionId", m.getSessionId());
        out.put("seq", m.getSeq());
        out.put("senderId", m.getSenderId());
        out.put("senderRole", m.getSenderRole());
        out.put("type", m.getType());
        out.put("recalled", recalled);
        out.put("content", recalled ? null : contentView(m));
        out.put("displayText", recalled ? RECALLED_TEXT : displayText(m));
        out.put("clientMsgId", m.getClientMsgId());
        out.put("createdAt", iso(m.getCreatedAt()));
        out.put("recalledAt", iso(m.getRecalledAt()));
        out.put("duplicate", duplicate);
        return out;
    }

    /** 会话列表最后一条消息摘要。 */
    public static Map<String, Object> brief(ImMessageRow m) {
        boolean recalled = m.getRecalledAt() != null;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("messageId", m.getId());
        out.put("seq", m.getSeq());
        out.put("type", m.getType());
        out.put("senderId", m.getSenderId());
        out.put("senderRole", m.getSenderRole());
        out.put("recalled", recalled);
        out.put("displayText", recalled ? RECALLED_TEXT : displayText(m));
        out.put("createdAt", iso(m.getCreatedAt()));
        return out;
    }

    public static String displayText(ImMessageRow m) {
        String type = m.getType() == null ? "" : m.getType();
        return switch (type) {
            case ImMessageRow.TYPE_TEXT -> m.getContent() == null ? "" : m.getContent();
            case ImMessageRow.TYPE_IMAGE -> "[图片]";
            case ImMessageRow.TYPE_VOICE -> "[语音]";
            case ImMessageRow.TYPE_CALL_RECORD -> "[通话记录]";
            case ImMessageRow.TYPE_ORDER_CARD -> "[订单卡片]";
            case ImMessageRow.TYPE_SYSTEM_TIP -> m.getContent() == null ? "" : m.getContent();
            default -> "";
        };
    }

    private static Map<String, Object> contentView(ImMessageRow m) {
        String type = m.getType() == null ? "" : m.getType();
        if (ImMessageRow.TYPE_TEXT.equals(type) || ImMessageRow.TYPE_SYSTEM_TIP.equals(type)) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("text", m.getContent());
            return c;
        }
        Map<String, Object> parsed = JsonUtil.toMap(m.getContent());
        if (parsed.isEmpty() && m.getContent() != null) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("text", m.getContent());
            return c;
        }
        return parsed;
    }

    private record Payload(String type, String stored, String text) {}

    private Payload parsePayload(Map<String, Object> body) {
        String type = asString(body.get("type"));
        type = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        Object content = body.get("content");
        switch (type) {
            case ImMessageRow.TYPE_TEXT -> {
                String text;
                if (content instanceof Map<?, ?> m) {
                    text = m.get("text") == null ? null : String.valueOf(m.get("text"));
                } else {
                    text = content == null ? null : String.valueOf(content);
                }
                text = text == null ? "" : text.trim();
                if (text.isEmpty() || text.length() > MAX_TEXT_LEN) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "消息内容需为 1–" + MAX_TEXT_LEN + " 字");
                }
                return new Payload(ImMessageRow.TYPE_TEXT, text, text);
            }
            case ImMessageRow.TYPE_IMAGE -> {
                if (!(content instanceof Map<?, ?> m)) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片消息需包含图片地址列表 urls");
                }
                Object raw = m.get("urls") != null ? m.get("urls") : m.get("images");
                if (!(raw instanceof List<?> list) || list.isEmpty() || list.size() > MAX_IMAGES) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片数量需为 1–" + MAX_IMAGES + " 张");
                }
                List<String> urls = new ArrayList<>();
                for (Object o : list) {
                    String u = o == null ? "" : String.valueOf(o).trim();
                    if (!validUrl(u)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "图片地址不合法");
                    urls.add(u);
                }
                Map<String, Object> stored = new LinkedHashMap<>();
                stored.put("urls", urls);
                return new Payload(ImMessageRow.TYPE_IMAGE, JsonUtil.toJson(stored), null);
            }
            case ImMessageRow.TYPE_VOICE -> {
                if (!(content instanceof Map<?, ?> m)) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "语音消息需包含 url 与 durationSec");
                }
                String url = m.get("url") == null ? "" : String.valueOf(m.get("url")).trim();
                if (!validUrl(url)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "语音地址不合法");
                Integer dur = asInt(m.get("durationSec"));
                if (dur == null || dur < 1 || dur > MAX_VOICE_SEC) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "语音时长需为 1–" + MAX_VOICE_SEC + " 秒");
                }
                Map<String, Object> stored = new LinkedHashMap<>();
                stored.put("url", url);
                stored.put("durationSec", dur);
                return new Payload(ImMessageRow.TYPE_VOICE, JsonUtil.toJson(stored), null);
            }
            default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "不支持的消息类型");
        }
    }

    private static boolean validUrl(String u) {
        return u != null && !u.isEmpty() && u.length() <= 512 && (u.startsWith("https://") || u.startsWith("http://"));
    }

    private static int parseCursor(String cursor) {
        String c = cursor == null ? "" : cursor.trim();
        if (!c.startsWith("m:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        Integer v = asInt(c.substring(2));
        if (v == null || v < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        return v;
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }

    static String asString(Object v) {
        if (v == null) return null;
        return String.valueOf(v);
    }

    static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    static Integer asInt(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        if (v instanceof Boolean) return null;
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}