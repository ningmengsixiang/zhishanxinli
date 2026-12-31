package com.ruoyi.zhishan.m6;

import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.listen.DispatchRecordRow;
import com.ruoyi.zhishan.listen.ListeningCatalogService;
import com.ruoyi.zhishan.listen.ListeningPackageRow;
import com.ruoyi.zhishan.listen.ListeningQuery;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import com.ruoyi.zhishan.m2.M2Fakes;
import com.ruoyi.zhishan.order.OrderRow;
import com.ruoyi.zhishan.s3.S3Fakes;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** M6 倾听测试用内存 Mapper 假实现（语义对齐 ListenMapper SQL）。 */
public final class ListenFakes {
    private ListenFakes() {}

    public static final class ListenMapperFake implements ListenMapper {
        public final Map<Long, ListeningPackageRow> packages = new HashMap<>();
        public final Map<Long, DispatchRecordRow> dispatches = new HashMap<>();
        private final S3Fakes.CounselorsFake counselors;
        private final S3Fakes.CertsFake certs;
        private final M2Fakes.OrderMapperFake orderMapper;
        private long pkgSeq = 0;
        private long dispatchSeq = 0;

        public ListenMapperFake(S3Fakes.CounselorsFake counselors, S3Fakes.CertsFake certs,
                                M2Fakes.OrderMapperFake orderMapper) {
            this.counselors = counselors;
            this.certs = certs;
            this.orderMapper = orderMapper;
        }

        public long seedPackage(long counselorId, String name, long priceCent, int durationMin, boolean welfare) {
            ListeningPackageRow p = new ListeningPackageRow();
            p.setCounselorId(counselorId);
            p.setName(name);
            p.setPriceCent(priceCent);
            p.setDurationMin(durationMin);
            p.setIsWelfare(welfare);
            p.setStatus(ListeningPackageRow.STATUS_ON_SALE);
            insertPackage(p);
            return p.getId();
        }

        private static ListeningPackageRow copyPkg(ListeningPackageRow s) {
            if (s == null) return null;
            ListeningPackageRow r = new ListeningPackageRow();
            r.setId(s.getId());
            r.setCounselorId(s.getCounselorId());
            r.setName(s.getName());
            r.setPriceCent(s.getPriceCent());
            r.setDurationMin(s.getDurationMin());
            r.setIsWelfare(s.getIsWelfare());
            r.setStatus(s.getStatus());
            return r;
        }

        private static DispatchRecordRow copyDispatch(DispatchRecordRow s) {
            if (s == null) return null;
            DispatchRecordRow r = new DispatchRecordRow();
            r.setId(s.getId());
            r.setOrderId(s.getOrderId());
            r.setCounselorId(s.getCounselorId());
            r.setStatus(s.getStatus());
            r.setTimeoutAt(s.getTimeoutAt());
            r.setAcceptedAt(s.getAcceptedAt());
            r.setFailReason(s.getFailReason());
            r.setCreatedAt(s.getCreatedAt());
            return r;
        }

        private boolean approved(long counselorId, String type) {
            long bestId = -1;
            String bestStatus = null;
            for (var row : certs.byId.values()) {
                if (row.getCounselorId() != null && row.getCounselorId() == counselorId && type.equals(row.getType())) {
                    if (row.getId() != null && row.getId() > bestId) {
                        bestId = row.getId();
                        bestStatus = row.getStatus();
                    }
                }
            }
            return "APPROVED".equals(bestStatus);
        }

        private boolean listenSwitchOn(String v) {
            return v != null && ("true".equalsIgnoreCase(v) || "1".equals(v) || "ON".equalsIgnoreCase(v));
        }

        private boolean visible(CounselorRow c) {
            if (c == null || !"ACTIVE".equals(c.getAccountStatus())) return false;
            if (c.getName() == null || c.getName().isBlank()) return false;
            if (!listenSwitchOn(c.getSwitchListen())) return false;
            if (!"ONLINE".equals(c.getWorkStatus()) && !"BUSY".equals(c.getWorkStatus())) return false;
            return approved(c.getId(), "REAL_NAME") && approved(c.getId(), "LISTENER");
        }

        private boolean matches(CounselorRow c, ListeningQuery q) {
            if (q.getGender() != null && !q.getGender().isEmpty() && !q.getGender().equals(c.getGender())) return false;
            if (q.getAgeRange() != null && !q.getAgeRange().isEmpty() && !q.getAgeRange().equals(c.getAgeRange())) return false;
            if (q.getSpecialties() != null && !q.getSpecialties().isEmpty()) {
                List<String> own = ListeningCatalogService.parseJsonListValue(c.getSpecialties());
                boolean hit = false;
                for (String sp : q.getSpecialties()) if (own.contains(sp)) { hit = true; break; }
                if (!hit) return false;
            }
            return true;
        }

        private long minPrice(long counselorId) {
            long min = Long.MAX_VALUE;
            for (ListeningPackageRow p : packages.values()) {
                if (p.getCounselorId() == counselorId && ListeningPackageRow.STATUS_ON_SALE.equals(p.getStatus())) {
                    min = Math.min(min, p.priceCentValue());
                }
            }
            return min == Long.MAX_VALUE ? 0L : min;
        }

        private static double rating(CounselorRow c) {
            try {
                return c.getRating() == null || c.getRating().isBlank() ? 0.0 : Double.parseDouble(c.getRating().trim());
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }

        private static int serviceCount(CounselorRow c) {
            try {
                return c.getServiceCount() == null || c.getServiceCount().isBlank() ? 0 : Integer.parseInt(c.getServiceCount().trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        private List<CounselorRow> visibleList(ListeningQuery q) {
            List<CounselorRow> out = new ArrayList<>();
            for (Long id : new ArrayList<>(counselors.byId.keySet())) {
                CounselorRow c = counselors.findById(id);
                if (visible(c) && matches(c, q == null ? new ListeningQuery() : q)) out.add(c);
            }
            String sort = q == null || q.getSort() == null ? "COMPREHENSIVE" : q.getSort();
            Comparator<CounselorRow> cmp;
            switch (sort) {
                case "PRICE_ASC" -> cmp = Comparator.comparingLong((CounselorRow c) -> minPrice(c.getId()))
                        .thenComparing(CounselorRow::getId);
                case "PRICE_DESC" -> cmp = Comparator.comparingLong((CounselorRow c) -> minPrice(c.getId())).reversed()
                        .thenComparing(CounselorRow::getId);
                case "RATING_DESC" -> cmp = Comparator.comparingDouble(ListenFakes.ListenMapperFake::rating).reversed()
                        .thenComparing(CounselorRow::getId);
                default -> cmp = Comparator.comparingInt((CounselorRow c) -> "ONLINE".equals(c.getWorkStatus()) ? 0 : 1)
                        .thenComparing(Comparator.comparingDouble(ListenFakes.ListenMapperFake::rating).reversed())
                        .thenComparing(Comparator.comparingInt(ListenFakes.ListenMapperFake::serviceCount).reversed())
                        .thenComparing(CounselorRow::getId);
            }
            out.sort(cmp);
            return out;
        }

        @Override public List<CounselorRow> searchListeningCounselors(ListeningQuery q) {
            List<CounselorRow> all = visibleList(q);
            int from = Math.min(q.getOffset(), all.size());
            int to = Math.min(from + q.getLimit(), all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override public long countListeningCounselors(ListeningQuery q) {
            return visibleList(q).size();
        }

        @Override public CounselorRow findListeningCounselor(long id) {
            CounselorRow c = counselors.findById(id);
            return visible(c) ? c : null;
        }

        @Override public List<ListeningPackageRow> listOnSalePackages(long counselorId) {
            List<ListeningPackageRow> out = new ArrayList<>();
            for (ListeningPackageRow p : packages.values()) {
                if (p.getCounselorId() != null && p.getCounselorId() == counselorId
                        && ListeningPackageRow.STATUS_ON_SALE.equals(p.getStatus())) out.add(copyPkg(p));
            }
            out.sort(Comparator.comparingLong(ListeningPackageRow::priceCentValue)
                    .thenComparingInt(ListeningPackageRow::durationMinValue)
                    .thenComparing(ListeningPackageRow::getId));
            return out;
        }

        @Override public ListeningPackageRow findPackageById(long id) {
            return copyPkg(packages.get(id));
        }

        @Override public int insertPackage(ListeningPackageRow row) {
            row.setId(++pkgSeq);
            packages.put(row.getId(), copyPkg(row));
            return 1;
        }

        @Override public List<ListeningPackageRow> listPackagesByCounselor(long counselorId) {
            List<ListeningPackageRow> out = new ArrayList<>();
            for (ListeningPackageRow p : packages.values()) {
                if (p.getCounselorId() != null && p.getCounselorId() == counselorId) out.add(copyPkg(p));
            }
            out.sort(Comparator.comparing((ListeningPackageRow p) -> !ListeningPackageRow.STATUS_ON_SALE.equals(p.getStatus()))
                    .thenComparingLong(ListeningPackageRow::priceCentValue).thenComparing(ListeningPackageRow::getId));
            return out;
        }

        @Override public int updatePackage(ListeningPackageRow row) {
            ListeningPackageRow cur = packages.get(row.getId());
            if (cur == null || cur.getCounselorId() == null || !cur.getCounselorId().equals(row.getCounselorId())) return 0;
            packages.put(row.getId(), copyPkg(row));
            return 1;
        }

        @Override public int updatePackageStatus(long id, String status) {
            ListeningPackageRow cur = packages.get(id);
            if (cur == null) return 0;
            cur.setStatus(status);
            return 1;
        }

        @Override public List<Map<String, Object>> adminListPackages(String kw, String st, int offset, int limit) {
            List<Map<String, Object>> all = adminFilter(kw, st);
            int from = Math.min(offset, all.size());
            int to = Math.min(from + limit, all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override public long adminCountPackages(String kw, String st) {
            return adminFilter(kw, st).size();
        }

        private List<Map<String, Object>> adminFilter(String kw, String st) {
            List<Map<String, Object>> all = new ArrayList<>();
            for (ListeningPackageRow p : packages.values()) {
                if (st != null && !st.equals(p.getStatus())) continue;
                if (kw != null && (p.getName() == null || !p.getName().contains(kw.replace("%", "")))) continue;
                Map<String, Object> m = new HashMap<>();
                m.put("id", p.getId()); m.put("counselorId", p.getCounselorId()); m.put("name", p.getName());
                m.put("priceCent", p.priceCentValue()); m.put("durationMin", p.durationMinValue());
                m.put("isWelfare", p.welfare()); m.put("status", p.getStatus());
                all.add(m);
            }
            all.sort((a, b) -> Long.compare(((Number) b.get("id")).longValue(), ((Number) a.get("id")).longValue()));
            return all;
        }

        @Override public int insertDispatch(DispatchRecordRow row) {
            for (DispatchRecordRow d : dispatches.values()) {
                if (DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())
                        && d.getOrderId() != null && d.getOrderId().equals(row.getOrderId())) {
                    throw new org.springframework.dao.DuplicateKeyException("uk_dispatch_waiting_order");
                }
            }
            row.setId(++dispatchSeq);
            dispatches.put(row.getId(), copyDispatch(row));
            return 1;
        }

        @Override public DispatchRecordRow findDispatchById(long id) {
            return copyDispatch(dispatches.get(id));
        }

        @Override public DispatchRecordRow findLatestDispatchByOrder(long orderId) {
            DispatchRecordRow best = null;
            for (DispatchRecordRow d : dispatches.values()) {
                if (d.getOrderId() != null && d.getOrderId() == orderId && (best == null || d.getId() > best.getId())) best = d;
            }
            return copyDispatch(best);
        }

        @Override public int markDispatchAccepted(long id, LocalDateTime acceptedAt) {
            DispatchRecordRow d = dispatches.get(id);
            if (d == null || !DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())) return 0;
            d.setStatus(DispatchRecordRow.STATUS_ACCEPTED);
            d.setAcceptedAt(acceptedAt);
            return 1;
        }

        @Override public int markDispatchTimeout(long id, String failReason) {
            DispatchRecordRow d = dispatches.get(id);
            if (d == null || !DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())) return 0;
            d.setStatus(DispatchRecordRow.STATUS_FAILED_TIMEOUT);
            d.setFailReason(failReason);
            return 1;
        }

        @Override public int markDispatchCanceled(long id, String failReason) {
            DispatchRecordRow d = dispatches.get(id);
            if (d == null || !DispatchRecordRow.STATUS_WAITING.equals(d.getStatus())) return 0;
            d.setStatus(DispatchRecordRow.STATUS_CANCELED);
            d.setFailReason(failReason);
            return 1;
        }

        @Override public List<DispatchRecordRow> listDispatchesByCounselor(long counselorId, String status, int offset, int limit) {
            List<DispatchRecordRow> all = new ArrayList<>();
            for (DispatchRecordRow d : dispatches.values()) {
                if (d.getCounselorId() == null || d.getCounselorId() != counselorId) continue;
                if (status != null && !status.isEmpty() && !status.equals(d.getStatus())) continue;
                all.add(copyDispatch(d));
            }
            all.sort(Comparator.comparing(DispatchRecordRow::getId).reversed());
            int from = Math.min(offset, all.size());
            int to = Math.min(from + limit, all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override public long countDispatchesByCounselor(long counselorId, String status) {
            long n = 0;
            for (DispatchRecordRow d : dispatches.values()) {
                if (d.getCounselorId() != null && d.getCounselorId() == counselorId
                        && (status == null || status.isEmpty() || status.equals(d.getStatus()))) n++;
            }
            return n;
        }

        @Override public List<Long> findWaitingTimeoutIds(LocalDateTime now, int limit) {
            List<Long> out = new ArrayList<>();
            for (DispatchRecordRow d : dispatches.values()) {
                if (DispatchRecordRow.STATUS_WAITING.equals(d.getStatus()) && d.getTimeoutAt() != null
                        && !d.getTimeoutAt().isAfter(now)) out.add(d.getId());
            }
            out.sort(Long::compareTo);
            return out.size() <= limit ? out : new ArrayList<>(out.subList(0, limit));
        }

        @Override public int countDispatchByCounselorAndStatus(long counselorId, String status) {
            int n = 0;
            for (DispatchRecordRow d : dispatches.values()) {
                if (d.getCounselorId() != null && d.getCounselorId() == counselorId && status.equals(d.getStatus())) n++;
            }
            return n;
        }

        @Override public int countWelfareCompleted(long counselorId) {
            int n = 0;
            for (OrderRow o : orderMapper.orders.values()) {
                if ("LISTENING".equals(o.getType()) && o.getCounselorId() != null && o.getCounselorId() == counselorId
                        && o.getPaidAmountCent() != null && o.getPaidAmountCent() == 0
                        && "COMPLETED".equals(o.getStatus())) n++;
            }
            return n;
        }
    }
}