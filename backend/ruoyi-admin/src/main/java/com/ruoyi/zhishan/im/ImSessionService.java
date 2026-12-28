package com.ruoyi.zhishan.im;

import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.im.mapper.ImMapper;
import com.ruoyi.zhishan.order.OrderAppointmentRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.OrderService;
import com.ruoyi.zhishan.order.OrderSnapshotRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.serving.ServiceTimerService;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * IM 会话查询服务（TK-022 会话模型与创建 / TK-024 会话列表与未读数 / TK-025 会话守卫；
 * API-SESSION-01 会话列表与未读数、API-SESSION-02 会话详情与状态）。
 * - 会话列表：当前账号作为用户（conversation.user_id）与咨询师（counselor_id = 本人咨询师档案）的全部会话；
 *   type 过滤 ORDER / PRESALE（ALL 或缺省不过滤）；cursor 形如 s:<offset>，PAGE_SIZE=20（SDD §5.3 示例 pageSize=20）。
 * - 会话项 / 详情字段：sessionId、type、title/avatar/peer、status、readOnly、remainingSec、unread、lastMessage、
 *   order 摘要（订单号 / 状态 / 方式 / 商品名 / 最近预约）、inputEnabled 与 inputDisabledReason、viewerRole。
 * - remainingSec：订单会话 SERVING 且 startedAt 非空时 = max(0, base + extra − 已用秒数)（读取 conversation.base_duration_sec /
 *   extra_duration_sec，base 缺省回退订单快照 duration_min×60）；PENDING 尚未开始为 null；ENDED/只读为 0；售前私聊恒为 null。
 * - 会话守卫由 {@link SessionGuard} 统一实现；列表只返回参与方会话，详情非参与方 403 AUTH_FORBIDDEN。
 */
public class ImSessionService {
    public static final int PAGE_SIZE = 20;
    private static final int MAX_SCAN = 500;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final ImMapper mapper;
    private final SessionGuard guard;
    private final CounselorMapper counselors;
    private final UserStore users;
    private final OrderMapper orders;
    private final int recallMinutes;
    private final ServiceTimerService timer;
    private final Clock clock;

    public ImSessionService(ImMapper mapper, SessionGuard guard, CounselorMapper counselors, UserStore users,
                            OrderMapper orders, int recallMinutes, Clock clock) {
        this(mapper, guard, counselors, users, orders, recallMinutes, null, clock);
    }

    public ImSessionService(ImMapper mapper, SessionGuard guard, CounselorMapper counselors, UserStore users,
                            OrderMapper orders, int recallMinutes, ServiceTimerService timer, Clock clock) {
        this.mapper = mapper;
        this.guard = guard;
        this.counselors = counselors;
        this.users = users;
        this.orders = orders;
        this.recallMinutes = recallMinutes <= 0 ? 2 : recallMinutes;
        this.timer = timer;
        this.clock = clock;
    }

    /** 订单会话读取前懒校验（到达预约时间自动开始 / 到期自动结束，SDD §7）；未装配计时器时跳过。 */
    private void refresh(ImConversationRow c) {
        if (timer != null && c != null && ImConversationRow.TYPE_ORDER.equals(c.getType())) timer.refresh(c);
    }

    // ------------------------------------------------------------------ 会话列表（API-SESSION-01）

    @Transactional
    public Map<String, Object> list(long userId, String typeRaw, String cursorRaw) {
        String type = normalizeType(typeRaw);
        int offset = parseOffset(cursorRaw);
        LocalDateTime now = nowLocal();
        CounselorRow my = counselors.findByUserId(userId);
        Long myCounselorId = my == null ? null : my.getId();

        int total = mapper.countForParticipant(userId, myCounselorId, type);
        List<ImConversationRow> convs = mapper.listForParticipant(userId, myCounselorId, type, offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImConversationRow c : convs) { refresh(c); items.add(item(c, userId, now)); }
        boolean hasMore = offset + items.size() < total;

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("ORDER", mapper.countForParticipant(userId, myCounselorId, ImConversationRow.TYPE_ORDER));
        counts.put("PRESALE", mapper.countForParticipant(userId, myCounselorId, ImConversationRow.TYPE_PRESALE));

        int unreadTotal = 0;
        for (ImConversationRow c : mapper.listForParticipant(userId, myCounselorId, null, 0, MAX_SCAN)) {
            unreadTotal += unread(c.getId(), userId);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("nextCursor", hasMore ? "s:" + (offset + items.size()) : null);
        out.put("pageSize", PAGE_SIZE);
        out.put("type", type == null ? "ALL" : type);
        out.put("counts", counts);
        out.put("unreadTotal", unreadTotal);
        return out;
    }

    // ------------------------------------------------------------------ 会话详情（API-SESSION-02）

    @Transactional
    public Map<String, Object> detail(long userId, long sessionId) {
        SessionGuard.Participant p = guard.requireParticipant(userId, sessionId);
        ImConversationRow c = p.conv();
        refresh(c);
        LocalDateTime now = nowLocal();
        Map<String, Object> out = new LinkedHashMap<>(item(c, userId, now));
        out.put("viewerRole", p.role());
        out.put("recallMinutes", recallMinutes);
        out.put("unsupportedMessageTypes", List.of(ImMessageRow.TYPE_CALL_RECORD, ImMessageRow.TYPE_ORDER_CARD, ImMessageRow.TYPE_SYSTEM_TIP));
        out.put("latestSeq", mapper.maxSeq(sessionId));
        out.put("totalMessages", mapper.countMessages(sessionId));

        if (ImConversationRow.TYPE_ORDER.equals(c.getType()) && c.getOrderId() != null) {
            out.put("order", orderDetail(c, now));
        }
        return out;
    }

    // ------------------------------------------------------------------ 组装

    private Map<String, Object> item(ImConversationRow c, long userId, LocalDateTime now) {
        String viewerRole = c.getUserId() != null && c.getUserId() == userId
                ? SessionGuard.ROLE_USER : SessionGuard.ROLE_COUNSELOR;
        Map<String, Object> peer = peer(c, viewerRole);
        int lastReadSeq = lastReadSeq(c.getId(), userId);
        int unread = mapper.countUnread(c.getId(), lastReadSeq, userId);
        ImMessageRow last = mapper.lastMessage(c.getId());
        String disabledReason = SessionGuard.disabledReason(c);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", c.getId());
        out.put("type", c.getType());
        out.put("typeLabel", typeLabel(c.getType()));
        out.put("title", peer.get("name"));
        out.put("avatar", peer.get("avatar"));
        out.put("peerRole", peer.get("role"));
        out.put("peer", peer);
        out.put("viewerRole", viewerRole);
        out.put("status", c.getStatus());
        out.put("statusLabel", statusLabel(c.getStatus()));
        out.put("readOnly", Boolean.TRUE.equals(c.getReadOnly()));
        out.put("remainingSec", remainingSec(c, now));
        out.put("unread", unread);
        out.put("lastReadSeq", lastReadSeq);
        out.put("lastMessage", last == null ? null : ImMessageService.brief(last));
        out.put("lastMessageAt", last == null ? iso(c.getUpdatedAt()) : iso(last.getCreatedAt()));
        out.put("inputEnabled", disabledReason == null);
        out.put("inputDisabledReason", disabledReason);
        out.put("endReason", c.getEndReason());
        out.put("startedAt", iso(c.getStartedAt()));
        out.put("endedAt", iso(c.getEndedAt()));
        out.put("updatedAt", iso(c.getUpdatedAt()));
        if (ImConversationRow.TYPE_ORDER.equals(c.getType()) && c.getOrderId() != null) {
            OrderRow o = orders.findById(c.getOrderId());
            if (o == null) {
                out.put("order", null);
            } else {
                Map<String, Object> om = new LinkedHashMap<>();
                om.put("orderId", o.getId());
                om.put("orderNo", o.getOrderNo());
                om.put("status", o.getStatus());
                om.put("statusLabel", OrderService.statusLabel(o.getStatus()));
                om.put("serviceMode", o.getServiceMode());
                om.put("serviceModeLabel", OrderService.serviceModeLabel(o.getServiceMode()));
                out.put("order", om);
            }
        } else {
            out.put("order", null);
        }
        return out;
    }

    /** 订单会话详情里的订单摘要：订单号 / 状态 / 方式 / 商品名 / 时长 / 最近一次有效预约。 */
    private Map<String, Object> orderDetail(ImConversationRow c, LocalDateTime now) {
        OrderRow o = orders.findById(c.getOrderId());
        if (o == null) return null;
        OrderSnapshotRow snap = orders.findSnapshot(o.getId());
        List<OrderAppointmentRow> appts = orders.listAppointments(o.getId());
        OrderAppointmentRow active = null;
        for (OrderAppointmentRow a : appts) {
            if ("CONFIRMED".equals(a.getStatus()) || "SERVING".equals(a.getStatus())) {
                active = a;
                break;
            }
        }
        Map<String, Object> om = new LinkedHashMap<>();
        om.put("orderId", o.getId());
        om.put("orderNo", o.getOrderNo());
        om.put("status", o.getStatus());
        om.put("statusLabel", OrderService.statusLabel(o.getStatus()));
        om.put("subStatus", o.getSubStatus());
        om.put("serviceMode", o.getServiceMode());
        om.put("serviceModeLabel", OrderService.serviceModeLabel(o.getServiceMode()));
        om.put("productTitle", snap == null ? null : snap.getProductName());
        om.put("durationMin", snap == null ? null : snap.getDurationMin());
        om.put("quantity", o.quantityInt());
        if (active == null) {
            om.put("appointment", null);
        } else {
            Map<String, Object> am = new LinkedHashMap<>();
            am.put("appointmentId", active.getId());
            am.put("seq", active.getSeq());
            am.put("startAt", iso(active.getStartAt()));
            am.put("endAt", iso(active.getEndAt()));
            am.put("status", active.getStatus());
            am.put("statusLabel", OrderService.appointmentStatusLabel(active.getStatus()));
            om.put("appointment", am);
        }
        om.put("remainingSec", remainingSec(c, now));
        return om;
    }

    private Map<String, Object> peer(ImConversationRow c, String viewerRole) {
        Map<String, Object> p = new LinkedHashMap<>();
        if (SessionGuard.ROLE_USER.equals(viewerRole)) {
            p.put("role", SessionGuard.ROLE_COUNSELOR);
            CounselorRow counselor = c.getCounselorId() == null ? null : counselors.findById(c.getCounselorId());
            p.put("counselorId", c.getCounselorId());
            p.put("name", counselor == null || counselor.getName() == null ? "咨询师" : counselor.getName());
            p.put("avatar", counselor == null ? null : counselor.getAvatar());
        } else {
            p.put("role", SessionGuard.ROLE_USER);
            p.put("userId", c.getUserId());
            Optional<AppUser> u = c.getUserId() == null ? Optional.empty() : users.findById(c.getUserId());
            p.put("name", u.map(AppUser::nickname).orElse("用户"));
            p.put("avatar", u.map(AppUser::avatar).orElse(null));
        }
        return p;
    }

    private int lastReadSeq(long sessionId, long userId) {
        Integer v = mapper.findLastReadSeq(sessionId, userId);
        return v == null ? 0 : Math.max(0, v);
    }

    private int unread(long sessionId, long userId) {
        return mapper.countUnread(sessionId, lastReadSeq(sessionId, userId), userId);
    }

    private Integer remainingSec(ImConversationRow c, LocalDateTime now) {
        if (!ImConversationRow.TYPE_ORDER.equals(c.getType())) return null;
        if (ImConversationRow.STATUS_SERVING.equals(c.getStatus()) && c.getStartedAt() != null) {
            OrderSnapshotRow snap = c.getOrderId() == null ? null : orders.findSnapshot(c.getOrderId());
            int base = parseInt(c.getBaseDurationSec(), snap != null && snap.getDurationMin() != null
                    ? snap.getDurationMin() * 60 : 0);
            int extra = parseInt(c.getExtraDurationSec(), 0);
            long used = Duration.between(c.getStartedAt(), now).getSeconds();
            return (int) Math.max(0L, base + extra - used);
        }
        if (ImConversationRow.STATUS_ENDED.equals(c.getStatus()) || Boolean.TRUE.equals(c.getReadOnly())) return 0;
        return null;
    }

    private static String normalizeType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String t = raw.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(t)) return null;
        if ("ORDER".equals(t) || "CONSULT".equals(t) || "CONSULT_ORDER".equals(t) || "LISTEN".equals(t)) {
            return ImConversationRow.TYPE_ORDER;
        }
        if ("PRESALE".equals(t)) return ImConversationRow.TYPE_PRESALE;
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "会话类型不合法");
    }

    private static int parseOffset(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith("s:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        Integer v = ImMessageService.asInt(c.substring(2));
        if (v == null || v < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        return v;
    }

    public static String typeLabel(String type) {
        if (type == null) return null;
        return switch (type) {
            case ImConversationRow.TYPE_ORDER -> "订单会话";
            case ImConversationRow.TYPE_PRESALE -> "售前私聊";
            default -> type;
        };
    }

    public static String statusLabel(String status) {
        if (status == null) return null;
        return switch (status) {
            case ImConversationRow.STATUS_OPEN -> "私聊中";
            case ImConversationRow.STATUS_PENDING -> "待服务";
            case ImConversationRow.STATUS_SERVING -> "服务中";
            case ImConversationRow.STATUS_ENDED -> "已结束";
            default -> status;
        };
    }

    private static int parseInt(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }
}