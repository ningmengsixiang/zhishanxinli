package com.ruoyi.zhishan.listen;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorCertRow;
import com.ruoyi.zhishan.counselor.CounselorRow;
import com.ruoyi.zhishan.counselor.mapper.CounselorCertMapper;
import com.ruoyi.zhishan.counselor.mapper.CounselorMapper;
import com.ruoyi.zhishan.listen.mapper.ListenMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 倾听师服务包（时间 × 时长 × 价格）管理：API-LISTEN-06/07/08（倾听师端）。 */
public class ListeningPackageService {
    private static final int MAX_PACKAGES = 20;

    private final ListenMapper mapper;
    private final CounselorMapper counselors;
    private final CounselorCertMapper certs;

    public ListeningPackageService(ListenMapper mapper, CounselorMapper counselors, CounselorCertMapper certs) {
        this.mapper = mapper;
        this.counselors = counselors;
        this.certs = certs;
    }

    public Map<String, Object> list(long userId) {
        CounselorRow c = requireListener(userId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ListeningPackageRow r : mapper.listPackagesByCounselor(c.getId())) items.add(view(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", items.size());
        out.put("maxPackages", MAX_PACKAGES);
        return out;
    }

    public Map<String, Object> create(long userId, Map<String, Object> body) {
        CounselorRow c = requireListener(userId);
        if (mapper.listPackagesByCounselor(c.getId()).size() >= MAX_PACKAGES) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "服务包最多创建 " + MAX_PACKAGES + " 个");
        }
        Map<String, Object> b = body == null ? Map.of() : body;
        ListeningPackageRow row = new ListeningPackageRow();
        row.setCounselorId(c.getId());
        row.setName(text(b.get("name"), "服务包名称", 1, 40));
        boolean welfare = bool(b.get("isWelfare"), false);
        row.setIsWelfare(welfare);
        long price = longNum(b.get("priceCent"), "priceCent");
        if (welfare) {
            if (price < 0) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "priceCent 不能为负数");
            price = 0;
        } else if (price < 100 || price > 9_999_900) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "付费服务包价格需在 1.00 元至 99999.00 元之间");
        }
        row.setPriceCent(price);
        int duration = intNum(b.get("durationMin"), "durationMin");
        if (duration < 5 || duration > 240) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时长需在 5-240 分钟之间");
        row.setDurationMin(duration);
        String status = b.get("status") == null ? ListeningPackageRow.STATUS_ON_SALE : status(b.get("status"));
        row.setStatus(status);
        mapper.insertPackage(row);
        return view(mapper.findPackageById(row.getId()));
    }

    public Map<String, Object> update(long userId, long packageId, Map<String, Object> body) {
        CounselorRow c = requireListener(userId);
        ListeningPackageRow row = mapper.findPackageById(packageId);
        if (row == null || row.getCounselorId() == null || !row.getCounselorId().equals(c.getId())) {
            throw ApiException.hiddenNotFound();
        }
        Map<String, Object> b = body == null ? Map.of() : body;
        if (b.containsKey("name")) row.setName(text(b.get("name"), "服务包名称", 1, 40));
        boolean oldWelfare = row.welfare();
        boolean welfare = b.containsKey("isWelfare") ? bool(b.get("isWelfare"), oldWelfare) : oldWelfare;
        row.setIsWelfare(welfare);
        long price = b.containsKey("priceCent") ? longNum(b.get("priceCent"), "priceCent") : row.priceCentValue();
        if (welfare) {
            price = 0;
        } else if (price < 100 || price > 9_999_900) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "付费服务包价格需在 1.00 元至 99999.00 元之间");
        }
        row.setPriceCent(price);
        if (b.containsKey("durationMin")) {
            int duration = intNum(b.get("durationMin"), "durationMin");
            if (duration < 5 || duration > 240) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "时长需在 5-240 分钟之间");
            row.setDurationMin(duration);
        }
        if (b.containsKey("status")) row.setStatus(status(b.get("status")));
        mapper.updatePackage(row);
        return view(mapper.findPackageById(packageId));
    }

    private CounselorRow requireListener(long userId) {
        CounselorRow c = counselors.findByUserId(userId);
        if (c == null || !"ACTIVE".equals(c.getAccountStatus())) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "仅已激活的倾听师/咨询师可管理服务包");
        }
        boolean approved = false;
        for (CounselorCertRow cert : certs.findByCounselor(c.getId())) {
            if ("APPROVED".equals(cert.getStatus()) && ("LISTENER".equals(cert.getType()) || "COUNSELOR".equals(cert.getType()))) {
                approved = true;
                break;
            }
        }
        if (!approved) throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "请先完成倾听师或心理咨询师认证");
        return c;
    }

    public static Map<String, Object> view(ListeningPackageRow r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("packageId", r.getId());
        m.put("name", r.getName());
        m.put("priceCent", r.priceCentValue());
        m.put("durationMin", r.durationMinValue());
        m.put("isWelfare", r.welfare());
        m.put("status", r.getStatus());
        m.put("statusLabel", ListeningPackageRow.STATUS_ON_SALE.equals(r.getStatus()) ? "销售中" : "已下架");
        return m;
    }

    private static String text(Object raw, String label, int min, int max) {
        if (!(raw instanceof String s) || s.trim().isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "不能为空");
        }
        String v = s.trim();
        if (v.length() < min || v.length() > max) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, label + "长度需为 " + min + "-" + max + " 字");
        return v;
    }

    private static boolean bool(Object raw, boolean fallback) {
        if (raw == null) return fallback;
        if (raw instanceof Boolean b) return b;
        String s = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(s) || "1".equals(s)) return true;
        if ("false".equals(s) || "0".equals(s)) return false;
        throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "isWelfare 需为布尔值");
    }

    private static long longNum(Object raw, String field) {
        try {
            if (raw instanceof Number n) return n.longValue();
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (Exception e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为整数");
        }
    }

    private static int intNum(Object raw, String field) {
        long v = longNum(raw, field);
        if (v > Integer.MAX_VALUE || v < Integer.MIN_VALUE) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 超出范围");
        return (int) v;
    }

    private static String status(Object raw) {
        String s = String.valueOf(raw == null ? "" : raw).trim().toUpperCase(Locale.ROOT);
        if (!ListeningPackageRow.STATUS_ON_SALE.equals(s) && !ListeningPackageRow.STATUS_OFF_SHELF.equals(s)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 仅支持 ON_SALE / OFF_SHELF");
        }
        return s;
    }
}
