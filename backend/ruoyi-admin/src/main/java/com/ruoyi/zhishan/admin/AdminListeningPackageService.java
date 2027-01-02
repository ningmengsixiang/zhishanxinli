package com.ruoyi.zhishan.admin;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.listen.ListeningPackageRow;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 管理端倾听服务包（时长/价格）查询与上下架：/admin/listening-packages。 */
public class AdminListeningPackageService {
    public static final int PAGE_SIZE = 20;
    private final AdminService admin;
    private final ListenMapper mapper;
    private final Clock clock;

    public AdminListeningPackageService(AdminService admin, ListenMapper mapper, Clock clock) {
        this.admin = admin;
        this.mapper = mapper;
        this.clock = clock;
    }

    public Map<String, Object> list(String keyword, String status, String cursor) {
        admin.requirePermission("ORDER_READ");
        String st = status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
        if (st != null && !"ON_SALE".equals(st) && !"OFF_SHELF".equals(st)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 仅支持 ON_SALE / OFF_SHELF");
        }
        String kw = keyword == null || keyword.isBlank() ? null : "%" + keyword.trim() + "%";
        int offset = parseCursor(cursor);
        long total = mapper.adminCountPackages(kw, st);
        List<Map<String, Object>> items = mapper.adminListPackages(kw, st, offset, PAGE_SIZE);
        for (Map<String, Object> m : items) {
            Object raw = m.get("isWelfare");
            boolean w = raw instanceof Boolean b ? b : (raw instanceof Number n ? n.intValue() != 0 : "1".equals(String.valueOf(raw)));
            m.put("isWelfare", w);
            Object price = m.get("priceCent");
            if (price instanceof Number n) m.put("priceCent", n.longValue());
            Object dur = m.get("durationMin");
            if (dur instanceof Number n) m.put("durationMin", n.intValue());
            m.put("statusLabel", ListeningPackageRow.STATUS_ON_SALE.equals(String.valueOf(m.get("status"))) ? "销售中" : "已下架");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("pageSize", PAGE_SIZE);
        out.put("nextCursor", offset + items.size() < total ? "p:" + (offset + items.size()) : null);
        return out;
    }

    public Map<String, Object> updateStatus(long id, Map<String, Object> body, String traceId) {
        admin.requirePermission("ORDER_READ");
        ListeningPackageRow row = mapper.findPackageById(id);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "服务包不存在");
        Map<String, Object> b = body == null ? Map.of() : body;
        String status = String.valueOf(b.getOrDefault("status", "")).trim().toUpperCase(Locale.ROOT);
        if (!ListeningPackageRow.STATUS_ON_SALE.equals(status) && !ListeningPackageRow.STATUS_OFF_SHELF.equals(status)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 仅支持 ON_SALE / OFF_SHELF");
        }
        mapper.updatePackageStatus(id, status);
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("packageId", id);
        audit.put("status", status);
        admin.recordAudit("LISTENING_PACKAGE_STATUS", "LISTENING_PACKAGE", String.valueOf(id),
                com.ruoyi.zhishan.common.JsonUtil.toJson(audit), traceId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("packageId", id);
        out.put("status", status);
        out.put("statusLabel", ListeningPackageRow.STATUS_ON_SALE.equals(status) ? "销售中" : "已下架");
        out.put("updatedAt", LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Shanghai"))).toString());
        return out;
    }

    private static int parseCursor(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String c = raw.trim();
        if (!c.startsWith("p:")) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        try {
            int n = Integer.parseInt(c.substring(2));
            if (n < 0) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "cursor 不合法");
        }
    }
}
