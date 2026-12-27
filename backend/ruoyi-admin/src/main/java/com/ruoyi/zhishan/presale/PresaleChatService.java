package com.ruoyi.zhishan.presale;

import com.ruoyi.zhishan.catalog.CatalogRow;
import com.ruoyi.zhishan.catalog.CounselorCatalogService;
import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.presale.mapper.PresaleMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 售前私聊服务（TK-015 / API-PRESALE-01；PRD 7.2；TC-008「不可约仍可先聊聊」）。
 * - 售前私聊不绑订单、不计时、不计费；会话 type=PRESALE、status=OPEN、read_only=0。
 * - 发起会话受咨询师聊天设置 presaleEnabled 控制（关闭 → AUTH_FORBIDDEN）；同一用户与同一咨询师复用同一个 OPEN 会话。
 * - 消息发送与每日条数限制在本服务层实现（发送 HTTP 接口 API-SESSION-04 属 IM 模块 TK-022+，届时直接复用本服务）；
 *   用户侧每日每会话最多发送 dailyMessageLimit（默认 20）条文本，超出 → COMMON_RATE_LIMITED（PRD 7.2「频次与条数限制待确认」，默认值可配，见 DCF-005）。
 * - 会话只读 / 已结束 → SESSION_READ_ONLY；非参与方 → AUTH_FORBIDDEN。
 */
public final class PresaleChatService {
    public static final int MAX_TEXT_LEN = 1000;

    private final PresaleMapper presale;
    private final CounselorMapper counselors;
    private final CatalogMapper catalog;
    private final int dailyMessageLimit;
    private final Clock clock;

    public PresaleChatService(PresaleMapper presale, CounselorMapper counselors, CatalogMapper catalog,
                              int dailyMessageLimit, Clock clock) {
        this.presale = Objects.requireNonNull(presale);
        this.counselors = Objects.requireNonNull(counselors);
        this.catalog = Objects.requireNonNull(catalog);
        this.dailyMessageLimit = dailyMessageLimit <= 0 ? 20 : dailyMessageLimit;
        this.clock = Objects.requireNonNull(clock);
    }

    public int dailyMessageLimit() { return dailyMessageLimit; }

    /** API-PRESALE-01：获取或创建售前会话（出 conversationId）。 */
    public Map<String, Object> openSession(long userId, long counselorId) {
        CatalogRow visible = counselorId <= 0 ? null : catalog.findVisibleCounselor(counselorId);
        if (visible == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        if (visible.getUserId() != null && visible.getUserId() == userId) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "不能向自己发起售前私聊");
        }
        CounselorRow counselor = counselors.findById(counselorId);
        if (counselor == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        if (!CounselorRow.flagValue(counselor.getPresaleEnabled())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "该咨询师暂未开启售前私聊");
        }
        ConversationRow existing = presale.findPresale(userId, counselorId);
        LocalDateTime now = nowLocal();
        if (existing != null) {
            if (isReadOnly(existing)) {
                throw new ApiException(ErrorCode.SESSION_READ_ONLY, "会话已结束，仅可查看");
            }
            return view(existing, false, now);
        }
        ConversationRow row = new ConversationRow();
        row.setType(ConversationRow.TYPE_PRESALE);
        row.setUserId(userId);
        row.setCounselorId(counselorId);
        row.setStatus(ConversationRow.STATUS_OPEN);
        row.setReadOnly(false);
        row.setStartedAt(now);
        row.setVersion(0);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        presale.insertConversation(row);
        return view(presale.findConversation(row.getId()) == null ? row : presale.findConversation(row.getId()), true, now);
    }

    /**
     * 发送售前消息（服务层；IM 发送接口接入直接调用）：校验参与方、只读状态、文本长度与每日条数限制，seq 自增写入 message。
     */
    public Map<String, Object> sendMessage(long conversationId, long senderUserId, String content) {
        ConversationRow conv = presale.findConversation(conversationId);
        if (conv == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "会话不存在");
        String senderRole;
        if (conv.getUserId() != null && conv.getUserId() == senderUserId) {
            senderRole = MessageRow.ROLE_USER;
        } else {
            CounselorRow counselor = conv.getCounselorId() == null ? null : counselors.findById(conv.getCounselorId());
            if (counselor == null || counselor.getUserId() == null || counselor.getUserId() != senderUserId) {
                throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权执行该操作");
            }
            senderRole = MessageRow.ROLE_COUNSELOR;
        }
        if (isReadOnly(conv)) {
            throw new ApiException(ErrorCode.SESSION_READ_ONLY, "会话已结束，仅可查看");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() || text.length() > MAX_TEXT_LEN) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "消息内容需为 1–" + MAX_TEXT_LEN + " 字");
        }
        LocalDateTime now = nowLocal();
        LocalDate today = now.toLocalDate();
        LocalDateTime dayStart = today.atStartOfDay();
        int sentToday = 0;
        Integer remaining = null;
        if (MessageRow.ROLE_USER.equals(senderRole)) {
            sentToday = presale.countUserMessagesSince(conv.getId(), senderUserId, dayStart);
            if (sentToday >= dailyMessageLimit) {
                throw new ApiException(ErrorCode.COMMON_RATE_LIMITED,
                        "今日售前咨询消息已达上限（" + dailyMessageLimit + " 条），请明天再试或直接预约咨询");
            }
            remaining = dailyMessageLimit - sentToday - 1;
        }
        MessageRow msg = new MessageRow();
        msg.setSessionId(conv.getId());
        msg.setSeq(presale.maxSeq(conv.getId()) + 1);
        msg.setSenderId(senderUserId);
        msg.setSenderRole(senderRole);
        msg.setType(MessageRow.TYPE_TEXT);
        msg.setContent(text);
        msg.setCreatedAt(now);
        presale.insertMessage(msg);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("conversationId", conv.getId());
        out.put("messageId", msg.getId());
        out.put("seq", msg.getSeq());
        out.put("senderRole", senderRole);
        out.put("type", msg.getType());
        out.put("content", text);
        out.put("createdAt", now);
        out.put("dailyLimit", dailyMessageLimit);
        if (remaining != null) out.put("remainingToday", remaining);
        return out;
    }

    private Map<String, Object> view(ConversationRow conv, boolean created, LocalDateTime now) {
        int sentToday = conv.getUserId() == null ? 0
                : presale.countUserMessagesSince(conv.getId(), conv.getUserId(), now.toLocalDate().atStartOfDay());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("conversationId", conv.getId());
        out.put("type", conv.getType());
        out.put("status", conv.getStatus());
        out.put("readOnly", conv.getReadOnly());
        out.put("startedAt", conv.getStartedAt());
        out.put("created", created);
        out.put("dailyLimit", dailyMessageLimit);
        out.put("remainingToday", Math.max(0, dailyMessageLimit - sentToday));
        return out;
    }

    private static boolean isReadOnly(ConversationRow conv) {
        return Boolean.TRUE.equals(conv.getReadOnly())
                || ConversationRow.STATUS_ENDED.equals(conv.getStatus())
                || !ConversationRow.STATUS_OPEN.equals(conv.getStatus());
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), CounselorCatalogService.SHANGHAI);
    }
}