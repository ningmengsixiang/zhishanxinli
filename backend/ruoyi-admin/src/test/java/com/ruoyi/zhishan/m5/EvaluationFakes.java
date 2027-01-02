package com.ruoyi.zhishan.m5;

import com.ruoyi.zhishan.evaluation.EvaluationRow;
import com.ruoyi.zhishan.evaluation.mapper.EvaluationMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;

/** M5 评价内存 Fake：模拟 evaluation 一单一评唯一键、回复标记 CAS、分页/聚合与咨询师评分回写。 */
public final class EvaluationFakes {
    private EvaluationFakes() {}

    public static final class EvaluationMapperFake implements EvaluationMapper {
        public final Map<Long, EvaluationRow> rows = new LinkedHashMap<>();
        public final Map<Long, String> counselorRatings = new HashMap<>();
        private long seq = 0;

        @Override public EvaluationRow findById(long id) {
            return rows.containsKey(id) ? copy(rows.get(id)) : null;
        }

        @Override public EvaluationRow findByOrderId(long orderId) {
            for (EvaluationRow r : rows.values()) {
                if (r.getOrderId() != null && r.getOrderId() == orderId) return copy(r);
            }
            return null;
        }

        @Override public int insert(EvaluationRow row) {
            if (findByOrderId(row.getOrderId()) != null) throw new DuplicateKeyException("uk_evaluation_order");
            row.setId(++seq);
            rows.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int markReplied(long id, String replyContent, LocalDateTime repliedAt) {
            EvaluationRow cur = rows.get(id);
            if (cur == null || cur.getReplyContent() != null) return 0;
            cur.setReplyContent(replyContent);
            cur.setRepliedAt(repliedAt);
            return 1;
        }

        @Override public List<EvaluationRow> listByCounselor(long counselorId, int offset, int limit) {
            List<EvaluationRow> all = new ArrayList<>();
            for (EvaluationRow r : rows.values()) {
                if (r.getCounselorId() != null && r.getCounselorId() == counselorId) all.add(copy(r));
            }
            all.sort(Comparator.comparing(EvaluationRow::getCreatedAt, Comparator.reverseOrder())
                    .thenComparing(EvaluationRow::getId, Comparator.reverseOrder()));
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countByCounselor(long counselorId) {
            int n = 0;
            for (EvaluationRow r : rows.values()) {
                if (r.getCounselorId() != null && r.getCounselorId() == counselorId) n++;
            }
            return n;
        }

        @Override public Double avgRatingByCounselor(long counselorId) {
            int n = 0;
            int sum = 0;
            for (EvaluationRow r : rows.values()) {
                if (r.getCounselorId() != null && r.getCounselorId() == counselorId && r.getRating() != null) {
                    sum += r.getRating();
                    n++;
                }
            }
            return n == 0 ? null : (double) sum / n;
        }

        @Override public List<Map<String, Object>> countByRating(long counselorId) {
            Map<Integer, Long> byRating = new LinkedHashMap<>();
            for (EvaluationRow r : rows.values()) {
                if (r.getCounselorId() != null && r.getCounselorId() == counselorId && r.getRating() != null) {
                    byRating.merge(r.getRating(), 1L, Long::sum);
                }
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map.Entry<Integer, Long> e : byRating.entrySet()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("rating", e.getKey());
                m.put("cnt", e.getValue());
                out.add(m);
            }
            return out;
        }

        @Override public int updateCounselorRating(long counselorId, String rating) {
            counselorRatings.put(counselorId, rating);
            return 1;
        }

        private static EvaluationRow copy(EvaluationRow r) {
            EvaluationRow c = new EvaluationRow();
            c.setId(r.getId());
            c.setOrderId(r.getOrderId());
            c.setUserId(r.getUserId());
            c.setCounselorId(r.getCounselorId());
            c.setRating(r.getRating());
            c.setTags(r.getTags());
            c.setContent(r.getContent());
            c.setAnonymous(r.getAnonymous());
            c.setReplyContent(r.getReplyContent());
            c.setRepliedAt(r.getRepliedAt());
            c.setCreatedAt(r.getCreatedAt());
            return c;
        }
    }
}
