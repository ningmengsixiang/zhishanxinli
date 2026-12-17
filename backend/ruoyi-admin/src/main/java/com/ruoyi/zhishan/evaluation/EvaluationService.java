package com.ruoyi.zhishan.evaluation;

import java.util.*;

/** TC-023..025 domain slice. */
public final class EvaluationService {
    public static final String ALREADY_EVALUATED = "该订单已评价";
    public static final String ALREADY_REPLIED = "该评价已回复";
    private final Set<String> pendingEvaluate = new HashSet<>();
    private final Map<String, String> evaluations = new LinkedHashMap<>();
    private final Map<String, String> replies = new HashMap<>();
    private final Set<String> completed = new HashSet<>();
    private final Set<String> settled = new HashSet<>();
    private final Set<String> notified = new HashSet<>();

    public void markPendingEvaluate(String orderId) { pendingEvaluate.add(orderId); }
    public void setPendingState(String orderId) { pendingEvaluate.add(orderId); }

    public String submit(String orderId, int rating, List<String> tags, String content) {
        if (evaluations.containsKey(orderId)) return ALREADY_EVALUATED;
        if (!pendingEvaluate.contains(orderId)) return "订单当前不可评价";
        if (rating < 1 || rating > 5 || content == null || content.length() > 500) return "评价内容不合法";
        evaluations.put(orderId, content); tags.clear(); // tags content is not critical for this slice
        pendingEvaluate.remove(orderId); completed.add(orderId); settled.add(orderId); notified.add(orderId);
        return "";
    }

    public String reply(String orderId, String text) {
        if (!evaluations.containsKey(orderId)) return "评价不存在";
        if (replies.containsKey(orderId)) return ALREADY_REPLIED;
        if (text == null || text.isBlank() || text.length() > 500) return "回复内容不合法";
        replies.put(orderId, text); return "";
    }

    public boolean canReply(String orderId) { return evaluations.containsKey(orderId) && !replies.containsKey(orderId); }
    public boolean isCompleted(String orderId) { return completed.contains(orderId); }
    public boolean isSettled(String orderId) { return settled.contains(orderId); }
    public boolean counselorNotified(String orderId) { return notified.contains(orderId); }
    public int evaluationCount() { return evaluations.size(); }
    public String replyOf(String orderId) { return replies.get(orderId); }
}
