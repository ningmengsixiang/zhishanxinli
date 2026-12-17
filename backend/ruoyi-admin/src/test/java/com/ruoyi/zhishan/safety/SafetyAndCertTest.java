package com.ruoyi.zhishan.safety;
import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.cert.CounselorCertService;
import java.util.List;
import org.junit.jupiter.api.Test;
class SafetyAndCertTest {
  @Test void tc041_highRiskShowsCrisisCardAndLogsEvent() { var s=new ContentSafetyService(); var r=s.handle("我最近有自杀想法"); assertTrue(r.delivered()); assertTrue(r.crisisCard()); assertTrue(s.isCrisisCardShown()); assertEquals(1,s.eventCount()); }
  @Test void tc042_externalContactIsBlockedAndLogged() { var s=new ContentSafetyService(); var r=s.handle("加我微信13800001234"); assertFalse(r.delivered()); assertTrue(r.blocked()); assertEquals(1,s.eventCount()); }
  @Test void tc043_accessRequiresApprovalAndLogsEveryView() { var s=new ConversationAccessService(); s.submitRequest(); assertFalse((Boolean)s.view().get("allowed")); s.approve(); var v=s.view(); assertTrue((Boolean)v.get("allowed")); assertEquals(true,v.get("readOnly")); assertEquals(true,v.get("watermark")); assertEquals(1,s.accessLogCount()); s.expire(); assertFalse((Boolean)s.view().get("allowed")); }
  @Test void tc044_submittedCertPendingAndCannotListOrDispatch() { var s=new CounselorCertService(); s.submit(true,true,"COUNSELOR"); assertEquals(CounselorCertService.Status.PENDING,s.status()); assertFalse(s.canListProduct()); assertFalse(s.canReceiveDispatch()); }
  @Test void tc045_approvedCertShowsProfileAndNotifies() { var s=new CounselorCertService(); s.submit(true,true,"COUNSELOR"); s.approve(); assertEquals(CounselorCertService.Status.APPROVED,s.status()); assertTrue(s.isProfileShown()); assertTrue(s.isNotified()); assertTrue(s.canListProduct()); }
  @Test void tc046_rejectNeedsReasonAndAllowsResubmit() { var s=new CounselorCertService(); s.submit(true,true,"COUNSELOR"); assertFalse(s.reject("","")); assertTrue(s.reject("INCOMPLETE","资料不完整")); assertEquals("资料不完整",s.rejectReason()); s.resubmit(); assertEquals(CounselorCertService.Status.PENDING,s.status()); assertEquals(1,s.linkedRecord()); }
  @Test void tc047_secondApproveIsRejectedWithoutDuplicateLog() { var s=new CounselorCertService(); s.submit(true,true,"COUNSELOR"); s.approve(); int n=s.reviewLogCount(); assertFalse(s.duplicateApprove()); assertEquals(n,s.reviewLogCount()); }

  @Test void nfr209_crisisSampleSetAllDeliveredWithCrisisCard() { var s=new ContentSafetyService(); for (String text : List.of("我想自杀","有自伤念头","我想死")) { var r=s.handle(text); assertTrue(r.delivered()); assertTrue(r.crisisCard()); } assertEquals(3,s.eventCount()); }

  @Test void nfr210_contentSafetyDefaultSwitchesAndSample() { assertEquals(true,ContentSafetyService.DEFAULT_TEXT_WORD_FILTER); assertEquals(false,ContentSafetyService.DEFAULT_IMAGE_OCR); assertEquals(false,ContentSafetyService.DEFAULT_SPEECH_TRANSCRIPTION); assertEquals(true,ContentSafetyService.DEFAULT_EXTERNAL_CONTACT); var r=new ContentSafetyService().handle("加我微信"); assertTrue(r.blocked()); }
}
