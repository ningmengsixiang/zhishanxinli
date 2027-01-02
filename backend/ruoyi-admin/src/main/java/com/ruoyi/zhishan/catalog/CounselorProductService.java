package com.ruoyi.zhishan.catalog;

import com.ruoyi.zhishan.catalog.mapper.ProductMapper;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.JsonUtil;
import com.ruoyi.zhishan.common.enums.ServiceMode;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.CounselorAccount;
import com.ruoyi.zhishan.counselor.CounselorAccountService;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import com.ruoyi.zhishan.counselor.mapper.ReviewMapper;
import com.ruoyi.zhishan.schedule.SpecialRuleRow;
import com.ruoyi.zhishan.schedule.mapper.ScheduleMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 咨询商品服务（TK-013 / 用户侧 API-PRODUCT-01、02；PRD 5.14；TC-052 / TC-053 / TC-054 / TC-088）。
 * 状态机：DRAFT --提交--> PENDING_REVIEW --审核通过--> ON_SALE --下架--> OFF_SHELF
 *                                    --驳回--> REJECTED          OFF_SHELF/REJECTED/DRAFT --重新提交--> PENDING_REVIEW
 * 平台强制下架：ON_SALE --> OFF_SHELF（记 force_off_reason；已支付订单不受影响，订单履约由订单模块按快照执行）。
 * 修改约束：PENDING_REVIEW 待审核不可改（REVIEW_STATE_CONFLICT）；ON_SALE 需先下架再改（避免改价绕过审核）。
 */
public final class CounselorProductService {
    public static final String BIZ_PRODUCT = "PRODUCT";
    public static final List<String> AGREE_NOTE = List.of("预约成功后请按约定时间进行咨询；如需取消或改期，请提前与咨询师协商。");

    private final CounselorAccountService accounts;
    private final CounselorCertificationService certs;
    private final CounselorCatalogService catalog;
    private final ProductMapper products;
    private final ScheduleMapper schedule;
    private final ReviewMapper reviews;
    private final Clock clock;

    public CounselorProductService(CounselorAccountService accounts, CounselorCertificationService certs,
                                   CounselorCatalogService catalog, ProductMapper products, ScheduleMapper schedule,
                                   ReviewMapper reviews, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.certs = Objects.requireNonNull(certs);
        this.catalog = Objects.requireNonNull(catalog);
        this.products = Objects.requireNonNull(products);
        this.schedule = Objects.requireNonNull(schedule);
        this.reviews = Objects.requireNonNull(reviews);
        this.clock = Objects.requireNonNull(clock);
    }

    // ---------- 咨询师侧：API-COUNSELOR-15 ----------

    /** 我的商品列表（tab：ON_SALE 销售中 / PENDING 待上架 / 全部；modes 可按咨询方式过滤）。 */
    public Map<String, Object> myProducts(long userId, String statusTab, String modesFilter) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        String tab = statusTab == null || statusTab.isBlank() ? "ALL" : statusTab.trim().toUpperCase();
        if (!Set.of("ALL", "ON_SALE", "PENDING", "OFF_SHELF", "DRAFT", "REJECTED").contains(tab)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "status 仅支持 ALL / ON_SALE / PENDING / OFF_SHELF / DRAFT / REJECTED");
        }
        final String modeFilter;
        if (modesFilter != null && !modesFilter.isBlank()) {
            try {
                modeFilter = ServiceMode.valueOf(modesFilter.trim().toUpperCase()).name();
            } catch (IllegalArgumentException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "modes 仅支持 TEXT / VOICE / VIDEO / ONSITE");
            }
        } else {
            modeFilter = null;
        }
        List<ProductRow> rows = products.listByCounselor(counselor.id());
        int onSale = 0, pending = 0, offShelf = 0, draft = 0, rejected = 0;
        List<Map<String, Object>> items = new ArrayList<>();
        for (ProductRow r : rows) {
            switch (String.valueOf(r.getStatus())) {
                case ProductRow.ON_SALE -> onSale++;
                case ProductRow.PENDING_REVIEW -> pending++;
                case ProductRow.OFF_SHELF -> offShelf++;
                case ProductRow.DRAFT -> draft++;
                case ProductRow.REJECTED -> rejected++;
                default -> { }
            }
            if (!matchTab(r, tab)) continue;
            if (modeFilter != null && r.modeList().stream().noneMatch(m -> modeFilter.equals(String.valueOf(m.get("mode"))))) continue;
            items.add(view(r));
        }
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("onSale", onSale);
        counts.put("pending", pending);
        counts.put("offShelf", offShelf);
        counts.put("draft", draft);
        counts.put("rejected", rejected);
        counts.put("all", rows.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tab", tab);
        out.put("counts", counts);
        out.put("items", items);
        return out;
    }

    /** 新建商品（保存为 DRAFT）。 */
    public Map<String, Object> create(long userId, Map<String, Object> body) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        ProductRow row = new ProductRow();
        row.setCounselorId(counselor.id());
        row.setStatus(ProductRow.DRAFT);
        row.setAuditStatus("NONE");
        row.setSortOrder(0);
        applyContent(row, body == null ? Map.of() : body, true);
        LocalDateTime now = catalog.nowLocal();
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        products.insert(row);
        return view(products.findById(row.getId()));
    }

    /** 更新商品 / 保存 / 提交审核 / 下架 / 重新上架（action：SAVE 默认、SUBMIT、OFF_SHELF、RELIST）。 */
    public Map<String, Object> patch(long userId, Map<String, Object> body) {
        CounselorAccount counselor = accounts.ensureForUser(userId);
        Map<String, Object> req = body == null ? Map.of() : body;
        String action = req.get("action") == null ? "SAVE" : String.valueOf(req.get("action")).trim().toUpperCase();
        if ("SORT".equals(action)) return sortProducts(userId, counselor, req);
        long id = requireLong(req.get("id"), "id");
        ProductRow row = products.findById(id);
        if (row == null || row.getCounselorId() == null || row.getCounselorId() != counselor.id()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品不存在");
        }
        switch (action) {
            case "SUBMIT", "RELIST" -> {
                if ("SUBMIT".equals(action) && !ProductRow.DRAFT.equals(row.getStatus())) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "仅草稿商品可提交审核，请刷新后重试");
                }
                if ("RELIST".equals(action) && !ProductRow.OFF_SHELF.equals(row.getStatus()) && !ProductRow.REJECTED.equals(row.getStatus())) {
                    throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "仅已下架或已驳回商品可重新上架，请刷新后重试");
                }
                if (hasContentFields(req)) {
                    ensureEditable(row);
                    applyContent(row, req, false);
                    row.setUpdatedAt(catalog.nowLocal());
                    products.updateContent(row);
                }
                return submitInternal(counselor, products.findById(id), userId);
            }
            case "OFF_SHELF" -> {
                return doOffShelf(counselor, row);
            }
            case "SAVE" -> {
                ensureEditable(row);
                applyContent(row, req, false);
                row.setUpdatedAt(catalog.nowLocal());
                products.updateContent(row);
                return view(products.findById(id));
            }
            default -> throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "action 仅支持 SAVE / SUBMIT / OFF_SHELF / RELIST / SORT");
        }
    }

    /** 销售中商品自定义排序：ids 必须恰好覆盖本咨询师全部在售商品。 */
    private Map<String, Object> sortProducts(long userId, CounselorAccount counselor, Map<String, Object> req) {
        Object raw = req.get("ids");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请提供排序 ids");
        }
        List<ProductRow> onSale = products.listOnSaleByCounselor(counselor.id());
        Set<Long> ownIds = new HashSet<>();
        for (ProductRow p : onSale) ownIds.add(p.getId());
        List<Long> ordered = new ArrayList<>();
        for (Object o : list) {
            long pid;
            if (o instanceof Number n) pid = n.longValue();
            else {
                try { pid = Long.parseLong(String.valueOf(o).trim()); }
                catch (NumberFormatException e) { throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "ids 格式不合法"); }
            }
            if (!ordered.add(pid)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "排序列表包含重复商品");
        }
        if (ordered.size() != ownIds.size() || !ownIds.containsAll(ordered)) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "排序列表与在售商品不一致");
        }
        LocalDateTime now = catalog.nowLocal();
        for (int i = 0; i < ordered.size(); i++) {
            products.updateSort(ordered.get(i), counselor.id(), i + 1, now);
        }
        return myProducts(userId, "ON_SALE", null);
    }

    /** 提交审核（幂等校验）：未完成实名 + 职业认证不可上架（TC-052 前置；PRD 5.14「平台审核」）。 */
    private Map<String, Object> submitInternal(CounselorAccount counselor, ProductRow row, long userId) {
        if (!ProductRow.DRAFT.equals(row.getStatus()) && !ProductRow.OFF_SHELF.equals(row.getStatus())
                && !ProductRow.REJECTED.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可提交审核，请刷新后重试");
        }
        CounselorCertificationService.CertState state = certs.certState(counselor.id());
        if (!state.canListProduct()) {
            throw new ApiException(ErrorCode.AUTH_FORBIDDEN, "请先完成实名认证与职业认证后再上架商品");
        }
        if (row.modeList().isEmpty() || row.durationList().isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请先完善咨询方式与时长价格后再上架");
        }
        LocalDateTime now = catalog.nowLocal();
        int updated = products.submitForReview(row.getId(), counselor.id(), now);
        if (updated == 0) throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可提交审核，请刷新后重试");

        ReviewTaskRow task = new ReviewTaskRow();
        task.setTaskNo("RV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        task.setBizType(BIZ_PRODUCT);
        task.setBizId(row.getId());
        task.setSubmitterId(userId);
        task.setStatus("PENDING");
        task.setSnapshot(JsonUtil.toJson(Map.of("productId", row.getId(), "title", row.getTitle() == null ? "" : row.getTitle())));
        reviews.insertTask(task);
        return view(products.findById(row.getId()));
    }

    private Map<String, Object> doOffShelf(CounselorAccount counselor, ProductRow row) {
        LocalDateTime now = catalog.nowLocal();
        if (products.offShelf(row.getId(), counselor.id(), now) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "仅销售中的商品可下架，请刷新后重试");
        }
        return view(products.findById(row.getId()));
    }

    // ---------- 审核侧（服务层；管理员 HTTP 归后续 admin 任务） ----------

    /** 审核通过：PENDING_REVIEW → ON_SALE，并写 review_task / review_log（TC-053）。 */
    public Map<String, Object> approve(long productId, long adminId) {
        ProductRow row = requireProduct(productId);
        if (!ProductRow.PENDING_REVIEW.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可审核，请刷新后重试");
        }
        LocalDateTime now = catalog.nowLocal();
        if (products.approve(productId, now) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可审核，请刷新后重试");
        }
        decideTask(productId, "APPROVED", adminId, null, null,
                Map.of("productId", productId, "status", ProductRow.PENDING_REVIEW),
                Map.of("productId", productId, "status", ProductRow.ON_SALE));
        return view(products.findById(productId));
    }

    /** 驳回：原因码 + 说明必填（REVIEW_REASON_REQUIRED）；PENDING_REVIEW → REJECTED。 */
    public Map<String, Object> reject(long productId, long adminId, String reasonCode, String reasonText) {
        if (reasonCode == null || reasonCode.isBlank() || reasonText == null || reasonText.isBlank()) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写驳回原因码与说明");
        }
        ProductRow row = requireProduct(productId);
        if (!ProductRow.PENDING_REVIEW.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可审核，请刷新后重试");
        }
        LocalDateTime now = catalog.nowLocal();
        if (products.reject(productId, reasonText.trim(), now) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "该商品当前状态不可审核，请刷新后重试");
        }
        decideTask(productId, "REJECTED", adminId, reasonCode.trim(), reasonText.trim(),
                Map.of("productId", productId, "status", ProductRow.PENDING_REVIEW),
                Map.of("productId", productId, "status", ProductRow.REJECTED));
        return view(products.findById(productId));
    }

    /** 平台强制下架：ON_SALE → OFF_SHELF（原因必填，TC-054）；已支付订单仍按原商品快照履约。 */
    public Map<String, Object> forceOffShelf(long productId, long operatorId, String reasonCode, String note) {
        String reason = note == null ? "" : note.trim();
        String code = reasonCode == null ? "" : reasonCode.trim();
        if (reason.isEmpty() && code.isEmpty()) {
            throw new ApiException(ErrorCode.REVIEW_REASON_REQUIRED, "请填写强制下架原因");
        }
        ProductRow row = requireProduct(productId);
        if (!ProductRow.ON_SALE.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "仅销售中的商品可强制下架，请刷新后重试");
        }
        String stored = code.isEmpty() ? reason : (reason.isEmpty() ? code : code + "：" + reason);
        LocalDateTime now = catalog.nowLocal();
        if (products.forceOffShelf(productId, stored, now) == 0) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "仅销售中的商品可强制下架，请刷新后重试");
        }
        Long taskId = reviews.findLatestTaskId(BIZ_PRODUCT, productId);
        if (taskId != null) {
            insertLog(taskId, "FORCE_OFF_SHELF", operatorId, code.isEmpty() ? null : code, reason.isEmpty() ? stored : reason,
                    Map.of("productId", productId, "status", ProductRow.ON_SALE),
                    Map.of("productId", productId, "status", ProductRow.OFF_SHELF));
        }
        return view(products.findById(productId));
    }

    // ---------- 用户侧：API-PRODUCT-01 / 02 ----------

    /** API-PRODUCT-01：咨询师上架商品列表（TC-088）。 */
    public Map<String, Object> publicList(long counselorId) {
        CatalogRow counselor = catalog.visibleOrThrow(counselorId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ProductRow p : products.listOnSaleByCounselor(counselorId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("category", p.getCategory());
            m.put("topicTags", CatalogRow.strList(p.getTopicTags()));
            m.put("modes", p.modeList());
            m.put("durationOptions", p.durationList());
            m.put("minDurationMin", p.getMinDurationMin());
            m.put("priceFromCent", p.minPriceCent());
            items.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("counselorId", counselorId);
        out.put("counselorName", counselor.getName());
        out.put("items", items);
        return out;
    }

    /** API-PRODUCT-02：商品详情（仅在售可见；下架/未过审 → ORDER_PRODUCT_UNAVAILABLE，TC-054）。 */
    public Map<String, Object> publicDetail(long productId) {
        ProductRow row = products.findById(productId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品不存在");
        CatalogRow counselor = catalog.findVisibleOrNull(row.getCounselorId());
        if (!ProductRow.ON_SALE.equals(row.getStatus()) || counselor == null) {
            throw new ApiException(ErrorCode.ORDER_PRODUCT_UNAVAILABLE, "该服务暂不可预约");
        }
        List<String> notes = new ArrayList<>();
        for (SpecialRuleRow rule : schedule.listRules(row.getCounselorId())) {
            if (!Boolean.TRUE.equals(rule.getEnabled())) continue;
            String content = rule.getContent() == null ? "" : rule.getContent().trim();
            notes.add(content.isEmpty() ? rule.getTitle() : rule.getTitle() + "：" + content);
        }
        notes.addAll(AGREE_NOTE);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("counselorId", row.getCounselorId());
        out.put("counselorName", counselor.getName());
        out.put("title", row.getTitle());
        out.put("category", row.getCategory());
        out.put("topicTags", CatalogRow.strList(row.getTopicTags()));
        out.put("description", row.getDescription());
        out.put("modes", row.modeList());
        out.put("durationOptions", row.durationList());
        out.put("minDurationMin", row.getMinDurationMin());
        out.put("priceFromCent", row.minPriceCent());
        out.put("notes", notes);
        return out;
    }

    // ---------- 内部 ----------

    private ProductRow requireProduct(long productId) {
        ProductRow row = productId <= 0 ? null : products.findById(productId);
        if (row == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品不存在");
        return row;
    }

    private void decideTask(long productId, String decision, long adminId, String reasonCode, String reasonText,
                            Map<String, Object> before, Map<String, Object> after) {
        reviews.decideTask(BIZ_PRODUCT, productId, decision, adminId, reasonCode, reasonText, clock.instant());
        Long taskId = reviews.findLatestTaskId(BIZ_PRODUCT, productId);
        insertLog(taskId == null ? 0L : taskId, decision, adminId, reasonCode, reasonText, before, after);
    }

    private void insertLog(long taskId, String action, long adminId, String reasonCode, String reasonText,
                           Map<String, Object> before, Map<String, Object> after) {
        ReviewLogRow log = new ReviewLogRow();
        log.setTaskId(taskId);
        log.setAction(action);
        log.setAdminId(adminId);
        log.setReasonCode(reasonCode);
        log.setReasonText(reasonText);
        log.setBeforeSnapshot(JsonUtil.toJson(before));
        log.setAfterSnapshot(JsonUtil.toJson(after));
        log.setCreatedAt(clock.instant());
        reviews.insertLog(log);
    }

    private static boolean hasContentFields(Map<String, Object> req) {
        for (String key : List.of("title", "category", "description", "topicTags", "modes", "durationOptions", "minDurationMin")) {
            if (req.containsKey(key)) return true;
        }
        return false;
    }

    private void ensureEditable(ProductRow row) {
        if (ProductRow.PENDING_REVIEW.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "待审核商品不可修改，请等待审核结果");
        }
        if (ProductRow.ON_SALE.equals(row.getStatus())) {
            throw new ApiException(ErrorCode.REVIEW_STATE_CONFLICT, "请先下架商品再修改");
        }
    }

    /** 解析并校验商品内容字段（create：必填齐全；update：仅校验出现的字段并保留原值）。 */
    private void applyContent(ProductRow row, Map<String, Object> req, boolean creating) {
        if (creating || req.containsKey("title")) {
            String title = req.get("title") == null ? "" : String.valueOf(req.get("title")).trim();
            if (title.length() < 2 || title.length() > 50) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品标题需为 2–50 字");
            }
            row.setTitle(title);
        }
        if (creating || req.containsKey("category")) {
            String category = req.get("category") == null ? "" : String.valueOf(req.get("category")).trim();
            if (category.isEmpty() || category.length() > 30) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请选择咨询分类（不超过 30 字）");
            }
            row.setCategory(category);
        }
        if (creating || req.containsKey("description")) {
            String desc = req.get("description") == null ? "" : String.valueOf(req.get("description")).trim();
            if (desc.isEmpty() || desc.length() > 2000) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写商品说明（不超过 2000 字）");
            }
            row.setDescription(desc);
        }
        if (creating || req.containsKey("topicTags")) {
            row.setTopicTags(JsonUtil.toJson(parseTopicTags(req.get("topicTags"))));
        }
        if (creating || req.containsKey("modes")) {
            List<Map<String, Object>> modes = parseModes(req.get("modes"));
            row.setModes(JsonUtil.toJson(modes));
        }
        if (creating || req.containsKey("durationOptions")) {
            List<Integer> durations = parseDurations(req.get("durationOptions"));
            row.setDurationOptions(JsonUtil.toJson(durations));
            if (!req.containsKey("minDurationMin")) row.setMinDurationMin(durations.get(0));
        }
        if (req.containsKey("minDurationMin") && req.get("minDurationMin") != null) {
            int minDur = parseInt(req.get("minDurationMin"), "minDurationMin");
            List<Integer> durations = row.durationList();
            if (!durations.contains(minDur)) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "最小可约时长需在时长选项内");
            }
            row.setMinDurationMin(minDur);
        }
        if (row.getMinDurationMin() == null) row.setMinDurationMin(row.durationList().get(0));
    }

    private static List<String> parseTopicTags(Object raw) {
        if (raw == null) return List.of();
        if (!(raw instanceof List<?> list)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "topicTags 需为字符串数组");
        if (list.size() > 5) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "商品标签最多 5 个");
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            String tag = o == null ? "" : String.valueOf(o).trim();
            if (tag.isEmpty() || tag.length() > 12) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "每个商品标签需为 1–12 字");
            out.add(tag);
        }
        return out;
    }

    private static List<Map<String, Object>> parseModes(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请至少选择一种咨询方式并设置价格");
        }
        if (list.size() > 4) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询方式最多 4 种");
        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询方式格式不正确");
            String mode = m.get("mode") == null ? "" : String.valueOf(m.get("mode")).trim().toUpperCase();
            try {
                ServiceMode.valueOf(mode);
            } catch (IllegalArgumentException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询方式仅支持 TEXT / VOICE / VIDEO / ONSITE");
            }
            if (!seen.add(mode)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询方式不可重复：" + mode);
            if (m.get("priceCent") == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请填写「" + mode + "」的价格");
            int priceCent;
            try {
                priceCent = m.get("priceCent") instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(m.get("priceCent")).trim());
            } catch (NumberFormatException e) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "价格需为整数分");
            }
            if (priceCent < 100 || priceCent > 9_999_900) {
                throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "价格需在 1–99999 元之间");
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("mode", mode);
            item.put("priceCent", priceCent);
            out.add(item);
        }
        return out;
    }

    private static List<Integer> parseDurations(Object raw) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "请至少设置一个可选咨询时长");
        }
        if (list.size() > 6) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "可选咨询时长最多 6 个");
        Set<Integer> set = new LinkedHashSet<>();
        for (Object o : list) {
            int d = parseInt(o, "durationOptions");
            if (d < 15 || d > 480) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询时长需在 15–480 分钟之间");
            if (!set.add(d)) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "咨询时长不可重复");
        }
        List<Integer> out = new ArrayList<>(set);
        out.sort(Comparator.naturalOrder());
        return out;
    }

    private static int parseInt(Object raw, String field) {
        try {
            if (raw instanceof Number n) return n.intValue();
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为整数");
        }
    }

    private static long requireLong(Object raw, String field) {
        if (raw == null) throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, "缺少 " + field);
        try {
            if (raw instanceof Number n) return n.longValue();
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.COMMON_PARAM_INVALID, field + " 需为整数");
        }
    }

    private static boolean matchTab(ProductRow row, String tab) {
        return switch (tab) {
            case "ON_SALE" -> ProductRow.ON_SALE.equals(row.getStatus());
            case "PENDING" -> ProductRow.PENDING_REVIEW.equals(row.getStatus());
            case "OFF_SHELF" -> ProductRow.OFF_SHELF.equals(row.getStatus());
            case "DRAFT" -> ProductRow.DRAFT.equals(row.getStatus());
            case "REJECTED" -> ProductRow.REJECTED.equals(row.getStatus());
            default -> true;
        };
    }

    private static String statusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case ProductRow.DRAFT -> "草稿";
            case ProductRow.PENDING_REVIEW -> "待审核";
            case ProductRow.ON_SALE -> "销售中";
            case ProductRow.OFF_SHELF -> "已下架";
            case ProductRow.REJECTED -> "已驳回";
            default -> status;
        };
    }

    /** 咨询师侧商品视图（PRD 5.14 字段：标题、咨询方式与价格、分类、描述、时长、状态、审核/下架原因）。 */
    private static Map<String, Object> view(ProductRow p) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", p.getId());
        out.put("title", p.getTitle());
        out.put("category", p.getCategory());
        out.put("topicTags", CatalogRow.strList(p.getTopicTags()));
        out.put("description", p.getDescription());
        out.put("modes", p.modeList());
        out.put("durationOptions", p.durationList());
        out.put("minDurationMin", p.getMinDurationMin());
        out.put("priceFromCent", p.minPriceCent());
        out.put("status", p.getStatus());
        out.put("statusLabel", statusLabel(p.getStatus()));
        out.put("auditStatus", p.getAuditStatus());
        out.put("rejectReason", p.getRejectReason());
        out.put("forceOffReason", p.getForceOffReason());
        out.put("updatedAt", p.getUpdatedAt());
        out.put("createdAt", p.getCreatedAt());
        return out;
    }
}