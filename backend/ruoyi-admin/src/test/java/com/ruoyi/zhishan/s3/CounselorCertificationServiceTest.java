package com.ruoyi.zhishan.s3;

import static org.junit.jupiter.api.Assertions.*;

import com.ruoyi.zhishan.common.ApiException;
import com.ruoyi.zhishan.counselor.CounselorCertificationService;
import com.ruoyi.zhishan.counselor.ReviewLogRow;
import com.ruoyi.zhishan.counselor.ReviewTaskRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** TK-008 / TC-044..047：咨询师认证（实名 + 5 类职业认证）提交、审核通过、驳回重提、重复审核保护。 */
class CounselorCertificationServiceTest {
    private S3TestStack stack;
    private long userId;

    @BeforeEach void setUp() {
        stack = new S3TestStack();
        userId = stack.newUser("13800001234");
    }

    static String validIdNumber() {
        String prefix = "37080219900101123";
        int[] weights = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
        char[] check = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
        int sum = 0;
        for (int i = 0; i < 17; i++) sum += (prefix.charAt(i) - '0') * weights[i];
        return prefix + check[sum % 11];
    }

    static Map<String, Object> realNamePayload() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("realName", "张三");
        p.put("idNumber", validIdNumber());
        p.put("idFrontUrl", "https://cdn.example.com/id-front.jpg");
        p.put("idBackUrl", "https://cdn.example.com/id-back.jpg");
        return p;
    }

    static Map<String, Object> professionalPayload(String certName) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("certName", certName);
        p.put("certNo", "CERT-2026-001");
        p.put("certImages", List.of("https://cdn.example.com/c1.jpg", "https://cdn.example.com/c2.jpg"));
        return p;
    }

    static Map<String, Object> submitReq(String type, Map<String, Object> payload) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("type", type);
        req.put("payload", payload);
        return req;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> certList(Map<String, Object> resp) {
        return (List<Map<String, Object>>) resp.get("certifications");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> summary(Map<String, Object> resp) {
        return (Map<String, Object>) resp.get("summary");
    }

    @Test void tc044_submitProducesPendingRecordAndBlocksProductAndDispatch() {
        Map<String, Object> initial = stack.certs.list(userId, null);
        List<Map<String, Object>> all = certList(initial);
        assertEquals(6, all.size(), "六类认证 = 实名 + 5 类职业认证");
        assertTrue(all.stream().allMatch(c -> "NONE".equals(c.get("status"))));
        assertEquals(false, summary(initial).get("canListProduct"));
        assertEquals(false, summary(initial).get("canReceiveDispatch"));

        Map<String, Object> submitted = stack.certs.submit(userId, submitReq("REAL_NAME", realNamePayload()));
        assertEquals("PENDING", submitted.get("status"));
        assertEquals("实名认证", submitted.get("label"));
        assertNotNull(submitted.get("recordId"));
        @SuppressWarnings("unchecked")
        Map<String, Object> masked = (Map<String, Object>) submitted.get("payload");
        assertEquals("370***********" + validIdNumber().substring(14), masked.get("idNumberMasked"));
        assertFalse(masked.containsKey("idNumber"), "返回体不得回显身份证明文");
        assertFalse(masked.containsKey("idNumberCipher"), "返回体不得暴露密文");
        String stored = stack.certMapper.byId.get(((Number) submitted.get("recordId")).longValue()).getPayload();
        assertFalse(stored.contains(validIdNumber()), "落库 payload 不得含身份证明文");

        ApiException duplicate = S3TestStack.expectApiError(
                () -> stack.certs.submit(userId, submitReq("REAL_NAME", realNamePayload())));
        assertEquals("认证审核中，请勿重复提交", duplicate.getMessage());

        Map<String, Object> professional = stack.certs.submit(userId,
                submitReq("COUNSELOR", professionalPayload("心理咨询师证书")));
        assertEquals("PENDING", professional.get("status"));
        assertEquals("心理咨询师认证", professional.get("label"));

        Map<String, Object> after = stack.certs.list(userId, null);
        assertEquals(2, summary(after).get("pendingCount"));
        assertEquals(false, summary(after).get("canListProduct"), "审核通过前不得上架商品");
        assertEquals(false, summary(after).get("canReceiveDispatch"), "审核通过前不得接收派单");
        assertEquals(2, stack.reviewMapper.tasks.size());
        ReviewTaskRow task = stack.reviewMapper.tasks.get(0);
        assertEquals("REAL_NAME_CERT", task.getBizType());
        assertEquals("PENDING", task.getStatus());
        assertEquals(userId, task.getSubmitterId());
        assertEquals("PROFESSIONAL_CERT", stack.reviewMapper.tasks.get(1).getBizType());
        assertEquals(1, stack.counselorMapper.findByUserId(userId).getId() > 0 ? 1 : 0);
    }

    @Test void tc044_submitValidatesTypeIdNumberAndCertificateImages() {
        assertEquals("认证类型不合法", S3TestStack.expectApiError(
                () -> stack.certs.submit(userId, submitReq("UNKNOWN", realNamePayload()))).getMessage());
        Map<String, Object> badId = realNamePayload();
        badId.put("idNumber", "370802199001011231");
        assertEquals("身份证号格式不正确", S3TestStack.expectApiError(
                () -> stack.certs.submit(userId, submitReq("REAL_NAME", badId))).getMessage());
        Map<String, Object> noImages = professionalPayload("倾听师证书");
        noImages.remove("certImages");
        assertEquals("请上传 1-9 张证书图片（certImages）", S3TestStack.expectApiError(
                () -> stack.certs.submit(userId, submitReq("LISTENER", noImages))).getMessage());
        Map<String, Object> tooMany = professionalPayload("倾听师证书");
        tooMany.put("certImages", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"));
        assertEquals("请上传 1-9 张证书图片（certImages）", S3TestStack.expectApiError(
                () -> stack.certs.submit(userId, submitReq("LISTENER", tooMany))).getMessage());
        assertTrue(stack.certMapper.byId.isEmpty(), "校验失败不得落库");
        assertEquals(0, stack.reviewMapper.tasks.size());
    }

    @Test void tc045_approveShowsResultNotifiesAndEnablesBusiness() {
        long realId = ((Number) stack.certs.submit(userId, submitReq("REAL_NAME", realNamePayload()))
                .get("recordId")).longValue();
        long proId = ((Number) stack.certs.submit(userId, submitReq("COUNSELOR", professionalPayload("心理咨询师证书")))
                .get("recordId")).longValue();

        Map<String, Object> approvedReal = stack.certs.approve(realId, 9001);
        assertEquals("APPROVED", approvedReal.get("status"));
        assertEquals(true, approvedReal.get("notified"));
        assertNotNull(approvedReal.get("approvedAt"));
        assertEquals(false, summary(stack.certs.list(userId, null)).get("canListProduct"),
                "仅实名通过、职业认证未通过时仍不可上架商品");

        Map<String, Object> approvedPro = stack.certs.approve(proId, 9001);
        assertEquals("APPROVED", approvedPro.get("status"));
        assertEquals(true, approvedPro.get("notified"));

        Map<String, Object> resp = stack.certs.list(userId, null);
        Map<String, Object> sum = summary(resp);
        assertEquals(true, sum.get("realNameVerified"));
        assertEquals(true, sum.get("professionalVerified"));
        assertEquals(true, sum.get("canListProduct"));
        assertEquals(true, sum.get("canReceiveDispatch"));
        assertTrue(((List<?>) sum.get("verifiedTypes")).containsAll(List.of("REAL_NAME", "COUNSELOR")));
        assertEquals(0, sum.get("pendingCount"));

        CounselorCertificationService.CertState state = stack.certs.certState(
                stack.counselorMapper.findByUserId(userId).getId());
        assertTrue(state.canReceiveDispatch());
        assertTrue(state.canListProduct());

        assertEquals(2, stack.reviewMapper.logs.size());
        ReviewLogRow log = stack.reviewMapper.logs.get(0);
        assertEquals("APPROVED", log.getAction());
        assertEquals(9001L, log.getAdminId());
        assertEquals(0, stack.reviewMapper.tasks.stream().filter(t -> "PENDING".equals(t.getStatus())).count());
        assertTrue(stack.reviewMapper.tasks.stream().allMatch(t -> Long.valueOf(9001L).equals(t.getAssigneeAdminId())));
    }

    @Test void tc046_rejectNeedsReasonAndResubmitLinksOriginalApplication() {
        long firstId = ((Number) stack.certs.submit(userId, submitReq("LISTENER", professionalPayload("倾听师证书")))
                .get("recordId")).longValue();
        ApiException noReason = S3TestStack.expectApiError(() -> stack.certs.reject(firstId, 9002, "", " "));
        assertEquals("REVIEW_REASON_REQUIRED", noReason.errorCode());
        assertEquals(400, noReason.httpStatus());

        Map<String, Object> rejected = stack.certs.reject(firstId, 9002, "CERT_BLURRY", "证书图片模糊，请重新上传");
        assertEquals("REJECTED", rejected.get("status"));
        assertEquals("CERT_BLURRY", rejected.get("rejectReasonCode"));
        assertEquals("证书图片模糊，请重新上传", rejected.get("rejectReason"));

        Map<String, Object> filtered = stack.certs.list(userId, "LISTENER");
        assertEquals(1, certList(filtered).size());
        assertEquals("REJECTED", certList(filtered).get(0).get("status"));

        Map<String, Object> resubmitted = stack.certs.submit(userId,
                submitReq("LISTENER", professionalPayload("倾听师证书（新）")));
        long secondId = ((Number) resubmitted.get("recordId")).longValue();
        assertNotEquals(firstId, secondId, "重提应生成新记录");
        assertEquals("PENDING", resubmitted.get("status"));
        assertEquals(firstId, ((Number) resubmitted.get("parentId")).longValue(), "新记录需关联原申请");
        assertEquals("REJECTED", stack.certMapper.byId.get(firstId).getStatus(), "原申请保留驳回历史");
        assertEquals(1, stack.reviewMapper.logs.size());
        assertEquals("REJECTED", stack.reviewMapper.logs.get(0).getAction());

        assertEquals("认证类型不合法", S3TestStack.expectApiError(() -> stack.certs.list(userId, "BAD")).getMessage());
    }

    @Test void tc047_repeatReviewReturnsConflictAndDoesNotWriteExtraLog() {
        long certId = ((Number) stack.certs.submit(userId, submitReq("REAL_NAME", realNamePayload()))
                .get("recordId")).longValue();
        stack.certs.approve(certId, 9001);
        assertEquals(1, stack.reviewMapper.logs.size());

        ApiException conflict = S3TestStack.expectApiError(() -> stack.certs.approve(certId, 9003));
        assertEquals("REVIEW_STATE_CONFLICT", conflict.errorCode());
        assertEquals(409, conflict.httpStatus());
        assertEquals("该记录已被处理，请刷新", conflict.getMessage());
        assertEquals(1, stack.reviewMapper.logs.size(), "重复审核不得重复写审核日志");
        assertEquals("APPROVED", stack.certMapper.byId.get(certId).getStatus());

        ApiException missing = S3TestStack.expectApiError(() -> stack.certs.approve(9999L, 9001));
        assertEquals("认证记录不存在", missing.getMessage());
    }
}