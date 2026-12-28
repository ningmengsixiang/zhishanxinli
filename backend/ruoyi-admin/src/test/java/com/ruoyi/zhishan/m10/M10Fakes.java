package com.ruoyi.zhishan.m10;

import com.ruoyi.zhishan.content.ContentItemRow;
import com.ruoyi.zhishan.content.HomeSlotRow;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/** M10 内容测试假实现：内存 content_item / home_slot。 */
public final class M10Fakes {
    private M10Fakes() { }

    public static final class ContentMapperFake implements ContentMapper {
        private final AtomicLong contentSeq = new AtomicLong(0);
        private final AtomicLong slotSeq = new AtomicLong(0);
        public final List<ContentItemRow> contents = new CopyOnWriteArrayList<>();
        public final List<HomeSlotRow> slots = new CopyOnWriteArrayList<>();

        public ContentItemRow seedContent(String type, String title, String category, String status, int sort, int durationMin) {
            ContentItemRow c = new ContentItemRow();
            c.setId(contentSeq.incrementAndGet());
            c.setType(type);
            c.setTitle(title);
            c.setSummary(title + " 摘要");
            c.setCoverUrl("https://cdn.test/cover/" + c.getId() + ".png");
            c.setBodyUrl("https://cdn.test/body/" + c.getId());
            c.setDurationMin(durationMin);
            c.setCategory(category);
            c.setStatus(status);
            c.setSort(sort);
            c.setPublishedAt("PUBLISHED".equals(status) ? LocalDateTime.of(2026, 12, 28, 9, 0) : null);
            c.setCreatedAt(LocalDateTime.of(2026, 12, 28, 8, 0));
            c.setUpdatedAt(c.getCreatedAt());
            contents.add(c);
            return c;
        }

        public HomeSlotRow seedSlot(String code, String title, String status, int sort, LocalDateTime startAt, LocalDateTime endAt) {
            HomeSlotRow s = new HomeSlotRow();
            s.setId(slotSeq.incrementAndGet());
            s.setSlotCode(code);
            s.setTitle(title);
            s.setImageUrl("https://cdn.test/slot/" + s.getId() + ".png");
            s.setLinkType("PAGE");
            s.setLinkValue("/p/" + s.getId());
            s.setStartAt(startAt);
            s.setEndAt(endAt);
            s.setStatus(status);
            s.setSort(sort);
            s.setCreatedAt(LocalDateTime.of(2026, 12, 28, 8, 0));
            s.setUpdatedAt(s.getCreatedAt());
            slots.add(s);
            return s;
        }

        @Override public List<ContentItemRow> listPublishedContents(String type, String category, int offset, int limit) {
            List<ContentItemRow> all = contents.stream()
                    .filter(c -> "PUBLISHED".equals(c.getStatus()))
                    .filter(c -> type == null || type.equals(c.getType()))
                    .filter(c -> category == null || category.equals(c.getCategory()))
                    .sorted(Comparator.comparing((ContentItemRow c) -> c.getSort() == null ? 0 : c.getSort())
                            .thenComparing(ContentItemRow::getId))
                    .collect(Collectors.toList());
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countPublishedContents(String type, String category) {
            return (int) contents.stream()
                    .filter(c -> "PUBLISHED".equals(c.getStatus()))
                    .filter(c -> type == null || type.equals(c.getType()))
                    .filter(c -> category == null || category.equals(c.getCategory()))
                    .count();
        }

        @Override public List<Map<String, Object>> countPublishedByType() {
            Map<String, Long> m = new LinkedHashMap<>();
            for (ContentItemRow c : contents) {
                if ("PUBLISHED".equals(c.getStatus())) m.merge(c.getType(), 1L, Long::sum);
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map.Entry<String, Long> e : m.entrySet()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("type", e.getKey());
                row.put("cnt", e.getValue());
                out.add(row);
            }
            return out;
        }

        @Override public List<Map<String, Object>> countPublishedByCategory() {
            Map<String, Long> m = new LinkedHashMap<>();
            for (ContentItemRow c : contents) {
                if ("PUBLISHED".equals(c.getStatus()) && c.getCategory() != null) m.merge(c.getCategory(), 1L, Long::sum);
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map.Entry<String, Long> e : m.entrySet()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("category", e.getKey());
                row.put("cnt", e.getValue());
                out.add(row);
            }
            return out;
        }

        @Override public List<HomeSlotRow> listActiveSlots(LocalDateTime now) {
            return slots.stream()
                    .filter(s -> "PUBLISHED".equals(s.getStatus()))
                    .filter(s -> s.getStartAt() == null || !s.getStartAt().isAfter(now))
                    .filter(s -> s.getEndAt() == null || !s.getEndAt().isBefore(now))
                    .sorted(Comparator.comparing((HomeSlotRow s) -> s.getSort() == null ? 0 : s.getSort())
                            .thenComparing(HomeSlotRow::getId))
                    .collect(Collectors.toList());
        }

        @Override public List<HomeSlotRow> listAdminSlots(int offset, int limit) {
            List<HomeSlotRow> all = slots.stream()
                    .sorted(Comparator.comparing((HomeSlotRow s) -> s.getSort() == null ? 0 : s.getSort())
                            .thenComparing(HomeSlotRow::getId))
                    .collect(Collectors.toList());
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countSlots() { return slots.size(); }

        @Override public HomeSlotRow findSlotById(long id) {
            return slots.stream().filter(s -> s.getId() != null && s.getId() == id).findFirst().orElse(null);
        }

        @Override public int updateSlot(long id, String title, String imageUrl, String linkType, String linkValue,
                                       LocalDateTime startAt, LocalDateTime endAt, String status, int sort, LocalDateTime now) {
            HomeSlotRow s = findSlotById(id);
            if (s == null) return 0;
            s.setTitle(title); s.setImageUrl(imageUrl); s.setLinkType(linkType); s.setLinkValue(linkValue);
            s.setStartAt(startAt); s.setEndAt(endAt); s.setStatus(status); s.setSort(sort); s.setUpdatedAt(now);
            return 1;
        }

        @Override public List<ContentItemRow> listAdminContents(String type, String status, int offset, int limit) {
            List<ContentItemRow> all = contents.stream()
                    .filter(c -> type == null || type.equals(c.getType()))
                    .filter(c -> status == null || status.equals(c.getStatus()))
                    .sorted(Comparator.comparing((ContentItemRow c) -> c.getSort() == null ? 0 : c.getSort())
                            .thenComparing(ContentItemRow::getId))
                    .collect(Collectors.toList());
            if (offset >= all.size()) return List.of();
            return new ArrayList<>(all.subList(offset, Math.min(all.size(), offset + limit)));
        }

        @Override public int countAdminContents(String type, String status) {
            return (int) contents.stream()
                    .filter(c -> type == null || type.equals(c.getType()))
                    .filter(c -> status == null || status.equals(c.getStatus()))
                    .count();
        }

        @Override public ContentItemRow findContentById(long id) {
            return contents.stream().filter(c -> c.getId() != null && c.getId() == id).findFirst().orElse(null);
        }

        @Override public int updateContentStatus(long id, String status, LocalDateTime now) {
            ContentItemRow c = findContentById(id);
            if (c == null) return 0;
            c.setStatus(status);
            if ("PUBLISHED".equals(status) && c.getPublishedAt() == null) c.setPublishedAt(now);
            c.setUpdatedAt(now);
            return 1;
        }
    }
}