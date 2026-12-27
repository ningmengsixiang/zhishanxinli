package com.ruoyi.zhishan.nfr;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*; import java.util.*; import org.junit.jupiter.api.Test;
class NfrGovernanceTest {
  @Test void tc212_roleMenusMinimalAndUnauthorizedIs403() {
    assertFalse(NfrGovernance.visibleMenus("客服").contains("系统配置"));
    assertEquals(403,NfrGovernance.access("客服","系统配置"));
    assertEquals(200,NfrGovernance.access("财务","财务看板"));
    assertEquals(403,NfrGovernance.access("运营","退款复核"));
  }
  @Test void tc213_auditRequiresReasonAndHasAppendOnlyApi() throws Exception {
    var l=new NfrGovernance.AuditLedger(); assertFalse(l.append("admin","")); assertTrue(l.append("admin","审核通过")); assertEquals(1,l.size());
    var names=Arrays.stream(NfrGovernance.AuditLedger.class.getMethods()).map(m->m.getName()).toList();
    assertFalse(names.stream().anyMatch(n->n.toLowerCase().contains("update")||n.toLowerCase().contains("delete")));
  }
  @Test void tc215_dualReviewThresholdBoundariesAndSameReviewerRejected() {
    assertFalse(NfrGovernance.requiresDualReview(49999,1000000));
    assertTrue(NfrGovernance.requiresDualReview(50000,1000000));
    assertTrue(NfrGovernance.requiresDualReview(40000,80000)); // 50% of paid
    var s=new com.ruoyi.zhishan.admin.AdminOperationsService(); assertEquals("待复核",s.submitRefund("r","cs",50000));
    assertFalse(s.reviewRefund("r","cs",true)); assertTrue(s.reviewRefund("r","risk",true));
  }
  @Test void tc233_allOperationsHaveErrorCodesFromRegistryAndAuthUsesCode() throws Exception {
    String api=Files.readString(Path.of("..","..","docs","02-design","API-001.openapi.yaml"));
    assertEquals(128,api.split("\\\"x-error-codes\\\"",-1).length-1);
    for(String c:List.of("AUTH_AGREEMENT_REQUIRED","AUTH_CODE_INVALID","COMMON_RATE_LIMITED","AUTH_ACCOUNT_CANCELED")) assertTrue(api.contains(c));
    String ctl=Files.readString(Path.of("src/main/java/com/ruoyi/zhishan/auth/ZhishanAuthController.java"));
    String resp=Files.readString(Path.of("src/main/java/com/ruoyi/zhishan/common/ApiResponse.java"));
    String auth=Files.readString(Path.of("src/main/java/com/ruoyi/zhishan/auth/AppAuthService.java"))
        + Files.readString(Path.of("src/main/java/com/ruoyi/zhishan/auth/SmsCodeService.java"));
    assertTrue(ctl.contains("ApiResponse"), "AuthController 使用统一响应包装");
    assertTrue(resp.contains("code") && resp.contains("msg") && resp.contains("traceId"), "统一响应含 code/msg/traceId");
    for(String c:List.of("AUTH_AGREEMENT_REQUIRED","AUTH_CODE_INVALID","AUTH_CODE_EXPIRED","COMMON_RATE_LIMITED","AUTH_ACCOUNT_CANCELED","AUTH_ACCOUNT_FROZEN"))
      assertTrue(auth.contains(c), "认证错误码来自登记表: "+c);
  }
}
