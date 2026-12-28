package com.ruoyi.zhishan.content;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.content.mapper.ContentMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M10 心理百科与首页运营位服务（TK-040）：
 * API-CONTENT-01 GET /api/v1/app/meditations（首页运营位 + 百科分类/分页/内容流）；
 * API-ADMIN-13 / API-ADMIN-14 的 service 层实现（admin HTTP 与 RBAC/审计归 TK-045）。
 * 口径见 DCF-014。
 */
@Service
public class ContentService {
    public static final int PAGE_SIZE = 10;
    public static final int ADMIN_PAGE_SIZE = 20;
    public static final List<String> QUESTION_CATEGORIES = List.of("恋爱情感", "婚姻家庭", "情绪压力", "人际关系", "个人成长");
    private static final List<String> TYPES = List.of("ARTICLE", "VIDEO", "COURSE", "MEDITATION");
    private static final Map<String, String> TYPE_ALIASES = Map.of(
            "文章", "ARTICLE", "视频", "VIDEO", "课程", "COURSE", "冥想", "MEDITATION");
    private static final List<String> CONTENT_STATUSES = List.of("DRAFT", "PUBLISHED", "OFFLINE");
    private static final List<String> SLOT_STATUSES = List.of("DRAFT", "PUBLISHED", "OFFLINE");
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final ContentMapper mapper;
    private final Clock clock;

    public ContentService(ContentMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ API-CONTENT-01

    public Map<String, Object> meditations(String cursor, String typeRaw, String categoryRaw) {
        int offset = parseCursor(cursor);
        String type = parseType(typeRaw, true);
        String category = blankToNull(categoryRaw);
        LocalDateTime now = nowLocal();
        List<Map<String, Object>> slots = new ArrayList<>();
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (String code : List.of("BANNER", "SERVICE_ENTRY", "GUIDE", "RECOMMEND")) grouped.put(code, new ArrayList<>());
        for (HomeSlotRow s : mapper.listActiveSlots(now)) {
            Map<String, Object> v = slotView(s);
            slots.add(v);
            grouped.computeIfAbsent(s.getSlotCode(), k -> new ArrayList<>()).add(v);
        }
        Map<String, Object> home = new LinkedHashMap<>();
        home.put("banners", grouped.get("BANNER"));
        home.put("services", grouped.get("SERVICE_ENTRY"));
        home.put("guides", grouped.get("GUIDE"));
        home.put("recommendations", grouped.get("RECOMMEND"));

        int total = mapper.countPublishedContents(type, category);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ContentItemRow r : mapper.listPublishedContents(type, category, offset, PAGE_SIZE)) {
            items.add(itemView(r, true));
        }
        int nextOffset = offset + items.size();
        boolean hasMore = nextOffset < total;

        Map<String, Long> typeCounts = new LinkedHashMap<>();
        for (String t : TYPES) typeCounts.put(t, 0L);
        for (Map<String, Object> row : mapper.countPublishedByType()) {
            Object k = row.get("type");
            Object c = row.get("cnt");
            if (k != null && typeCounts.containsKey(String.valueOf(k)) && c instanceof Number n) {
                typeCounts.put(String.valueOf(k), n.longValue());
            }
        }
        List<Map<String, Object>> tabs = new ArrayList<>();
        tabs.add(tab("ALL", "全部", typeCounts.values().stream().mapToLong(Long::longValue).sum()));
        for (String t : TYPES) tabs.add(tab(t, typeLabel(t), typeCounts.getOrDefault(t, 0L)));

        List<Map<String, Object>> categories = new ArrayList<>();
        for (Map<String, Object> row : mapper.countPublishedByCategory()) {
            if (row.get("category") == null) continue;
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("category", String.valueOf(row.get("category")));
            c.put("count", row.get("cnt") instanceof Number n ? n.intValue() : 0);
            categories.add(c);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("home", home);
        out.put("homeSlots", slots);
        out.put("questionCategories", QUESTION_CATEGORIES);
        out.put("tabs", tabs);
        out.put("categories", categories);
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "c:" + nextOffset : null);
        return out;
    }

    // ------------------------------------------------------------------ API-ADMIN-13 首页运营位（服务层）

    public Map<String, Object> adminListHomeSlots(String cursor) {
        int offset = parseCursorWithPrefix(cursor, "s");
        int total = mapper.countSlots();
        List<Map<String, Object>> items = new ArrayList<>();
        for (HomeSlotRow r : mapper.listAdminSlots(offset, ADMIN_PAGE_SIZE)) items.add(slotView(r));
        int nextOffset = offset + items.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", ADMIN_PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "s:" + nextOffset : null);
        return out;
    }

    @Transactional
    public Map<String, Object> adminUpdateHomeSlot(long id, Map<String, Object> body) {
        HomeSlotRow row = mapper.findSlotById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "运营位不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String title = row.getTitle();
        if (b.containsKey("title")) {
            title = trim(b.get("title"));
            if (title == null || title.isEmpty()) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "title 不能为空");
            if (title.length() > 255) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "title 不能超过 255 字");
        }
        String imageUrl = row.getImageUrl();
        if (b.containsKey("imageUrl")) imageUrl = limit(trim(b.get("imageUrl")), 1024, "imageUrl");
        String linkType = row.getLinkType();
        if (b.containsKey("linkType")) linkType = limit(trim(b.get("linkType")), 32, "linkType");
        String linkValue = row.getLinkValue();
        if (b.containsKey("linkValue")) linkValue = limit(trim(b.get("linkValue")), 255, "linkValue");
        String status = row.getStatus();
        if (b.containsKey("status")) {
            status = up(b.get("status"));
            if (!SLOT_STATUSES.contains(status)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
            }
        }
        int sort = row.getSort() == null ? 0 : row.getSort();
        if (b.containsKey("sort")) sort = asInt(b.get("sort"), "sort 不合法");
        LocalDateTime startAt = row.getStartAt();
        if (b.containsKey("startAt")) startAt = parseDateTime(b.get("startAt"), "startAt");
        LocalDateTime endAt = row.getEndAt();
        if (b.containsKey("endAt")) endAt = parseDateTime(b.get("endAt"), "endAt");
        if (startAt != null && endAt != null && !endAt.isAfter(startAt)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "生效时间不合法");
        }
        LocalDateTime now = nowLocal();
        mapper.updateSlot(id, title, imageUrl, linkType, linkValue, startAt, endAt, status, sort, now);
        return slotView(mapper.findSlotById(id));
    }

    // ------------------------------------------------------------------ API-ADMIN-14 百科内容（服务层）

    public Map<String, Object> adminListContents(String typeRaw, String statusRaw, String cursor) {
        int offset = parseCursorWithPrefix(cursor, "c");
        String type = parseType(typeRaw, false);
        String status = up(statusRaw);
        if (status != null && !CONTENT_STATUSES.contains(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 不合法");
        }
        int total = mapper.countAdminContents(type, status);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ContentItemRow r : mapper.listAdminContents(type, status, offset, ADMIN_PAGE_SIZE)) {
            items.add(itemView(r, false));
        }
        int nextOffset = offset + items.size();
        boolean hasMore = nextOffset < total;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", ADMIN_PAGE_SIZE);
        out.put("hasMore", hasMore);
        out.put("nextCursor", hasMore ? "c:" + nextOffset : null);
        return out;
    }

    @Transactional
    public Map<String, Object> adminUpdateContentStatus(long id, Map<String, Object> body) {
        ContentItemRow row = mapper.findContentById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "内容不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String action = up(b.get("action"));
        if (!"PUBLISH".equals(action) && !"OFFLINE".equals(action)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 不合法");
        }
        String reason = trim(b.get("reason"));
        if (reason != null && reason.length() > 255) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "reason 不能超过 255 字");
        }
        String target = "PUBLISH".equals(action) ? "PUBLISHED" : "OFFLINE";
        mapper.updateContentStatus(id, target, nowLocal());
        return itemView(mapper.findContentById(id), false);
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> itemView(ContentItemRow r, boolean publicView) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("contentId", r.getId());
        m.put("type", r.getType());
        m.put("typeLabel", typeLabel(r.getType()));
        m.put("title", r.getTitle());
        m.put("summary", r.getSummary());
        m.put("coverUrl", r.getCoverUrl());
        m.put("bodyUrl", r.getBodyUrl());
        m.put("durationMin", r.getDurationMin() == null ? 0 : r.getDurationMin());
        m.put("category", r.getCategory());
        m.put("status", r.getStatus());
        m.put("sort", r.getSort() == null ? 0 : r.getSort());
        m.put("publishedAt", iso(r.getPublishedAt()));
        if (!publicView) {
            m.put("createdAt", iso(r.getCreatedAt()));
            m.put("updatedAt", iso(r.getUpdatedAt()));
        }
        return m;
    }

    private Map<String, Object> slotView(HomeSlotRow s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("slotId", s.getId());
        m.put("slotCode", s.getSlotCode());
        m.put("title", s.getTitle());
        m.put("imageUrl", s.getImageUrl());
        m.put("linkType", s.getLinkType());
        m.put("linkValue", s.getLinkValue());
        m.put("startAt", iso(s.getStartAt()));
        m.put("endAt", iso(s.getEndAt()));
        m.put("status", s.getStatus());
        m.put("sort", s.getSort() == null ? 0 : s.getSort());
        return m;
    }

    private Map<String, Object> tab(String type, String label, long count) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("typeLabel", label);
        m.put("count", count);
        return m;
    }

    private String typeLabel(String type) {
        if (type == null) return "";
        return switch (type) {
            case "ARTICLE" -> "文章";
            case "VIDEO" -> "视频";
            case "COURSE" -> "课程";
            case "MEDITATION" -> "冥想";
            default -> type;
        };
    }

    private String parseType(String raw, boolean publicAliases) {
        String t = up(raw);
        if (t == null) return null;
        if (TYPE_ALIASES.containsKey(t)) return TYPE_ALIASES.get(t);
        if (TYPES.contains(t)) return t;
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "type 不合法");
    }

    private int parseCursor(String cursor) {
        return parseCursorWithPrefix(cursor, "c");
    }

    private int parseCursorWithPrefix(String cursor, String prefix) {
        if (cursor == null || cursor.isBlank()) return 0;
        String c = cursor.trim();
        String head = prefix + ":";
        if (!c.startsWith(head)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int v = Integer.parseInt(c.substring(head.length()));
            if (v < 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }

    private LocalDateTime nowLocal() {
        return LocalDateTime.ofInstant(clock.instant(), SHANGHAI);
    }

    private String iso(LocalDateTime t) {
        return t == null ? null : t.atZone(SHANGHAI).toOffsetDateTime().format(ISO);
    }

    private String up(Object v) {
        String s = trim(v);
        return s == null ? null : s.toUpperCase(Locale.ROOT);
    }

    private String trim(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private String limit(String v, int max, String field) {
        if (v != null && v.length() > max) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 不能超过 " + max + " 字符");
        }
        return v;
    }

    private int asInt(Object v, String error) {
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, error);
    }

    private LocalDateTime parseDateTime(Object raw, String field) {
        String s = trim(raw);
        if (s == null) return null;
        try {
            return OffsetDateTime.parse(s).atZoneSameInstant(SHANGHAI).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // try local date-time next
        }
        try {
            return LocalDateTime.parse(s);
        } catch (DateTimeParseException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 时间格式不合法");
        }
    }
}