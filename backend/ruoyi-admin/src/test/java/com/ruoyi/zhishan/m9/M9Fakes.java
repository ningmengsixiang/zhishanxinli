package com.ruoyi.zhishan.m9;

import com.ruoyi.zhishan.assessment.AssessmentDefinitionRow;
import com.ruoyi.zhishan.assessment.AssessmentOrderRow;
import com.ruoyi.zhishan.assessment.AssessmentQuestionRow;
import com.ruoyi.zhishan.assessment.mapper.AssessmentMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/** M9 在线测评测试假实现：内存 assessment_definition / assessment_question / assessment_order。 */
public final class M9Fakes {
    private M9Fakes() { }

    public static final class AssessmentMapperFake implements AssessmentMapper {
        private final AtomicLong defSeq = new AtomicLong(0);
        private final AtomicLong qSeq = new AtomicLong(0);
        private final AtomicLong orderSeq = new AtomicLong(0);
        public final List<AssessmentDefinitionRow> definitions = new CopyOnWriteArrayList<>();
        public final List<AssessmentQuestionRow> questions = new CopyOnWriteArrayList<>();
        public final List<AssessmentOrderRow> orders = new CopyOnWriteArrayList<>();

        public AssessmentDefinitionRow seedDefinition(String title, long priceCent, String status) {
            AssessmentDefinitionRow d = new AssessmentDefinitionRow();
            d.setId(defSeq.incrementAndGet());
            d.setTitle(title);
            d.setDescription(title + " 简介");
            d.setPriceCent(priceCent);
            d.setQuestionCount(0);
            d.setEstimatedMinutes(3);
            d.setStatus(status);
            d.setDisclaimer("本测评不替代专业医疗诊断，如有需要请寻求专业医生或心理咨询师帮助");
            d.setResultTemplate("{\"levels\":[{\"minScore\":0,\"maxScore\":3,\"level\":\"状态平稳\",\"interpretation\":\"近期状态平稳。\",\"suggestions\":[\"规律作息\"]},"
                    + "{\"minScore\":4,\"maxScore\":6,\"level\":\"有一定情绪压力\",\"interpretation\":\"近期存在一定情绪压力。\",\"suggestions\":[\"放松练习\",\"寻求支持\"]},"
                    + "{\"minScore\":7,\"maxScore\":30,\"level\":\"压力偏高\",\"interpretation\":\"近期压力偏高。\",\"suggestions\":[\"尽快寻求专业支持\"]}]}");
            d.setSort(d.getId() == null ? 0 : d.getId().intValue());
            d.setCreatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
            d.setUpdatedAt(d.getCreatedAt());
            definitions.add(d);
            return d;
        }

        public AssessmentQuestionRow addQuestion(long assessmentId, int seq) {
            AssessmentQuestionRow q = new AssessmentQuestionRow();
            q.setId(qSeq.incrementAndGet());
            q.setAssessmentId(assessmentId);
            q.setSeq(seq);
            q.setType("SINGLE");
            q.setTitle("第" + seq + "题：最近两周的感受？");
            q.setOptions("[{\"key\":\"A\",\"label\":\"完全没有\",\"score\":0},{\"key\":\"B\",\"label\":\"偶尔\",\"score\":1},"
                    + "{\"key\":\"C\",\"label\":\"经常\",\"score\":2},{\"key\":\"D\",\"label\":\"几乎每天\",\"score\":3}]");
            q.setScoreRule("SUM");
            q.setCreatedAt(LocalDateTime.of(2026, 12, 28, 10, 0));
            questions.add(q);
            for (AssessmentDefinitionRow d : definitions) {
                if (d.getId() == assessmentId) d.setQuestionCount(d.getQuestionCount() + 1);
            }
            return q;
        }

        public AssessmentDefinitionRow seedWithQuestions(String title, long priceCent, String status, int count) {
            AssessmentDefinitionRow d = seedDefinition(title, priceCent, status);
            for (int i = 1; i <= count; i++) addQuestion(d.getId(), i);
            return d;
        }

        @Override
        public List<AssessmentDefinitionRow> listPublished(int offset, int limit) {
            List<AssessmentDefinitionRow> all = definitions.stream()
                    .filter(d -> "PUBLISHED".equals(d.getStatus()))
                    .sorted(Comparator.comparing((AssessmentDefinitionRow d) -> d.getSort() == null ? 0 : d.getSort())
                            .thenComparing(AssessmentDefinitionRow::getId))
                    .collect(Collectors.toList());
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override
        public int countPublished() {
            return (int) definitions.stream().filter(d -> "PUBLISHED".equals(d.getStatus())).count();
        }

        @Override
        public AssessmentDefinitionRow findDefinition(long id) {
            return definitions.stream().filter(d -> d.getId() != null && d.getId() == id).findFirst().orElse(null);
        }

        @Override
        public List<AssessmentQuestionRow> listQuestions(long assessmentId) {
            return questions.stream()
                    .filter(q -> q.getAssessmentId() != null && q.getAssessmentId() == assessmentId)
                    .sorted(Comparator.comparing(AssessmentQuestionRow::getSeq).thenComparing(AssessmentQuestionRow::getId))
                    .collect(Collectors.toList());
        }

        @Override
        public int countQuestions(long assessmentId) {
            return (int) questions.stream().filter(q -> q.getAssessmentId() != null && q.getAssessmentId() == assessmentId).count();
        }

        @Override
        public AssessmentOrderRow findLatestActiveOrder(long userId, long assessmentId) {
            return orders.stream()
                    .filter(o -> o.getUserId() != null && o.getUserId() == userId
                            && o.getAssessmentId() != null && o.getAssessmentId() == assessmentId
                            && ("IN_PROGRESS".equals(o.getStatus()) || "COMPLETED".equals(o.getStatus())))
                    .max(Comparator.comparing(AssessmentOrderRow::getId)).orElse(null);
        }

        @Override
        public AssessmentOrderRow findInProgressOrder(long userId, long assessmentId) {
            return orders.stream()
                    .filter(o -> o.getUserId() != null && o.getUserId() == userId
                            && o.getAssessmentId() != null && o.getAssessmentId() == assessmentId
                            && "IN_PROGRESS".equals(o.getStatus()))
                    .max(Comparator.comparing(AssessmentOrderRow::getId)).orElse(null);
        }

        @Override
        public AssessmentOrderRow findOrderById(long id) {
            return orders.stream().filter(o -> o.getId() != null && o.getId() == id).findFirst().orElse(null);
        }

        @Override
        public int insertOrder(AssessmentOrderRow row) {
            row.setId(orderSeq.incrementAndGet());
            orders.add(row);
            return 1;
        }

        @Override
        public int updateOrderNoAndPaymentNo(long id, String orderNo, String paymentNo, LocalDateTime now) {
            AssessmentOrderRow o = findOrderById(id);
            if (o == null) return 0;
            o.setOrderNo(orderNo);
            o.setPaymentNo(paymentNo);
            o.setUpdatedAt(now);
            return 1;
        }

        @Override
        public int saveDraft(long id, String answers, int progress, LocalDateTime now) {
            AssessmentOrderRow o = findOrderById(id);
            if (o == null || !"IN_PROGRESS".equals(o.getStatus())) return 0;
            o.setAnswers(answers);
            o.setProgress(progress);
            o.setUpdatedAt(now);
            return 1;
        }

        @Override
        public int completeOrder(long id, String answers, String report, int progress, LocalDateTime now) {
            AssessmentOrderRow o = findOrderById(id);
            if (o == null || !"IN_PROGRESS".equals(o.getStatus())) return 0;
            o.setAnswers(answers);
            o.setReport(report);
            o.setProgress(progress);
            o.setStatus("COMPLETED");
            o.setSubmittedAt(now);
            o.setUpdatedAt(now);
            return 1;
        }
    }
}
