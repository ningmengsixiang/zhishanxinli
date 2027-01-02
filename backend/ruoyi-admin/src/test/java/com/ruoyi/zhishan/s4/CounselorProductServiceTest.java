package com.ruoyi.zhishan.s4;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.catalog.ProductRow;
import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.common.error.ErrorCode;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-013：咨询商品管理（创建校验、提交审核、审核通过/驳回、上下架、平台强制下架）TC-052 / TC-053 / TC-054 / TC-088。 */
class CounselorProductServiceTest {
    private S4TestStack stack;
    private long counselorUser;
    private long otherUser;
    private long counselorId;

    @BeforeEach void setUp() {
        stack = new S4TestStack();
        counselorUser = stack.newUser("13800000011");
        otherUser = stack.newUser("13800000012");
        counselorId = stack.certifyCounselor(counselorUser, "林知远", "杭州", List.of("情绪压力")).id();
    }

    private static Map<String, Object> mode(String mode, int priceCent) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("mode", mode);
        m.put("priceCent", priceCent);
        return m;
    }

    static Map<String, Object> productReq() {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("title", "50分钟视频心理咨询");
        req.put("category", "情绪压力");
        req.put("description", "一对一视频心理咨询，聚焦情绪调节与压力管理。");
        req.put("modes", List.of(mode("VIDEO", 30000)));
        req.put("durationOptions", List.of(50));
        req.put("topicTags", List.of("情绪压力", "职场"));
        return req;
    }

    private static Map<String, Object> action(long id, String action) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("id", id);
        req.put("action", action);
        return req;
    }

    private static long idOf(Map<String, Object> view) { return ((Number) view.get("id")).longValue(); }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    @Test void createValidationAndDefaults() {
        Map<String, Object> created = stack.products.create(counselorUser, productReq());
        assertEquals(ProductRow.DRAFT, created.get("status"));
        assertEquals("NONE", created.get("auditStatus"));
        assertEquals(30000, ((Number) created.get("priceFromCent")).intValue());
        assertEquals(50, ((Number) created.get("minDurationMin")).intValue());
        assertEquals(List.of("情绪压力", "职场"), created.get("topicTags"));
        assertEquals(List.of(50), created.get("durationOptions"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> modes = (List<Map<String, Object>>) created.get("modes");
        assertEquals("VIDEO", modes.get(0).get("mode"));
        assertEquals(30000, ((Number) modes.get(0).get("priceCent")).intValue());

        Map<String, Object> noModes = productReq();
        noModes.remove("modes");
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, noModes)).errorCode());

        Map<String, Object> badPrice = productReq();
        badPrice.put("modes", List.of(mode("VIDEO", 0)));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, badPrice)).errorCode());

        Map<String, Object> dupMode = productReq();
        dupMode.put("modes", List.of(mode("VIDEO", 30000), mode("VIDEO", 40000)));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, dupMode)).errorCode());

        Map<String, Object> badMode = productReq();
        badMode.put("modes", List.of(mode("FAX", 30000)));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, badMode)).errorCode());

        Map<String, Object> badDuration = productReq();
        badDuration.put("durationOptions", List.of(10));
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, badDuration)).errorCode());

        Map<String, Object> badMin = productReq();
        badMin.put("durationOptions", List.of(30, 50));
        badMin.put("minDurationMin", 20);
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, badMin)).errorCode());

        Map<String, Object> shortTitle = productReq();
        shortTitle.put("title", "短");
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.create(counselorUser, shortTitle)).errorCode());
    }

    @Test void submitRequiresCertification() {
        // 未认证咨询师可保存草稿，但上架前必须完成实名 + 职业认证
        long plainUser = stack.newUser("13800000013");
        Map<String, Object> draft = stack.products.create(plainUser, productReq());
        assertEquals(ProductRow.DRAFT, draft.get("status"));
        ApiException ex = S4TestStack.expectApiError(() -> stack.products.patch(plainUser, action(idOf(draft), "SUBMIT")));
        assertEquals(ErrorCode.AUTH_FORBIDDEN.name(), ex.errorCode());
        assertTrue(ex.getMessage().contains("实名认证与职业认证"));
        assertEquals(ProductRow.DRAFT, stack.productMapper.findById(idOf(draft)).getStatus());
    }

    @Test void submitThenPendingThenApproveAndVisible() {
        // TC-052：认证通过后创建 50 分钟视频商品提交 → 待审核，用户端不可见
        Map<String, Object> created = stack.products.create(counselorUser, productReq());
        long productId = idOf(created);
        Map<String, Object> pending = stack.products.patch(counselorUser, action(productId, "SUBMIT"));
        assertEquals(ProductRow.PENDING_REVIEW, pending.get("status"));
        assertEquals("PENDING", pending.get("auditStatus"));
        ReviewTaskRow task = stack.reviewMapper.tasks.get(0);
        assertEquals("PRODUCT", task.getBizType());
        assertEquals(productId, task.getBizId());
        assertEquals("PENDING", task.getStatus());

        assertTrue(items(stack.products.publicList(counselorId)).isEmpty());
        ApiException hidden = S4TestStack.expectApiError(() -> stack.products.publicDetail(productId));
        assertEquals(ErrorCode.ORDER_PRODUCT_UNAVAILABLE.name(), hidden.errorCode());
        // 待审核不可修改、不可重复提交
        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), S4TestStack.expectApiError(() -> stack.products.patch(counselorUser, action(productId, "SUBMIT"))).errorCode());
        Map<String, Object> edit = action(productId, "SAVE");
        edit.put("title", "改标题");
        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), S4TestStack.expectApiError(() -> stack.products.patch(counselorUser, edit)).errorCode());

        // TC-053：审核通过 → ON_SALE + 用户端可见 + 审核日志
        Map<String, Object> approved = stack.products.approve(productId, 9001L);
        assertEquals(ProductRow.ON_SALE, approved.get("status"));
        assertEquals("APPROVED", approved.get("auditStatus"));
        assertEquals("APPROVED", stack.reviewMapper.tasks.get(0).getStatus());
        List<ReviewLogRow> logs = stack.reviewMapper.logs;
        assertEquals(1, logs.size());
        assertEquals("APPROVED", logs.get(0).getAction());
        assertEquals(productId, logs.get(0).getTaskId() == null ? 0 : stack.reviewMapper.findLatestTaskId("PRODUCT", productId));

        Map<String, Object> pub = stack.products.publicList(counselorId);
        assertEquals(1, items(pub).size());
        assertEquals(productId, ((Number) items(pub).get(0).get("id")).longValue());
        assertEquals(30000, ((Number) items(pub).get(0).get("priceFromCent")).intValue());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pubModes = (List<Map<String, Object>>) items(pub).get(0).get("modes");
        assertEquals("VIDEO", pubModes.get(0).get("mode"));
        assertEquals(List.of(50), items(pub).get(0).get("durationOptions"));
        assertEquals(List.of("情绪压力", "职场"), items(pub).get(0).get("topicTags"));

        // TC-088：商品详情（说明、价格、方式、注意事项）
        Map<String, Object> detail = stack.products.publicDetail(productId);
        assertEquals("50分钟视频心理咨询", detail.get("title"));
        assertTrue(String.valueOf(detail.get("description")).contains("一对一视频心理咨询"));
        assertEquals(30000, ((Number) detail.get("priceFromCent")).intValue());
        assertTrue(((List<?>) detail.get("notes")).size() >= 1);

        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), S4TestStack.expectApiError(() -> stack.products.approve(productId, 9001L)).errorCode());
    }

    @Test void rejectRequiresReasonAndCanResubmit() {
        long productId = idOf(stack.products.create(counselorUser, productReq()));
        stack.products.patch(counselorUser, action(productId, "SUBMIT"));
        assertEquals(ErrorCode.REVIEW_REASON_REQUIRED.name(), S4TestStack.expectApiError(() -> stack.products.reject(productId, 9001L, "INFO", " ")).errorCode());
        assertEquals(ProductRow.PENDING_REVIEW, stack.productMapper.findById(productId).getStatus());

        Map<String, Object> rejected = stack.products.reject(productId, 9001L, "INFO_INCOMPLETE", "商品说明信息不完整");
        assertEquals(ProductRow.REJECTED, rejected.get("status"));
        assertEquals("商品说明信息不完整", rejected.get("rejectReason"));
        assertEquals("REJECTED", stack.reviewMapper.tasks.get(0).getStatus());
        assertEquals(1, stack.reviewMapper.logs.size());
        assertEquals("REJECTED", stack.reviewMapper.logs.get(0).getAction());
        assertEquals(ErrorCode.ORDER_PRODUCT_UNAVAILABLE.name(), S4TestStack.expectApiError(() -> stack.products.publicDetail(productId)).errorCode());

        // 驳回后可修改并重新提交
        Map<String, Object> edit = action(productId, "SAVE");
        edit.put("description", "补充完整后的商品说明：一对一视频心理咨询，含首次评估。");
        Map<String, Object> saved = stack.products.patch(counselorUser, edit);
        assertEquals(ProductRow.REJECTED, saved.get("status"));
        Map<String, Object> resubmitted = stack.products.patch(counselorUser, action(productId, "RELIST"));
        assertEquals(ProductRow.PENDING_REVIEW, resubmitted.get("status"));
        assertNull(resubmitted.get("rejectReason"));
        assertEquals(2, stack.reviewMapper.tasks.size());
    }

    @Test void offShelfRelistAndOwnership() {
        long productId = idOf(stack.products.create(counselorUser, productReq()));
        stack.products.patch(counselorUser, action(productId, "SUBMIT"));
        stack.products.approve(productId, 9001L);

        // 销售中不可直接修改，需先下架
        Map<String, Object> edit = action(productId, "SAVE");
        edit.put("title", "50分钟视频心理咨询（升级版）");
        ApiException conflict = S4TestStack.expectApiError(() -> stack.products.patch(counselorUser, edit));
        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), conflict.errorCode());
        assertTrue(conflict.getMessage().contains("先下架"));

        Map<String, Object> off = stack.products.patch(counselorUser, action(productId, "OFF_SHELF"));
        assertEquals(ProductRow.OFF_SHELF, off.get("status"));
        assertTrue(items(stack.products.publicList(counselorId)).isEmpty());
        assertEquals(ErrorCode.ORDER_PRODUCT_UNAVAILABLE.name(), S4TestStack.expectApiError(() -> stack.products.publicDetail(productId)).errorCode());
        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), S4TestStack.expectApiError(() -> stack.products.patch(counselorUser, action(productId, "OFF_SHELF"))).errorCode());

        Map<String, Object> saved = stack.products.patch(counselorUser, edit);
        assertEquals("50分钟视频心理咨询（升级版）", saved.get("title"));
        assertEquals(ProductRow.OFF_SHELF, saved.get("status"));

        Map<String, Object> relisted = stack.products.patch(counselorUser, action(productId, "RELIST"));
        assertEquals(ProductRow.PENDING_REVIEW, relisted.get("status"));
        stack.products.approve(productId, 9001L);
        assertEquals("50分钟视频心理咨询（升级版）", stack.products.publicDetail(productId).get("title"));

        // 非本人商品：不可见、不可改
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.patch(otherUser, action(productId, "OFF_SHELF"))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.patch(otherUser, new LinkedHashMap<>(Map.of("id", productId, "action", "SAVE", "title", "越权改标题")))).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.patch(counselorUser, action(productId, "PUBLISH"))).errorCode());
    }

    @Test void forceOffShelf() {
        // TC-054：平台强制下架（原因必填）→ OFF_SHELF，用户端不可新售卖；已支付订单履约不在本模块范围
        long productId = idOf(stack.products.create(counselorUser, productReq()));
        stack.products.patch(counselorUser, action(productId, "SUBMIT"));
        stack.products.approve(productId, 9001L);
        int contractsBefore = stack.reviewMapper.countLogsByTask(stack.reviewMapper.findLatestTaskId("PRODUCT", productId));

        assertEquals(ErrorCode.REVIEW_REASON_REQUIRED.name(), S4TestStack.expectApiError(() -> stack.products.forceOffShelf(productId, 1L, null, " ")).errorCode());
        assertEquals(ProductRow.ON_SALE, stack.productMapper.findById(productId).getStatus());

        Map<String, Object> off = stack.products.forceOffShelf(productId, 1L, "VIOLATION", "违反平台内容规范");
        assertEquals(ProductRow.OFF_SHELF, off.get("status"));
        assertTrue(String.valueOf(off.get("forceOffReason")).contains("违反平台内容规范"));
        assertTrue(items(stack.products.publicList(counselorId)).isEmpty());
        assertEquals(ErrorCode.ORDER_PRODUCT_UNAVAILABLE.name(), S4TestStack.expectApiError(() -> stack.products.publicDetail(productId)).errorCode());
        assertEquals(contractsBefore + 1, stack.reviewMapper.countLogsByTask(stack.reviewMapper.findLatestTaskId("PRODUCT", productId)));
        assertEquals("FORCE_OFF_SHELF", stack.reviewMapper.logs.get(stack.reviewMapper.logs.size() - 1).getAction());

        assertEquals(ErrorCode.REVIEW_STATE_CONFLICT.name(), S4TestStack.expectApiError(() -> stack.products.forceOffShelf(productId, 1L, "VIOLATION", "重复操作")).errorCode());
        // 强制下架后咨询师可重新提交审核（需平台再次审核通过）
        Map<String, Object> relisted = stack.products.patch(counselorUser, action(productId, "RELIST"));
        assertEquals(ProductRow.PENDING_REVIEW, relisted.get("status"));
        assertNull(relisted.get("forceOffReason"));
    }

    @Test void myProductsTabsAndModeFilter() {
        long videoId = idOf(stack.products.create(counselorUser, productReq()));
        Map<String, Object> textReq = productReq();
        textReq.put("title", "30分钟文字咨询");
        textReq.put("modes", List.of(mode("TEXT", 15000)));
        textReq.put("durationOptions", List.of(30));
        long textId = idOf(stack.products.create(counselorUser, textReq));
        stack.products.patch(counselorUser, action(videoId, "SUBMIT"));
        stack.products.approve(videoId, 9001L);
        stack.products.patch(counselorUser, action(textId, "SUBMIT"));

        Map<String, Object> all = stack.products.myProducts(counselorUser, null, null);
        assertEquals(2, items(all).size());
        @SuppressWarnings("unchecked")
        Map<String, Object> counts = (Map<String, Object>) all.get("counts");
        assertEquals(1, ((Number) counts.get("onSale")).intValue());
        assertEquals(1, ((Number) counts.get("pending")).intValue());

        Map<String, Object> onSale = stack.products.myProducts(counselorUser, "ON_SALE", null);
        assertEquals(1, items(onSale).size());
        assertEquals(videoId, ((Number) items(onSale).get(0).get("id")).longValue());
        assertEquals("销售中", items(onSale).get(0).get("statusLabel"));
        Map<String, Object> pending = stack.products.myProducts(counselorUser, "PENDING", null);
        assertEquals(1, items(pending).size());
        assertEquals("待审核", items(pending).get(0).get("statusLabel"));

        Map<String, Object> textOnly = stack.products.myProducts(counselorUser, null, "TEXT");
        assertEquals(1, items(textOnly).size());
        assertEquals(textId, ((Number) items(textOnly).get(0).get("id")).longValue());

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.myProducts(counselorUser, "DELETED", null)).errorCode());
        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.myProducts(counselorUser, null, "FAX")).errorCode());

        assertEquals(ErrorCode.COMMON_PARAM_INVALID.name(), S4TestStack.expectApiError(() -> stack.products.publicDetail(999999L)).errorCode());
    }
}