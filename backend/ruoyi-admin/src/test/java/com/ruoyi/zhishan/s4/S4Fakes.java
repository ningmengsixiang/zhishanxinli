package com.ruoyi.zhishan.s4;

import com.ruoyi.zhishan.catalog.CatalogQuery;
import com.ruoyi.zhishan.catalog.CatalogRow;
import com.ruoyi.zhishan.catalog.ProductRow;
import com.ruoyi.zhishan.catalog.mapper.CatalogMapper;
import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.presale.ConversationRow;
import com.ruoyi.zhishan.presale.MessageRow;
import com.ruoyi.zhishan.presale.mapper.PresaleMapper;
import com.ruoyi.zhishan.schedule.ScheduleSlotRow;
import com.ruoyi.zhishan.schedule.SpecialRuleRow;
import com.ruoyi.zhishan.s3.S3Fakes;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** S4 L1/L2 测试用内存 Mapper 假实现（语义对齐 MyBatis 接口与 SQL 条件）。 */
public final class S4Fakes {
    private S4Fakes() {}

    // ======================= Product =======================
    public static final class ProductMapperFake implements ProductMapper {
        public final Map<Long, ProductRow> byId = new LinkedHashMap<>();
        private long seq = 0;

        @Override public ProductRow findById(long id) { return byId.containsKey(id) ? copy(byId.get(id)) : null; }

        @Override public List<ProductRow> listByCounselor(long counselorId) {
            List<ProductRow> out = new ArrayList<>();
            for (ProductRow p : byId.values()) if (p.getCounselorId() != null && p.getCounselorId() == counselorId) out.add(copy(p));
            out.sort(Comparator.comparing((ProductRow p) -> p.getSortOrder() == null ? 0 : p.getSortOrder()).thenComparing(ProductRow::getId, Comparator.reverseOrder()));
            return out;
        }

        @Override public List<ProductRow> listOnSaleByCounselor(long counselorId) {
            List<ProductRow> out = new ArrayList<>();
            for (ProductRow p : byId.values()) {
                if (p.getCounselorId() != null && p.getCounselorId() == counselorId && ProductRow.ON_SALE.equals(p.getStatus())) out.add(copy(p));
            }
            out.sort(Comparator.comparing((ProductRow p) -> p.getSortOrder() == null ? 0 : p.getSortOrder()).thenComparing(ProductRow::getId));
            return out;
        }

        @Override public int insert(ProductRow row) {
            row.setId(++seq);
            byId.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int updateContent(ProductRow row) {
            ProductRow cur = byId.get(row.getId());
            if (cur == null || cur.getCounselorId() == null || cur.getCounselorId() != row.getCounselorId()) return 0;
            cur.setCategory(row.getCategory());
            cur.setTitle(row.getTitle());
            cur.setTopicTags(row.getTopicTags());
            cur.setDescription(row.getDescription());
            cur.setMinDurationMin(row.getMinDurationMin());
            cur.setModes(row.getModes());
            cur.setDurationOptions(row.getDurationOptions());
            cur.setUpdatedAt(row.getUpdatedAt());
            return 1;
        }

        @Override public int updateSort(long id, long counselorId, int sortOrder, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || cur.getCounselorId() == null || cur.getCounselorId() != counselorId) return 0;
            cur.setSortOrder(sortOrder);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int submitForReview(long id, long counselorId, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || cur.getCounselorId() == null || cur.getCounselorId() != counselorId) return 0;
            if (!Set.of(ProductRow.DRAFT, ProductRow.OFF_SHELF, ProductRow.REJECTED).contains(cur.getStatus())) return 0;
            cur.setStatus(ProductRow.PENDING_REVIEW);
            cur.setAuditStatus("PENDING");
            cur.setRejectReason(null);
            cur.setForceOffReason(null);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int approve(long id, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || !ProductRow.PENDING_REVIEW.equals(cur.getStatus())) return 0;
            cur.setStatus(ProductRow.ON_SALE);
            cur.setAuditStatus("APPROVED");
            cur.setRejectReason(null);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int reject(long id, String reason, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || !ProductRow.PENDING_REVIEW.equals(cur.getStatus())) return 0;
            cur.setStatus(ProductRow.REJECTED);
            cur.setAuditStatus("REJECTED");
            cur.setRejectReason(reason);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int offShelf(long id, long counselorId, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || cur.getCounselorId() == null || cur.getCounselorId() != counselorId) return 0;
            if (!ProductRow.ON_SALE.equals(cur.getStatus())) return 0;
            cur.setStatus(ProductRow.OFF_SHELF);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        @Override public int forceOffShelf(long id, String reason, LocalDateTime updatedAt) {
            ProductRow cur = byId.get(id);
            if (cur == null || !ProductRow.ON_SALE.equals(cur.getStatus())) return 0;
            cur.setStatus(ProductRow.OFF_SHELF);
            cur.setForceOffReason(reason);
            cur.setUpdatedAt(updatedAt);
            return 1;
        }

        private static ProductRow copy(ProductRow s) {
            ProductRow c = new ProductRow();
            c.setId(s.getId());
            c.setCounselorId(s.getCounselorId());
            c.setCategory(s.getCategory());
            c.setTitle(s.getTitle());
            c.setTopicTags(s.getTopicTags());
            c.setDescription(s.getDescription());
            c.setMinDurationMin(s.getMinDurationMin());
            c.setModes(s.getModes());
            c.setDurationOptions(s.getDurationOptions());
            c.setStatus(s.getStatus());
            c.setAuditStatus(s.getAuditStatus());
            c.setRejectReason(s.getRejectReason());
            c.setForceOffReason(s.getForceOffReason());
            c.setSortOrder(s.getSortOrder());
            c.setUpdatedAt(s.getUpdatedAt());
            c.setCreatedAt(s.getCreatedAt());
            return c;
        }
    }

    // ======================= Schedule =======================
    public static final class ScheduleMapperFake implements ScheduleMapper {
        public final Map<Long, ScheduleSlotRow> slots = new LinkedHashMap<>();
        public final Map<Long, SpecialRuleRow> rules = new LinkedHashMap<>();
        private long seq = 0;
        private long ruleSeq = 0;

        public ScheduleSlotRow seedSlot(long counselorId, String date, LocalDateTime startAt, LocalDateTime endAt, String status) {
            ScheduleSlotRow row = new ScheduleSlotRow();
            row.setCounselorId(counselorId);
            row.setDate(date);
            row.setStartAt(startAt);
            row.setEndAt(endAt);
            row.setStatus(status);
            row.setSource("COUNSELOR");
            slots.put(++seq, row);
            row.setId(seq);
            return copy(row);
        }

        @Override public List<ScheduleSlotRow> listByRange(long counselorId, LocalDateTime from, LocalDateTime to, String status) {
            List<ScheduleSlotRow> out = new ArrayList<>();
            for (ScheduleSlotRow s : slots.values()) {
                if (s.getCounselorId() == null || s.getCounselorId() != counselorId) continue;
                if (s.getStartAt().isBefore(from) || !s.getStartAt().isBefore(to)) continue;
                if (status != null && !status.equals(s.getStatus())) continue;
                out.add(copy(s));
            }
            out.sort(Comparator.comparing(ScheduleSlotRow::getStartAt).thenComparing(ScheduleSlotRow::getId));
            return out;
        }

        @Override public List<Map<String, Object>> appointmentHints(long counselorId, LocalDateTime from, LocalDateTime to) {
            return new ArrayList<>();
        }

        @Override public ScheduleSlotRow findById(long id) { return slots.containsKey(id) ? copy(slots.get(id)) : null; }

        @Override public List<ScheduleSlotRow> listOverlapping(long counselorId, LocalDateTime startAt, LocalDateTime endAt) {
            List<ScheduleSlotRow> out = new ArrayList<>();
            for (ScheduleSlotRow s : slots.values()) {
                if (s.getCounselorId() == null || s.getCounselorId() != counselorId) continue;
                if (s.getStartAt().isBefore(endAt) && s.getEndAt().isAfter(startAt)) out.add(copy(s));
            }
            out.sort(Comparator.comparing(ScheduleSlotRow::getStartAt));
            return out;
        }

        @Override public int insert(ScheduleSlotRow row) {
            row.setId(++seq);
            slots.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int deleteAvailable(long id, long counselorId) {
            ScheduleSlotRow cur = slots.get(id);
            if (cur == null || cur.getCounselorId() == null || cur.getCounselorId() != counselorId
                    || !ScheduleSlotRow.AVAILABLE.equals(cur.getStatus())) return 0;
            slots.remove(id);
            return 1;
        }

        @Override public int deleteAvailableByDate(long counselorId, String date) {
            List<Long> ids = new ArrayList<>();
            for (ScheduleSlotRow s : slots.values()) {
                if (s.getCounselorId() != null && s.getCounselorId() == counselorId && date.equals(s.getDate())
                        && ScheduleSlotRow.AVAILABLE.equals(s.getStatus())) ids.add(s.getId());
            }
            ids.forEach(slots::remove);
            return ids.size();
        }

        @Override public ScheduleSlotRow nextAvailable(long counselorId, LocalDateTime now) {
            List<ScheduleSlotRow> list = listNextAvailable(counselorId, now, 1);
            return list.isEmpty() ? null : list.get(0);
        }

        @Override public List<ScheduleSlotRow> listNextAvailable(long counselorId, LocalDateTime now, int limit) {
            List<ScheduleSlotRow> out = new ArrayList<>();
            for (ScheduleSlotRow s : slots.values()) {
                if (s.getCounselorId() != null && s.getCounselorId() == counselorId
                        && ScheduleSlotRow.AVAILABLE.equals(s.getStatus()) && !s.getStartAt().isBefore(now)) out.add(copy(s));
            }
            out.sort(Comparator.comparing(ScheduleSlotRow::getStartAt).thenComparing(ScheduleSlotRow::getId));
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public List<SpecialRuleRow> listRules(long counselorId) {
            List<SpecialRuleRow> out = new ArrayList<>();
            for (SpecialRuleRow r : rules.values()) if (r.getCounselorId() != null && r.getCounselorId() == counselorId) out.add(copy(r));
            out.sort(Comparator.comparing((SpecialRuleRow r) -> r.getSort() == null ? 0 : r.getSort()).thenComparing(SpecialRuleRow::getId));
            return out;
        }

        @Override public int insertRule(SpecialRuleRow row) {
            row.setId(++ruleSeq);
            rules.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int deleteRules(long counselorId) {
            List<Long> ids = new ArrayList<>();
            for (SpecialRuleRow r : rules.values()) if (r.getCounselorId() != null && r.getCounselorId() == counselorId) ids.add(r.getId());
            ids.forEach(rules::remove);
            return ids.size();
        }

        private static ScheduleSlotRow copy(ScheduleSlotRow s) {
            ScheduleSlotRow c = new ScheduleSlotRow();
            c.setId(s.getId());
            c.setCounselorId(s.getCounselorId());
            c.setDate(s.getDate());
            c.setStartAt(s.getStartAt());
            c.setEndAt(s.getEndAt());
            c.setStatus(s.getStatus());
            c.setOrderId(s.getOrderId());
            c.setAppointmentId(s.getAppointmentId());
            c.setSource(s.getSource());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }

        private static SpecialRuleRow copy(SpecialRuleRow r) {
            SpecialRuleRow c = new SpecialRuleRow();
            c.setId(r.getId());
            c.setCounselorId(r.getCounselorId());
            c.setRuleType(r.getRuleType());
            c.setTitle(r.getTitle());
            c.setContent(r.getContent());
            c.setEnabled(r.getEnabled());
            c.setMinSessions(r.getMinSessions());
            c.setSort(r.getSort());
            c.setCreatedAt(r.getCreatedAt());
            c.setUpdatedAt(r.getUpdatedAt());
            return c;
        }
    }

    // ======================= Catalog =======================
    public static final class CatalogMapperFake implements CatalogMapper {
        public final Map<Long, CatalogRow> counselors = new LinkedHashMap<>();
        public final Set<String> follows = new HashSet<>();
        public final List<String[]> history = new ArrayList<>();
        public CatalogQuery lastQuery;
        public ProductMapperFake productMapper;
        public ScheduleMapperFake scheduleMapper;
        public S3Fakes.CertsFake certs;

        public void seed(CatalogRow row) { counselors.put(row.getId(), row); }

        private List<String> certTypes(long counselorId) {
            List<String> out = new ArrayList<>();
            if (certs == null) return out;
            for (com.ruoyi.zhishan.counselor.CounselorCertRow row : certs.findByCounselor(counselorId)) {
                if ("APPROVED".equals(row.getStatus())) out.add(row.getType());
            }
            return out;
        }

        @Override public List<CatalogRow> searchCounselors(CatalogQuery q) {
            lastQuery = q;
            List<CatalogRow> all = filtered(q);
            all.sort(comparator(q.sort));
            int from = Math.min(q.offset, all.size());
            int to = Math.min(q.offset + q.limit, all.size());
            List<CatalogRow> out = new ArrayList<>();
            for (CatalogRow r : all.subList(from, to)) out.add(copy(r));
            return out;
        }

        @Override public long countCounselors(CatalogQuery q) { return filtered(q).size(); }

        private List<CatalogRow> filtered(CatalogQuery q) {
            List<CatalogRow> out = new ArrayList<>();
            for (CatalogRow r : counselors.values()) {
                if (!visible(r)) continue;
                if (q.category != null && !r.specialtyList().contains(q.category)) continue;
                if (q.city != null && !(q.city.equals(r.getCity()) || q.city.equals(r.getDistrict())
                        || (r.getCity() != null && r.getCity().startsWith(q.city)))) continue;
                if (q.keyword != null && !(contains(r.getName(), q.keyword) || contains(r.getSpecialties(), q.keyword)
                        || contains(r.getTags(), q.keyword) || contains(r.getBio(), q.keyword))) continue;
                if (q.mode != null && productMapper != null) {
                    boolean found = false;
                    for (ProductRow p : productMapper.byId.values()) {
                        if (p.getCounselorId() != null && p.getCounselorId().equals(r.getId()) && ProductRow.ON_SALE.equals(p.getStatus())
                                && p.modeList().stream().anyMatch(m -> q.mode.equals(String.valueOf(m.get("mode"))))) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) continue;
                }
                if (q.quickTag != null && scheduleMapper != null) {
                    switch (q.quickTag) {
                        case "NOW_AVAILABLE" -> {
                            if (!hasSlot(r.getId(), q.now, q.nowPlus2h)) continue;
                        }
                        case "TODAY_AVAILABLE" -> {
                            if (!hasSlot(r.getId(), q.now, q.todayEnd)) continue;
                        }
                        case "PSYCHIATRIST" -> {
                            if (!certTypes(r.getId()).contains("PSYCHIATRIST")) continue;
                        }
                        case "OVERSEAS" -> {
                            if (!r.tagList().contains("海外专家")) continue;
                        }
                        default -> { }
                    }
                }
                out.add(r);
            }
            return out;
        }

        private boolean hasSlot(long counselorId, LocalDateTime from, LocalDateTime to) {
            for (ScheduleSlotRow s : scheduleMapper.slots.values()) {
                if (s.getCounselorId() != null && s.getCounselorId() == counselorId
                        && ScheduleSlotRow.AVAILABLE.equals(s.getStatus())
                        && !s.getStartAt().isBefore(from) && s.getStartAt().isBefore(to)) return true;
            }
            return false;
        }

        private static boolean contains(String haystack, String needle) {
            return haystack != null && haystack.contains(needle);
        }

        private Comparator<CatalogRow> comparator(String sort) {
            Comparator<CatalogRow> byId = Comparator.comparing(CatalogRow::getId);
            if ("RATING_DESC".equals(sort)) {
                return Comparator.comparing((CatalogRow r) -> r.ratingValue() == null ? 0d : r.ratingValue(), Comparator.reverseOrder()).thenComparing(byId);
            }
            if ("EXPERIENCE_DESC".equals(sort)) {
                return Comparator.comparing((CatalogRow r) -> digits(r.getYearsExp()), Comparator.reverseOrder()).thenComparing(byId);
            }
            if ("PRICE_ASC".equals(sort) || "PRICE_DESC".equals(sort)) {
                Comparator<CatalogRow> price = Comparator.<CatalogRow, Integer>comparing(r -> minPrice(r.getId()), Comparator.nullsLast(Comparator.naturalOrder()));
                return ("PRICE_DESC".equals(sort) ? price.reversed() : price).thenComparing(byId);
            }
            return Comparator.comparing((CatalogRow r) -> r.ratingValue() == null ? 0d : r.ratingValue(), Comparator.reverseOrder())
                    .thenComparing(r -> r.serviceCountValue() == null ? 0 : r.serviceCountValue(), Comparator.reverseOrder())
                    .thenComparing(byId);
        }

        private Integer minPrice(long counselorId) {
            if (productMapper == null) return null;
            Integer min = null;
            for (ProductRow p : productMapper.byId.values()) {
                if (p.getCounselorId() != null && p.getCounselorId() == counselorId && ProductRow.ON_SALE.equals(p.getStatus())) {
                    Integer v = p.minPriceCent();
                    if (v != null && (min == null || v < min)) min = v;
                }
            }
            return min;
        }

        private static int digits(String s) {
            if (s == null) return 0;
            String d = s.replaceAll("[^0-9]", "");
            return d.isEmpty() ? 0 : Integer.parseInt(d);
        }

        private boolean visible(CatalogRow r) {
            List<String> types = certTypes(r.getId());
            return r.getName() != null && !r.getName().isBlank()
                    && types.contains("REAL_NAME") && types.stream().anyMatch(t -> !"REAL_NAME".equals(t));
        }

        @Override public CatalogRow findVisibleCounselor(long id) {
            CatalogRow r = counselors.get(id);
            return r != null && visible(r) ? copy(r) : null;
        }

        @Override public List<String> approvedCertTypes(long counselorId) {
            return certTypes(counselorId);
        }

        @Override public int insertFollow(long userId, long counselorId, LocalDateTime createdAt) {
            return follows.add(userId + ":" + counselorId) ? 1 : 0;
        }

        @Override public int deleteFollow(long userId, long counselorId) {
            return follows.remove(userId + ":" + counselorId) ? 1 : 0;
        }

        @Override public int existsFollow(long userId, long counselorId) {
            return follows.contains(userId + ":" + counselorId) ? 1 : 0;
        }

        @Override public List<Long> followedIds(long userId, List<Long> ids) {
            List<Long> out = new ArrayList<>();
            for (Long id : ids) if (follows.contains(userId + ":" + id)) out.add(id);
            return out;
        }

        @Override public int countFollowers(long counselorId) {
            int n = 0;
            for (String f : follows) if (f.endsWith(":" + counselorId)) n++;
            return n;
        }

        @Override public int insertSearchHistory(long userId, String keyword, LocalDateTime createdAt) {
            history.add(new String[]{String.valueOf(userId), keyword});
            return 1;
        }

        @Override public List<String> recentKeywords(long userId, int limit) {
            List<String> out = new ArrayList<>();
            for (int i = history.size() - 1; i >= 0 && out.size() < limit; i--) {
                if (history.get(i)[0].equals(String.valueOf(userId))) out.add(history.get(i)[1]);
            }
            return out;
        }

        @Override public int clearSearchHistory(long userId) {
            history.removeIf(h -> h[0].equals(String.valueOf(userId)));
            return 1;
        }

        @Override public List<String> hotKeywords(int limit) {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (String[] h : history) counts.merge(h[1], 1, Integer::sum);
            List<String> keys = new ArrayList<>(counts.keySet());
            keys.sort((a, b) -> Integer.compare(counts.get(b), counts.get(a)));
            return keys.size() <= limit ? keys : new ArrayList<>(keys.subList(0, limit));
        }

        @Override public List<Map<String, Object>> listAlbums(long counselorId) { return new ArrayList<>(); }

        private static CatalogRow copy(CatalogRow s) {
            CatalogRow c = new CatalogRow();
            c.setId(s.getId());
            c.setUserId(s.getUserId());
            c.setName(s.getName());
            c.setAvatar(s.getAvatar());
            c.setBio(s.getBio());
            c.setCity(s.getCity());
            c.setDistrict(s.getDistrict());
            c.setYearsExp(s.getYearsExp());
            c.setAuditBadgeYear(s.getAuditBadgeYear());
            c.setRating(s.getRating());
            c.setServiceCount(s.getServiceCount());
            c.setWorkStatus(s.getWorkStatus());
            c.setPresaleEnabled(s.getPresaleEnabled());
            c.setTitleTags(s.getTitleTags());
            c.setSpecialties(s.getSpecialties());
            c.setTags(s.getTags());
            return c;
        }
    }

    // ======================= Presale =======================
    public static final class PresaleMapperFake implements PresaleMapper {
        public final Map<Long, ConversationRow> conversations = new LinkedHashMap<>();
        public final List<MessageRow> messages = new ArrayList<>();
        private long seq = 0;
        private long msgSeq = 0;

        @Override public ConversationRow findPresale(long userId, long counselorId) {
            ConversationRow found = null;
            for (ConversationRow c : conversations.values()) {
                if ("PRESALE".equals(c.getType()) && c.getUserId() != null && c.getUserId() == userId
                        && c.getCounselorId() != null && c.getCounselorId() == counselorId) {
                    if (found == null || c.getId() > found.getId()) found = c;
                }
            }
            return found == null ? null : copy(found);
        }

        @Override public ConversationRow findConversation(long id) {
            return conversations.containsKey(id) ? copy(conversations.get(id)) : null;
        }

        @Override public int insertConversation(ConversationRow row) {
            row.setId(++seq);
            conversations.put(row.getId(), copy(row));
            return 1;
        }

        @Override public int maxSeq(long sessionId) {
            int max = 0;
            for (MessageRow m : messages) if (m.getSessionId() != null && m.getSessionId() == sessionId) max = Math.max(max, m.getSeq());
            return max;
        }

        @Override public int countUserMessagesSince(long sessionId, long senderId, LocalDateTime from) {
            int n = 0;
            for (MessageRow m : messages) {
                if (m.getSessionId() != null && m.getSessionId() == sessionId && m.getSenderId() != null && m.getSenderId() == senderId
                        && "USER".equals(m.getSenderRole()) && "TEXT".equals(m.getType())
                        && m.getCreatedAt() != null && !m.getCreatedAt().isBefore(from)) n++;
            }
            return n;
        }

        @Override public int insertMessage(MessageRow row) {
            row.setId(++msgSeq);
            messages.add(copy(row));
            return 1;
        }

        private static ConversationRow copy(ConversationRow s) {
            ConversationRow c = new ConversationRow();
            c.setId(s.getId());
            c.setType(s.getType());
            c.setOrderId(s.getOrderId());
            c.setUserId(s.getUserId());
            c.setCounselorId(s.getCounselorId());
            c.setStatus(s.getStatus());
            c.setReadOnly(s.getReadOnly());
            c.setStartedAt(s.getStartedAt());
            c.setEndedAt(s.getEndedAt());
            c.setEndReason(s.getEndReason());
            c.setVersion(s.getVersion());
            c.setCreatedAt(s.getCreatedAt());
            c.setUpdatedAt(s.getUpdatedAt());
            return c;
        }

        private static MessageRow copy(MessageRow s) {
            MessageRow c = new MessageRow();
            c.setId(s.getId());
            c.setSessionId(s.getSessionId());
            c.setSeq(s.getSeq());
            c.setSenderId(s.getSenderId());
            c.setSenderRole(s.getSenderRole());
            c.setType(s.getType());
            c.setContent(s.getContent());
            c.setClientMsgId(s.getClientMsgId());
            c.setCreatedAt(s.getCreatedAt());
            c.setRecalledAt(s.getRecalledAt());
            c.setRiskFlag(s.getRiskFlag());
            return c;
        }
    }
}