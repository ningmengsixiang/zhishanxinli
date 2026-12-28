package com.ruoyi.zhishan.assessment;

import com.ruoyi.zhishan.assessment.mapper.AssessmentMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * M9 在线测评服务（TK-039；API-ASSESS-01/02/03；TC-031/032/033）：
 * - GET /assessments 与 GET /assessments/{id}：已发布测评列表/详情 + 当前用户 activeOrder 断点进度；
 * - POST /assessment-orders：创建测评订单并支付（本地直接受理，PENDING_PAY → IN_PROGRESS；同测评存在未完成订单则复用）；
 * - POST /assessment-orders/{id}/submit：answers 可增量保存断点（未答完保持 IN_PROGRESS，currentQuestion=已答+1），
 *   答完全部题目后置 COMPLETED 并生成报告（总分/等级/解读/建议/免责声明/求助入口）。
 */
public class OnlineAssessmentService {
    public static final int PAGE_SIZE = 20;
    public static final String STATUS_PENDING_PAY = "PENDING_PAY";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final Set<String> CHANNELS = Set.of("WECHAT", "ALIPAY");
    public static final String DISCLAIMER_DEFAULT = "本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助";
    public static final String HELP_HOTLINE = "全国心理援助热线 12356";
    public static final String HELP_EMERGENCY = "紧急情况请拨打 120 / 110";
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final AssessmentMapper mapper;
    private final Clock clock;

    public OnlineAssessmentService(AssessmentMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-ASSESS-01 列表与详情

    public Map<String, Object> list(String cursor) {
        int offset = parseCursor(cursor);
        int total = mapper.countPublished();
        List<AssessmentDefinitionRow> rows = mapper.listPublished(offset, PAGE_SIZE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AssessmentDefinitionRow d : rows) items.add(defView(d, mapper.countQuestions(d.getId())));
        int nextOffset = offset + rows.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "n:" + nextOffset : null);
        return out;
    }

    public Map<String, Object> detail(long userId, long assessmentId) {
        AssessmentDefinitionRow def = mapper.findDefinition(assessmentId);
        if (def == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评不存在");
        AssessmentOrderRow latest = mapper.findLatestActiveOrder(userId, assessmentId);
        if (!"PUBLISHED".equals(def.getStatus()) && latest == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评已下架");
        }
        List<AssessmentQuestionRow> questions = mapper.listQuestions(assessmentId);
        Map<String, Object> out = defView(def, questions.size());
        List<Map<String, Object>> qs = new ArrayList<>();
        for (AssessmentQuestionRow q : questions) {
            Map<String, Object> qm = new LinkedHashMap<>();
            qm.put("seq", q.getSeq());
            qm.put("type", q.getType());
            qm.put("title", q.getTitle());
            List<Map<String, Object>> opts = new ArrayList<>();
            for (Map<String, Object> o : optionMaps(q)) {
                Map<String, Object> om = new LinkedHashMap<>();
                om.put("key", String.valueOf(o.get("key")));
                om.put("label", String.valueOf(o.get("label")));
                opts.add(om);
            }
            qm.put("options", opts);
            qs.add(qm);
        }
        out.put("questions", qs);
        out.put("disclaimer", disclaimer(def));
        out.put("myOrder", latest == null ? null : orderView(latest, questions));
        return out;
    }

    // ------------------------------------------------------------------ API-ASSESS-02 创建测评订单并支付

    public Map<String, Object> createOrder(long userId, Map<String, Object> body) {
        Long assessmentId = asLong(body == null ? null : body.get("assessmentId"));
        if (assessmentId == null || assessmentId <= 0) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "assessmentId 不合法");
        }
        String channel = up(body.get("channel") == null ? null : String.valueOf(body.get("channel")));
        if (channel == null || !CHANNELS.contains(channel)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "暂不支持该支付渠道");
        }
        AssessmentDefinitionRow def = mapper.findDefinition(assessmentId);
        if (def == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评不存在");
        if (!"PUBLISHED".equals(def.getStatus())) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评已下架");
        }
        List<AssessmentQuestionRow> questions = mapper.listQuestions(assessmentId);
        if (questions.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评题目未配置");

        AssessmentOrderRow existing = mapper.findInProgressOrder(userId, assessmentId);
        if (existing != null) {
            Map<String, Object> out = orderView(existing, questions);
            out.put("reused", true);
            return out;
        }

        LocalDateTime now = nowLocal();
        AssessmentOrderRow order = new AssessmentOrderRow();
        order.setUserId(userId);
        order.setAssessmentId(assessmentId);
        order.setStatus(STATUS_IN_PROGRESS);
        order.setAnswers("{}");
        order.setProgress(0);
        order.setAmountCent(def.getPriceCent() == null ? 0L : def.getPriceCent());
        order.setPayChannel(channel);
        order.setPaidAt(now);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        mapper.insertOrder(order);
        String day = now.format(DAY);
        String orderNo = "ASM" + day + String.format("%06d", order.getId());
        String paymentNo = "ASMPAY" + day + String.format("%06d", order.getId());
        mapper.updateOrderNoAndPaymentNo(order.getId(), orderNo, paymentNo, now);
        order.setOrderNo(orderNo);
        order.setPaymentNo(paymentNo);
        Map<String, Object> out = orderView(order, questions);
        out.put("reused", false);
        return out;
    }

    // ------------------------------------------------------------------ API-ASSESS-03 提交 / 断点保存

    public Map<String, Object> submit(long userId, long orderId, Map<String, Object> body) {
        AssessmentOrderRow order = mapper.findOrderById(orderId);
        if (order == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评订单不存在");
        if (order.getUserId() == null || order.getUserId() != userId) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "无权操作该测评订单");
        }
        List<AssessmentQuestionRow> questions = mapper.listQuestions(order.getAssessmentId());
        if (questions.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评题目未配置");

        if (STATUS_COMPLETED.equals(order.getStatus())) {
            Map<String, Object> out = orderView(order, questions);
            out.put("completed", true);
            out.put("alreadyCompleted", true);
            return out;
        }
        if (!STATUS_IN_PROGRESS.equals(order.getStatus())) {
            throw new ApiException(ErrorCode.ORDER_STATE_CONFLICT, "当前测评订单状态不可提交");
        }

        Map<Integer, String> merged = parseStoredAnswers(order.getAnswers(), questions);
        Map<Integer, String> incoming = parseIncoming(body == null ? null : body.get("answers"), questions);
        if (incoming.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 不能为空");
        merged.putAll(incoming);

        LocalDateTime now = nowLocal();
        int answered = merged.size();
        String answersJson = JsonUtil.toJson(merged);
        if (answered < questions.size()) {
            mapper.saveDraft(order.getId(), answersJson, answered, now);
            order.setAnswers(answersJson);
            order.setProgress(answered);
            order.setUpdatedAt(now);
            Map<String, Object> out = orderView(order, questions);
            out.put("completed", false);
            out.put("alreadyCompleted", false);
            return out;
        }

        AssessmentDefinitionRow def = mapper.findDefinition(order.getAssessmentId());
        if (def == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "测评不存在");
        Map<String, Object> report = buildReport(order, def, questions, merged, now);
        String reportJson = JsonUtil.toJson(report);
        mapper.completeOrder(order.getId(), answersJson, reportJson, answered, now);
        order.setAnswers(answersJson);
        order.setReport(reportJson);
        order.setProgress(answered);
        order.setStatus(STATUS_COMPLETED);
        order.setSubmittedAt(now);
        order.setUpdatedAt(now);
        Map<String, Object> out = orderView(order, questions);
        out.put("completed", true);
        out.put("alreadyCompleted", false);
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> defView(AssessmentDefinitionRow d, int actualQuestionCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("assessmentId", d.getId());
        m.put("title", d.getTitle());
        m.put("description", d.getDescription());
        m.put("priceCent", d.getPriceCent() == null ? 0L : d.getPriceCent());
        m.put("questionCount", actualQuestionCount);
        m.put("estimatedMinutes", d.getEstimatedMinutes() == null ? 5 : d.getEstimatedMinutes());
        m.put("status", d.getStatus());
        m.put("disclaimer", disclaimer(d));
        return m;
    }

    private String disclaimer(AssessmentDefinitionRow def) {
        return def != null && def.getDisclaimer() != null && !def.getDisclaimer().isBlank()
                ? def.getDisclaimer() : DISCLAIMER_DEFAULT;
    }

    private Map<String, Object> orderView(AssessmentOrderRow o, List<AssessmentQuestionRow> questions) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("assessmentOrderId", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("assessmentId", o.getAssessmentId());
        m.put("status", o.getStatus());
        m.put("statusText", statusText(o.getStatus()));
        m.put("paid", o.getPaidAt() != null);
        m.put("amountCent", o.getAmountCent() == null ? 0L : o.getAmountCent());
        m.put("payChannel", o.getPayChannel());
        m.put("paymentNo", o.getPaymentNo());
        m.put("paidAt", iso(o.getPaidAt()));
        m.put("submittedAt", iso(o.getSubmittedAt()));
        m.put("createdAt", iso(o.getCreatedAt()));
        Map<Integer, String> answers = parseStoredAnswers(o.getAnswers(), questions);
        m.put("progress", progressView(o.getStatus(), answers, questions.size()));
        m.put("report", STATUS_COMPLETED.equals(o.getStatus()) ? JsonUtil.toMap(o.getReport()) : null);
        return m;
    }

    private Map<String, Object> progressView(String status, Map<Integer, String> answers, int total) {
        int answered = answers.size();
        boolean completed = STATUS_COMPLETED.equals(status);
        int current;
        if (total <= 0) current = 0;
        else if (completed) current = total;
        else current = Math.min(answered + 1, total);
        int percent = total <= 0 ? 0 : Math.min(100, answered * 100 / total);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("answeredCount", answered);
        p.put("questionCount", total);
        p.put("currentQuestion", current);
        p.put("percent", percent);
        Map<String, String> outAnswers = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> e : answers.entrySet()) outAnswers.put(String.valueOf(e.getKey()), e.getValue());
        p.put("answers", outAnswers);
        return p;
    }

    private String statusText(String status) {
        if (STATUS_IN_PROGRESS.equals(status)) return "未完成";
        if (STATUS_COMPLETED.equals(status)) return "已完成";
        if (STATUS_PENDING_PAY.equals(status)) return "待付款";
        return status == null ? "" : status;
    }

    private Map<Integer, String> parseStoredAnswers(String json, List<AssessmentQuestionRow> questions) {
        Map<Integer, String> out = new TreeMap<>();
        Map<String, Object> raw = JsonUtil.toMap(json);
        Map<Integer, AssessmentQuestionRow> qs = bySeq(questions);
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            Integer seq = parseInt(e.getKey());
            if (seq == null || !qs.containsKey(seq)) continue;
            String key = canonicalOption(qs.get(seq), e.getValue() == null ? null : String.valueOf(e.getValue()));
            if (key != null) out.put(seq, key);
        }
        return out;
    }

    private Map<Integer, String> parseIncoming(Object raw, List<AssessmentQuestionRow> questions) {
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 不能为空");
        Map<Integer, AssessmentQuestionRow> qs = bySeq(questions);
        Map<Integer, String> incoming = new TreeMap<>();
        if (raw instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                Integer seq = parseInt(e.getKey() == null ? null : String.valueOf(e.getKey()));
                if (seq == null || !qs.containsKey(seq)) {
                    throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 包含未知题目");
                }
                putValidated(incoming, qs.get(seq), seq, e.getValue());
            }
            return incoming;
        }
        if (raw instanceof List<?> list) {
            if (list.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 不能为空");
            int index = 0;
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    Integer seq = parseInt(m.get("seq") != null ? String.valueOf(m.get("seq"))
                            : (m.get("index") != null ? String.valueOf(m.get("index")) : null));
                    if (seq == null) {
                        if (index >= questions.size()) {
                            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 包含未知题目");
                        }
                        seq = questions.get(index).getSeq();
                    }
                    if (!qs.containsKey(seq)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 包含未知题目");
                    Object value = firstNonNull(m.get("option"), m.get("optionKey"), m.get("answer"), m.get("value"));
                    putValidated(incoming, qs.get(seq), seq, value);
                } else {
                    if (index >= questions.size()) {
                        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 包含未知题目");
                    }
                    AssessmentQuestionRow q = questions.get(index);
                    putValidated(incoming, q, q.getSeq(), item);
                }
                index++;
            }
            return incoming;
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "answers 格式不合法");
    }

    private void putValidated(Map<Integer, String> target, AssessmentQuestionRow q, int seq, Object value) {
        String key = canonicalOption(q, value == null ? null : String.valueOf(value));
        if (key == null) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "第" + seq + "题答案选项不合法");
        }
        target.put(seq, key);
    }

    private String canonicalOption(AssessmentQuestionRow q, String raw) {
        if (raw == null || raw.isBlank()) return null;
        String want = raw.trim().toUpperCase(Locale.ROOT);
        for (Map<String, Object> o : optionMaps(q)) {
            String key = up(o.get("key") == null ? null : String.valueOf(o.get("key")));
            if (want.equals(key)) return key;
        }
        return null;
    }

    private List<Map<String, Object>> optionMaps(AssessmentQuestionRow q) {
        List<Map<String, Object>> out = new ArrayList<>();
        List<Object> raw = JsonUtil.toList(q.getOptions());
        int idx = 0;
        for (Object item : raw) {
            if (item instanceof Map<?, ?> m) {
                Map<String, Object> copy = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : m.entrySet()) copy.put(String.valueOf(e.getKey()), e.getValue());
                out.add(copy);
            } else {
                Map<String, Object> copy = new LinkedHashMap<>();
                copy.put("key", String.valueOf((char) ('A' + idx)));
                copy.put("label", String.valueOf(item));
                copy.put("score", 0);
                out.add(copy);
            }
            idx++;
        }
        return out;
    }

    private Map<Integer, AssessmentQuestionRow> bySeq(List<AssessmentQuestionRow> questions) {
        Map<Integer, AssessmentQuestionRow> out = new TreeMap<>();
        for (AssessmentQuestionRow q : questions) {
            if (q.getSeq() != null) out.put(q.getSeq(), q);
        }
        return out;
    }

    private Map<String, Object> buildReport(AssessmentOrderRow order, AssessmentDefinitionRow def,
                                            List<AssessmentQuestionRow> questions, Map<Integer, String> answers,
                                            LocalDateTime now) {
        int totalScore = 0;
        int maxScore = 0;
        for (AssessmentQuestionRow q : questions) {
            List<Map<String, Object>> opts = optionMaps(q);
            int qMax = 0;
            Map<String, Object> picked = null;
            String selected = answers.get(q.getSeq());
            for (Map<String, Object> o : opts) {
                int s = asInt(o.get("score"), 0);
                if (s > qMax) qMax = s;
                if (selected != null && selected.equals(up(o.get("key") == null ? null : String.valueOf(o.get("key"))))) {
                    picked = o;
                }
            }
            if (picked != null) totalScore += asInt(picked.get("score"), 0);
            maxScore += qMax;
        }

        Map<String, Object> tpl = JsonUtil.toMap(def.getResultTemplate());
        String level = null;
        String interpretation = null;
        Object suggestions = null;
        if (tpl.get("levels") instanceof List<?> levels) {
            for (Object item : levels) {
                if (!(item instanceof Map<?, ?> lv)) continue;
                int min = asInt(lv.get("minScore"), Integer.MIN_VALUE);
                int max = asInt(lv.get("maxScore"), Integer.MAX_VALUE);
                if (totalScore >= min && totalScore <= max) {
                    level = lv.get("level") == null ? null : String.valueOf(lv.get("level"));
                    interpretation = lv.get("interpretation") == null ? null : String.valueOf(lv.get("interpretation"));
                    suggestions = lv.get("suggestions");
                    break;
                }
            }
        }
        if (level == null) {
            double ratio = maxScore <= 0 ? 0 : (double) totalScore / maxScore;
            if (ratio <= 0.34) {
                level = "状态平稳";
                interpretation = "测评结果显示近期状态总体平稳。";
            } else if (ratio <= 0.67) {
                level = "有一定压力";
                interpretation = "测评结果显示近期存在一定压力，建议主动调节。";
            } else {
                level = "压力偏高";
                interpretation = "测评结果显示近期压力偏高，建议尽快寻求专业支持。";
            }
        }
        if (interpretation == null || interpretation.isBlank()) interpretation = "请结合近期状态综合理解测评结果。";
        List<String> suggestionList = new ArrayList<>();
        if (suggestions instanceof List<?> l) {
            for (Object s : l) if (s != null) suggestionList.add(String.valueOf(s));
        } else if (suggestions instanceof String s && !s.isBlank()) {
            suggestionList.add(s);
        }
        if (suggestionList.isEmpty()) {
            suggestionList.add("保持规律作息与适度运动");
            suggestionList.add("与信任的人交流感受");
            suggestionList.add("如持续困扰，建议寻求专业心理咨询师或医生帮助");
        }

        Map<String, Object> help = new LinkedHashMap<>();
        help.put("title", "寻求专业帮助");
        help.put("hotline", HELP_HOTLINE);
        help.put("emergency", HELP_EMERGENCY);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("assessmentOrderId", order.getId());
        report.put("orderNo", order.getOrderNo());
        report.put("assessmentId", def.getId());
        report.put("title", def.getTitle());
        report.put("totalScore", totalScore);
        report.put("maxScore", maxScore);
        report.put("level", level);
        report.put("interpretation", interpretation);
        report.put("suggestions", suggestionList);
        report.put("disclaimer", disclaimer(def));
        report.put("helpEntry", help);
        report.put("generatedAt", iso(now));
        return report;
    }

    private int parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        if (!c.startsWith("n:") || c.length() < 3) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
        Integer v = parseInt(c.substring(2));
        if (v == null || v < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        return v;
    }

    private static Integer parseInt(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long asLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int asInt(Object value, int fallback) {
        if (value == null) return fallback;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Object firstNonNull(Object... values) {
        for (Object v : values) if (v != null) return v;
        return null;
    }

    private static String up(String s) {
        return s == null || s.isBlank() ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private static String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }
}
