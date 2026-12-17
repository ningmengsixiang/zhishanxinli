package com.ruoyi.zhishan.admin;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class AdminOperationsServiceTest {
  @Test void tc058_adminLoginSuccessLogs() { var s=new AdminOperationsService(); assertTrue(s.login("correct",true)); assertEquals(1,s.loginLogCount()); }
  @Test void tc059_fiveWrongPasswordsThenLockedEvenCorrect() { var s=new AdminOperationsService(); for(int i=0;i<5;i++) assertFalse(s.login("wrong",true)); assertTrue(s.isLocked()); assertFalse(s.login("correct",true)); assertEquals("账号已锁定 15 分钟",s.lockMessage()); }
  @Test void tc060_customerServiceNoConfigMenuAnd403() { var s=new AdminOperationsService(); assertFalse(s.hasMenu("客服","系统配置")); assertEquals(403,s.accessConfigPublish("客服")); }
  @Test void tc061_noDirectEditApi() { assertFalse(AdminOperationsService.hasDirectDataEditApi()); }
  @Test void tc062_onlyOneReviewerProcessesRecord() { var s=new AdminOperationsService(); s.startReview(); assertTrue(s.approveBy("A")); assertEquals("已通过",s.reviewState()); assertEquals(1,s.reviewLogCount()); assertEquals("记录状态已变化",s.duplicateApprove()); assertEquals(1,s.reviewLogCount()); }
  @Test void tc063_rejectRequiresReasonAndKeepsPending() { var s=new AdminOperationsService(); s.startReview(); assertFalse(s.rejectBy("")); assertEquals("审核中",s.reviewState()); }
  @Test void tc064_freezeRequiresReasonAndAudits() { var s=new AdminOperationsService(); assertFalse(s.freezeUser("","op","tr")); assertTrue(s.freezeUser("违规","op","trace-1")); assertEquals("冻结",s.userState()); assertTrue(s.audit().get(0).contains("trace-1")); }
  @Test void tc065_restrictCounselorBlocksNewNotExisting() { var s=new AdminOperationsService(); s.restrictCounselor(); assertFalse(s.canAcceptNewOrder()); assertTrue(s.canContinueExisting()); }
  @Test void tc066_smallRefundEffectiveDirectly() { var s=new AdminOperationsService(); assertEquals("已生效",s.submitRefund("r1","cs",10000)); assertEquals(1,s.refundLedgerCount()); }
  @Test void tc067_largeRefundNeedsDifferentReviewer() { var s=new AdminOperationsService(); assertEquals("待复核",s.submitRefund("r2","cs",60000)); assertFalse(s.reviewRefund("r2","cs",true)); assertTrue(s.reviewRefund("r2","risk",true)); assertEquals("已生效",s.refund("r2").state()); assertEquals(1,s.refundLedgerCount()); }
  @Test void tc068_reviewerRejectClosesWithoutChannelRefund() { var s=new AdminOperationsService(); s.submitRefund("r3","cs",60000); assertTrue(s.reviewRefund("r3","risk",false)); assertEquals("已关闭",s.refund("r3").state()); assertEquals(0,s.refundLedgerCount()); }
  @Test void tc069_refundCallbackIdempotent() { var s=new AdminOperationsService(); s.submitRefund("r4","cs",10000); s.onRefundSuccess("r4"); s.onRefundSuccess("r4"); assertEquals(1,s.refundLedgerCount()); }

  @Test void nfr211_idleThirtyMinutesExpiresSession() { var s=new AdminOperationsService(); assertTrue(s.login("correct",true)); assertTrue(s.isSessionActive()); s.idleForMinutes(29); assertTrue(s.isSessionActive()); s.idleForMinutes(1); assertFalse(s.isSessionActive()); }
}
