package com.ruoyi.zhishan.counselor;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.auth.AccessGuard;
import com.ruoyi.zhishan.common.auth.AuthContext;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.mapper.CounselorAlbumMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 我的相册（TK-009；API-COUNSELOR-14-GET / POST / DELETE；PRD 5.11；TC-098）。
 * POST 通过 action 字段复用：add（默认，支持单张或 items 批量）/ sort（按 ids 顺序重排）/ setCover（修改封面）/ updateTitle。
 * 所有针对已有相册条目的操作都按条目归属咨询师做 AccessGuard.requireOwner，越权 403 AUTH_FORBIDDEN。
 */
public final class CounselorAlbumService {
    public static final int MAX_ALBUMS = 100;
    private static final int TITLE_MAX = 50;

    private final CounselorAccountService accounts;
    private final CounselorAlbumMapper albums;
    private final Clock clock;

    public CounselorAlbumService(CounselorAccountService accounts, CounselorAlbumMapper albums, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.albums = Objects.requireNonNull(albums);
        this.clock = Objects.requireNonNull(clock);
    }

    /** API-COUNSELOR-14-GET：相册网格（含封面）。 */
    public Map<String, Object> list(long userId) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        return listView(counselor.id());
    }

    /** API-COUNSELOR-14-POST：action = add / sort / setCover / updateTitle。 */
    public Map<String, Object> post(AuthContext ctx, Map<String, Object> req) {
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        Map<String, Object> body = req == null ? Map.of() : req;
        String action = body.get("action") == null ? "add" : String.valueOf(body.get("action")).trim();
        switch (action) {
            case "", "add" -> add(counselor, body);
            case "sort" -> sort(ctx, counselor, body);
            case "setCover" -> setCover(ctx, counselor, body);
            case "updateTitle" -> updateTitle(ctx, counselor, body);
            default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "不支持的相册操作：" + action);
        }
        return listView(counselor.id());
    }

    /** API-COUNSELOR-14-DELETE：删除（ids 可批量）。封面被删时自动指定剩余第一张为封面。 */
    public Map<String, Object> delete(AuthContext ctx, List<Long> ids) {
        CounselorAccount counselor = accounts.ensureForUser(ctx.userId());
        if (ids == null || ids.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择要删除的相册图片");
        }
        for (Long id : ids) {
            CounselorAlbumRow row = albums.findById(id);
            if (row == null) continue;
            requireOwned(ctx, row);
            albums.delete(row.getId(), counselor.id());
        }
        List<CounselorAlbumRow> remaining = albums.findByCounselor(counselor.id());
        boolean hasCover = remaining.stream().anyMatch(r -> r.getIsCover() != null && r.getIsCover() == 1);
        if (!remaining.isEmpty() && !hasCover) {
            albums.setCover(counselor.id(), remaining.get(0).getId(), clock.instant());
        }
        return listView(counselor.id());
    }

    private void add(CounselorAccount counselor, Map<String, Object> body) {
        List<Map<String, Object>> newItems = new ArrayList<>();
        if (body.get("items") != null) {
            if (!(body.get("items") instanceof List<?> list) || list.isEmpty()) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "items 不能为空");
            }
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> m)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "items 格式不合法");
                @SuppressWarnings("unchecked")
                Map<String, Object> item = (Map<String, Object>) m;
                newItems.add(item);
            }
        } else {
            newItems.add(body);
        }
        List<CounselorAlbumRow> existing = albums.findByCounselor(counselor.id());
        if (existing.size() + newItems.size() > MAX_ALBUMS) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "相册图片最多保存 " + MAX_ALBUMS + " 张");
        }
        Instant now = clock.instant();
        int sort = albums.maxSort(counselor.id());
        boolean first = existing.isEmpty();
        for (int i = 0; i < newItems.size(); i++) {
            Map<String, Object> item = newItems.get(i);
            String imageUrl = text(item.get("imageUrl"), "图片地址", 255, true);
            String title = text(item.get("title"), "标题", TITLE_MAX, false);
            CounselorAlbumRow row = new CounselorAlbumRow();
            row.setCounselorId(counselor.id());
            row.setImageUrl(imageUrl);
            row.setTitle(title);
            row.setSortOrder(sort + i + 1);
            row.setIsCover(first && i == 0 ? 1 : 0);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            albums.insert(row);
        }
    }

    private void sort(AuthContext ctx, CounselorAccount counselor, Map<String, Object> body) {
        Object raw = body.get("ids");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请提供排序 ids");
        }
        List<CounselorAlbumRow> existing = albums.findByCounselor(counselor.id());
        Set<Long> ownIds = new HashSet<>();
        for (CounselorAlbumRow row : existing) ownIds.add(row.getId());
        List<Long> orderedIds = new ArrayList<>();
        for (Object o : list) orderedIds.add(toLong(o, "ids"));
        if (orderedIds.size() != ownIds.size() || !ownIds.containsAll(orderedIds)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "排序列表与相册不一致");
        }
        for (Long id : orderedIds) requireOwned(ctx, albums.findById(id));
        Instant now = clock.instant();
        for (int i = 0; i < orderedIds.size(); i++) {
            albums.updateSort(orderedIds.get(i), i + 1, now);
        }
    }

    private void setCover(AuthContext ctx, CounselorAccount counselor, Map<String, Object> body) {
        Long id = toLong(body.get("id"), "id");
        CounselorAlbumRow row = albums.findById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "相册图片不存在");
        requireOwned(ctx, row);
        albums.setCover(counselor.id(), id, clock.instant());
    }

    private void updateTitle(AuthContext ctx, CounselorAccount counselor, Map<String, Object> body) {
        Long id = toLong(body.get("id"), "id");
        CounselorAlbumRow row = albums.findById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "相册图片不存在");
        requireOwned(ctx, row);
        String title = text(body.get("title"), "标题", TITLE_MAX, false);
        albums.updateTitle(id, title, clock.instant());
    }

    /** 相册条目归属校验：条目所属咨询师 ↔ 当前登录用户。 */
    private void requireOwned(AuthContext ctx, CounselorAlbumRow row) {
        CounselorAccount owner = accounts.byId(row.getCounselorId());
        AccessGuard.requireOwner(ctx, owner.userId());
    }

    private Map<String, Object> listView(long counselorId) {
        List<CounselorAlbumRow> rows = albums.findByCounselor(counselorId);
        List<Map<String, Object>> items = new ArrayList<>();
        Map<String, Object> cover = null;
        for (CounselorAlbumRow row : rows) {
            Map<String, Object> view = view(row);
            items.add(view);
            if (row.getIsCover() != null && row.getIsCover() == 1) cover = view;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("cover", cover);
        out.put("total", items.size());
        return out;
    }

    private Map<String, Object> view(CounselorAlbumRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getId());
        view.put("imageUrl", row.getImageUrl());
        view.put("title", row.getTitle());
        view.put("sortOrder", row.getSortOrder());
        view.put("isCover", row.getIsCover() != null && row.getIsCover() == 1);
        view.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
        view.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
        return view;
    }

    private static String text(Object raw, String label, int max, boolean required) {
        if (raw == null) {
            if (required) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能为空");
            return null;
        }
        if (!(raw instanceof String s)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "格式不合法");
        String value = s.trim();
        if (value.isEmpty()) {
            if (required) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能为空");
            return null;
        }
        if (value.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度不能超过 " + max + " 个字符");
        return value;
    }

    private static long toLong(Object raw, String label) {
        if (raw instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + " 格式不合法");
        }
    }
}