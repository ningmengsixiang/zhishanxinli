package com.ruoyi.zhishan.evaluation;

import com.ruoyi.zhishan.auth.AppUser;
import com.ruoyi.zhishan.auth.UserStore;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.ConsultOrderStatus;
import com.ruoyi.zhishan.common.enums.ListeningOrderStatus;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.common.statemachine.StateMachine;
import com.ruoyi.zhishan.common.statemachine.StateMachineRegistry;
import com.ruoyi.zhishan.common.statemachine.TransitionContext;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import com.ruoyi.zhishan.order.NotificationRow;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.order.mapper.OrderMapper;
import com.ruoyi.zhishan.wallet.WalletService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

/**
 * M5 评价（TK-031）：
 * - 用户提交评价（PENDING_EVALUATE → COMPLETED，一单一评；写评价记录 + 状态流水 + 通知咨询师 + 回写咨询师平均分）
 * - 咨询师回复评价（≤500 字，仅一次；API-ORDER-12）
 * - 咨询师评价列表（cursor=e:<offset> 分页 + 汇总：平均分 / 总数 / 好评·中评·差评；匿名脱敏；API-ORDER-13）
 * - 评价期到期自动完成（evaluationTimeoutJob：待评价超过 periodDays 天 → COMPLETED，触发后续结算扫描；TC-EVA-02）
 */
public class OrderEvaluationService {
    public static final int PAGE_SIZE = 10;
    public static final int MAX_CONTENT_LENGTH = 500;
    public static final int MAX_REPLY_LENGTH = 500;
    public static final int MAX_TAGS = 9;
    public static final int MAX_TAG_LENGTH = 20;
    public static final String ANONYMOUS_NAME = "匿名用户";
    static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final EvaluationMapper evaluations;
    private final OrderMapper orders;
    private final CounselorMapper counselors;
    private final UserStore users;
    private final WalletService walletService;
    private final int periodDays;
    private final Clock clock;

    public OrderEvaluationService(EvaluationMapper evaluations, OrderMapper orders, CounselorMapper counselors,
                                  UserStore users, int periodDays, Clock clock) {
        this(evaluations, orders, counselors, users, null, periodDays, clock);
    }

    public OrderEvaluationService(EvaluationMapper evaluations, OrderMapper orders, CounselorMapper counselors,
                                  UserStore users, WalletService walletService, int periodDays, Clock clock) {
        this.evaluations = evaluations;
        this.orders = orders;
        this.counselors = counselors;
        this.users = users;
        this.walletService = walletService;
        this.periodDays = periodDays;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-ORDER-11 提交评价（TC-023 / TC-024）

    @Transactional
    public Map<String, Object> submit(long userId, long orderId, Map<String, Object> body) {
        Map<String, Object> in = body == null ? Map.of() : body;
        OrderRow order = orders.findById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "订单不存在");
        if (order.getUserId() == null || order.getUserId() != userId) {
            throw ApiException.hiddenNotFound();
        }
        if (evaluations.findByOrderId(orderId) != null) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该订单已评价");
        }
        String type = order.getType();
        boolean consult = "CONSULT".equals(type);
        boolean listening = "LISTENING".equals(type);
        if (!consult && !listening) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "该订单类型不支持评价");
        if (!"PENDING_EVALUATE".equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可评价");
        }
        int rating = parseRating(in.get("rating"));
        List<String> tags = parseTags(in.get("tags"));
        String content = parseContent(in.get("content"));
        boolean anonymous = parseAnonymous(in.get("anonymous"));

        StateMachine.Result<?> moved = consult
                ? StateMachineRegistry.consultOrder().fire(ConsultOrderStatus.PENDING_EVALUATE, StateMachineRegistry.ConsultOrderEvent.EVALUATE,
                        TransitionContext.of("USER:" + userId))
                : StateMachineRegistry.listeningOrder().fire(ListeningOrderStatus.PENDING_EVALUATE,
                        StateMachineRegistry.ListeningOrderEvent.EVALUATE, TransitionContext.of("USER:" + userId));
        if (!moved.moved()) throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可评价");

        LocalDateTime now = nowLocal();
        EvaluationRow row = new EvaluationRow();
        row.setOrderId(orderId);
        row.setUserId(userId);
        row.setCounselorId(order.getCounselorId());
        row.setRating(rating);
        row.setTags(JsonUtil.toJson(tags));
        row.setContent(content);
        row.setAnonymous(anonymous);
        row.setCreatedAt(now);
        try {
            evaluations.insert(row);
        } catch (DuplicateKeyException e) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该订单已评价");
        }
        if (orders.markCompleted(orderId, now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "订单当前不可评价");
        }
        orders.insertTransitionLog(consult ? "CONSULT_ORDER" : "LISTENING_ORDER", orderId,
                "PENDING_EVALUATE", "COMPLETED", userId, "USER", "EVALUATE", now);

        Double avg = evaluations.avgRatingByCounselor(order.getCounselorId());
        if (avg != null) {
            evaluations.updateCounselorRating(order.getCounselorId(), String.format(Locale.ROOT, "%.2f", avg));
        }
        if (order.getCounselorId() != null) {
            counselors.incrementServiceCount(order.getCounselorId());
        }
        if (walletService != null) {
            walletService.settleOrder(orderId);
        }
        CounselorRow counselor = order.getCounselorId() == null ? null : counselors.findById(order.getCounselorId());
        if (counselor != null && counselor.getUserId() != null) {
            notifyCounselor(counselor.getUserId(), "EVALUATION_RECEIVED", "收到新评价",
                    "用户已完成订单 " + order.getOrderNo() + " 的评价", refType(order), orderId, now);
        }
        return view(row, false);
    }

    // ------------------------------------------------------------------ API-ORDER-12 咨询师回复评价（TC-025）

    @Transactional
    public Map<String, Object> reply(long userId, long evaluationId, Map<String, Object> body) {
        EvaluationRow row = evaluations.findById(evaluationId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评价不存在");
        CounselorRow counselor = counselors.findByUserId(userId);
        if (counselor == null) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅咨询师可回复评价");
        if (row.getCounselorId() == null || !row.getCounselorId().equals(counselor.getId())) {
            throw ApiException.hiddenNotFound();
        }
        Object raw = body == null ? null : body.get("content");
        if (!(raw instanceof String s) || s.trim().isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "回复内容不能为空");
        }
        String content = s.trim();
        if (content.length() > MAX_REPLY_LENGTH) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "回复内容不超过 500 字");
        }
        if (row.getReplyContent() != null) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该评价已回复");
        }
        LocalDateTime now = nowLocal();
        if (evaluations.markReplied(evaluationId, content, now) == 0) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "该评价已回复");
        }
        row.setReplyContent(content);
        row.setRepliedAt(now);
        return view(row, true);
    }

    // ------------------------------------------------------------------ API-ORDER-13 咨询师评价列表

    @Transactional(readOnly = true)
    public Map<String, Object> list(long counselorId, String cursorRaw) {
        CounselorRow counselor = counselors.findById(counselorId);
        if (counselor == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询师不存在");
        int offset = parseCursor(cursorRaw);
        List<EvaluationRow> rows = evaluations.listByCounselor(counselorId, offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (EvaluationRow r : rows) items.add(view(r, true));
        int total = evaluations.countByCounselor(counselorId);
        Double avg = evaluations.avgRatingByCounselor(counselorId);
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("ALL", total);
        counts.put("GOOD", 0);
        counts.put("MEDIUM", 0);
        counts.put("BAD", 0);
        for (Map<String, Object> r : evaluations.countByRating(counselorId)) {
            Object rawRating = r.get("rating");
            Object rawCnt = r.get("cnt");
            int rating = rawRating instanceof Number n ? n.intValue() : parseInt(String.valueOf(rawRating), 0);
            int cnt = rawCnt instanceof Number n ? n.intValue() : parseInt(String.valueOf(rawCnt), 0);
            String bucket = rating >= 4 ? "GOOD" : rating == 3 ? "MEDIUM" : "BAD";
            counts.put(bucket, ((Integer) counts.get(bucket)) + cnt);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselorId);
        out.put("averageRating", avg == null ? null : Math.round(avg * 100.0) / 100.0);
        out.put("total", total);
        out.put("counts", counts);
        out.put("items", items);
        out.put("pageSize", PAGE_SIZE);
        out.put("nextCursor", rows.size() == PAGE_SIZE ? "e:" + (offset + rows.size()) : null);
        return out;
    }

    // ------------------------------------------------------------------ evaluationTimeoutJob（TC-EVA-02）

    /**
     * 评价期到期自动完成：待评价订单进入 PENDING_EVALUATE 超过 periodDays 天（默认 7 天）→ COMPLETED + completed_at，
     * 写状态流水 EVALUATION_TIMEOUT 并通知咨询师；后续由 TK-036 结算任务扫描 COMPLETED 未结算订单入账。
     */
    @Transactional
    public int scanEvaluationTimeouts() {
        LocalDateTime now = nowLocal();
        LocalDateTime cutoff = now.minusDays(periodDays);
        int n = 0;
        for (Long orderId : orders.findPendingEvaluateTimeoutIds(cutoff, 200)) {
            OrderRow order = orders.findById(orderId);
            if (order == null || !"PENDING_EVALUATE".equals(order.getStatus())) continue;
            if (order.getUpdatedAt() != null && order.getUpdatedAt().isAfter(cutoff)) continue;
            if (orders.markCompleted(orderId, now) == 0) continue;
            orders.insertTransitionLog(OrderRow.TYPE_LISTENING.equals(order.getType()) ? "LISTENING_ORDER" : "CONSULT_ORDER",
                    orderId, "PENDING_EVALUATE", "COMPLETED", 0L, "SYSTEM", "EVALUATION_TIMEOUT", now);
            if (order.getCounselorId() != null) counselors.incrementServiceCount(order.getCounselorId());
            if (walletService != null) walletService.settleOrder(orderId);
            CounselorRow counselor = order.getCounselorId() == null ? null : counselors.findById(order.getCounselorId());
            if (counselor != null && counselor.getUserId() != null) {
                notifyCounselor(counselor.getUserId(), "EVALUATION_TIMEOUT", "评价期已结束",
                        "订单 " + order.getOrderNo() + " 评价期已结束，订单已自动完成", refType(order), orderId, now);
            }
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ helpers

    private int parseRating(Object raw) {
        int value;
        if (raw instanceof Number n) {
            double d = n.doubleValue();
            if (d != Math.rint(d)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评分需为 1-5 的整数");
            value = (int) d;
        } else if (raw instanceof String s && !s.isBlank()) {
            Integer v = parseIntOrNull(s.trim());
            if (v == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评分需为 1-5 的整数");
            value = v;
        } else {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评分需为 1-5 的整数");
        }
        if (value < 1 || value > 5) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评分需为 1-5 的整数");
        return value;
    }

    private List<String> parseTags(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        if (!(raw instanceof List<?> list)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "标签格式不合法");
        if (list.size() > MAX_TAGS) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "标签最多 9 个");
        for (Object o : list) {
            if (!(o instanceof String s) || s.trim().isEmpty()) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "标签格式不合法");
            }
            String tag = s.trim();
            if (tag.length() > MAX_TAG_LENGTH) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "单个标签不超过 20 字");
            }
            out.add(tag);
        }
        return out;
    }

    private String parseContent(Object raw) {
        if (raw == null) return null;
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评价内容格式不合法");
        String content = s.trim();
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "评价内容不超过 500 字");
        }
        return content.isEmpty() ? null : content;
    }

    private boolean parseAnonymous(Object raw) {
        if (raw == null) return false;
        if (!(raw instanceof Boolean b)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "匿名选项格式不合法");
        return b;
    }

    private Map<String, Object> view(EvaluationRow r, boolean maskAnonymous) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("evaluationId", r.getId());
        out.put("orderId", r.getOrderId());
        out.put("counselorId", r.getCounselorId());
        out.put("rating", r.getRating());
        out.put("tags", JsonUtil.toList(r.getTags()));
        out.put("content", r.getContent());
        boolean anonymous = Boolean.TRUE.equals(r.getAnonymous());
        out.put("anonymous", anonymous);
        if (anonymous && maskAnonymous) {
            out.put("userName", ANONYMOUS_NAME);
            out.put("userAvatar", null);
        } else {
            Optional<AppUser> u = r.getUserId() == null ? Optional.empty() : users.findById(r.getUserId());
            out.put("userName", u.map(AppUser::nickname).orElse("用户"));
            out.put("userAvatar", u.map(AppUser::avatar).orElse(null));
        }
        out.put("replyContent", r.getReplyContent());
        out.put("repliedAt", iso(r.getRepliedAt()));
        out.put("createdAt", iso(r.getCreatedAt()));
        return out;
    }

    private void notifyCounselor(long counselorUserId, String type, String title, String body, String refType,
                                 long orderId, LocalDateTime now) {
        NotificationRow n = new NotificationRow();
        n.setUserId(counselorUserId);
        n.setUserType(NotificationRow.USER_TYPE_COUNSELOR);
        n.setType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setRefType(refType);
        n.setRefId(orderId);
        n.setCreatedAt(now);
        orders.insertNotification(n);
    }

    private static String refType(OrderRow order) {
        return "LISTENING".equals(order.getType()) ? "LISTENING_ORDER" : "CONSULT_ORDER";
    }

    private static int parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith("e:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        Integer v = parseIntOrNull(c.substring(2));
        if (v == null || v < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        return v;
    }

    private static Integer parseIntOrNull(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int parseInt(String raw, int fallback) {
        Integer v = raw == null ? null : parseIntOrNull(raw);
        return v == null ? fallback : v;
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : ISO.format(t.atZone(SHANGHAI).toOffsetDateTime());
    }
}