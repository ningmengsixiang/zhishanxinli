package com.ruoyi.zhishan.admin;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
class AdminOps2Test {
  @Test void tc070_ticketSubmittedPending() { var s=new AdminOps2Service(); assertEquals("T-1",s.submitTicket("投诉","描述")); assertEquals("待处理",s.ticket().state()); }
  @Test void tc071_accessNeedsApprovalWatermarkAndLogs() { var s=new AdminOps2Service(); assertEquals("待审批",s.submitAccess()); assertFalse((Boolean)s.viewAccess(false).get("allowed")); assertTrue(s.approveAccess()); var v=s.viewAccess(false); assertTrue((Boolean)v.get("watermark")); assertTrue((Boolean)v.get("readOnly")); assertEquals(1,s.accessLogs()); assertFalse((Boolean)s.viewAccess(true).get("allowed")); }
  @Test void tc072_noEditNoDownload() { assertFalse(new AdminOps2Service().canEditOrDownload()); }
  @Test void tc073_smallWithdrawalPaidAfterFirstApproval() { var s=new AdminOps2Service(); s.grant(50000); assertEquals("待审核",s.submitWithdrawal(20000,"cs")); assertTrue(s.firstApprove("fin")); assertEquals("已打款",s.wState()); assertEquals(30000,s.available()); assertEquals(20000,s.withdrawn()); }
  @Test void tc074_largeWithdrawalNeedsDifferentReviewer() { var s=new AdminOps2Service(); s.grant(700000); assertEquals("待审核",s.submitWithdrawal(600000,"cs")); assertTrue(s.firstApprove("fin")); assertEquals("待复核",s.wState()); assertFalse(s.secondApprove("fin")); assertTrue(s.secondApprove("risk")); assertEquals("已打款",s.wState()); }
  @Test void tc075_rejectedWithdrawalUnfreezes() { var s=new AdminOps2Service(); s.grant(50000); s.submitWithdrawal(20000,"cs"); s.rejectWithdrawal("资料不全"); assertEquals("已驳回",s.wState()); assertEquals(50000,s.available()); assertEquals(0,s.frozen()); }
  @Test void tc076_reconciliationDiffAndExportAudit() { var s=new AdminOps2Service(); s.runReconciliation(100,99); assertEquals(1,s.diffCount()); assertTrue(s.exportDiff("fin").contains("水印")); assertEquals(1,s.exportAuditCount()); }
  @Test void tc077_configChangeOnlyAffectsNewOrders() { var s=new AdminOps2Service(); assertEquals(15,s.effectiveTimeout()); s.publish(20); s.reviewConfig(true); assertEquals(20,s.effectiveTimeout()); assertEquals(15,s.existingOrderTimeout()); }
  @Test void tc078_configPendingReviewUntilApproval() { var s=new AdminOps2Service(); s.publish(20); assertEquals("待复核",s.publish(20)); assertEquals(15,s.effectiveTimeout()); s.reviewConfig(true); assertEquals(20,s.effectiveTimeout()); }
  @Test void tc079_rollbackCreatesNewVersion() { var s=new AdminOps2Service(); s.publish(20); s.reviewConfig(true); s.publish(30); s.reviewConfig(true); int n=s.versionCount(); s.rollbackTo(0); assertEquals(15,s.effectiveTimeout()); assertEquals(n+1,s.versionCount()); }
  @Test void tc080_draftNotEffective() { var s=new AdminOps2Service(); s.saveDraft(20); assertEquals(15,s.effectiveTimeout()); }
  @Test void tc081_dashboardByPermission() { var s=new AdminOps2Service(); s.grantDashboard("财务","财务指标"); assertEquals(List.of("财务指标"),s.viewDashboard("财务")); }
  @Test void tc082_exportRequiresReasonAndWatermark() { var s=new AdminOps2Service(); assertEquals("必须填写导出原因",s.exportWithReason("fin","")); assertTrue(s.exportWithReason("fin","审计").contains("水印")); assertEquals(1,s.exportAudits.size()); }

  @Test void nfr214_access24hValidityReadOnlyAndLog() { assertEquals(24,AdminOps2Service.ACCESS_VALID_HOURS); var s=new AdminOps2Service(); s.submitAccess(); assertTrue(s.approveAccess()); var v=s.viewAccess(false); assertTrue((Boolean)v.get("readOnly")); assertFalse((Boolean)v.get("canDownload")); assertFalse((Boolean)s.viewAccess(true).get("allowed")); }
}
