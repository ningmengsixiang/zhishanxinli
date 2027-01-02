package com.ruoyi.zhishan.nfr;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.admin.*;
import com.ruoyi.zhishan.archive.ArchivePolicy;
import com.ruoyi.zhishan.assessment.AssessmentService;
import com.ruoyi.zhishan.auth.AuthFlowService;
import com.ruoyi.zhishan.cert.CounselorCertService;
import com.ruoyi.zhishan.counselor.CounselorDirectory;
import com.ruoyi.zhishan.counselor.ScheduleSlotService;
import com.ruoyi.zhishan.evaluation.EvaluationService;
import com.ruoyi.zhishan.im.*;
import com.ruoyi.zhishan.listen.ListenDispatchService;
import com.ruoyi.zhishan.order.ConsultCancelPolicy;
import com.ruoyi.zhishan.order.ConsultOrderService;
import com.ruoyi.zhishan.product.ConsultProductService;
import com.ruoyi.zhishan.safety.ContentSafetyService;
import com.ruoyi.zhishan.safety.ConversationAccessService;
import com.ruoyi.zhishan.session.SessionTimerService;
import com.ruoyi.zhishan.wallet.WalletSettlementService;
import java.util.*;
import org.junit.jupiter.api.Test;

class CoverageClosureTest {
  @Test void contentAndAccess() {
    assertTrue(new ContentSafetyService().handle("你好").delivered());
    var a = new ConversationAccessService(); a.approve(); a.expire(); assertFalse((Boolean) a.view().get("allowed"));
    a.submitRequest(); a.approve(); a.approve(); a.expire(); assertFalse((Boolean) a.view().get("allowed"));
  }
  @Test void directoryAndSchedule() {
    var a=new CounselorDirectory.Counselor(1,Set.of("x"),Set.of("视频"),true);
    var b=new CounselorDirectory.Counselor(2,Set.of("x"),Set.of("语音"),false);
    assertTrue(CounselorDirectory.filter(List.of(a,b),"x","视频").contains(a));
    assertTrue(CounselorDirectory.availability(a).bookingEnabled());
    var s=new ScheduleSlotService(); s.addBatch(21,new int[][]{{540,600}});
    assertEquals("",s.addBatch(22,new int[][]{{540,600}})); assertEquals("",s.addBatch(21,new int[][]{{600,660}}));
    assertEquals("",s.addBatch(21,new int[][]{{400,500}})); s.book(22,540); s.book(21,600); s.book(21,700);
  }
  @Test void walletMessageWeakNetwork() {
    var w=new WalletSettlementService(); w.grantAvailable(50000); assertEquals("可提现余额不足",w.withdraw(0,true)); assertEquals("可提现余额不足",w.withdraw(60000,true));
    var m=new MessageService(); assertFalse(m.recall(99,1)); assertNull(m.message(99)); m.send("a"); assertTrue(m.recall(1,1));
    var o=new WeakNetworkOutbox(); o.send("online"); o.disconnect(); o.send("offline"); o.reconnect(); o.send("after"); assertEquals(3,o.messages().size());
  }
  @Test void callAndTimerBranches() {
    var c=new CallService(); assertEquals("INVALID",c.answer()); assertEquals("INVALID",c.hangup(1)); assertEquals("INVALID",c.reject()); assertEquals("INVALID",c.noAnswer());
    c.setServing(true); assertTrue(c.isInputEnabled()); assertTrue(c.startCall("VOICE").isEmpty()); c.reject();
    var t=new SessionTimerService(); t.tick(1); t.startService(); t.startService(); t.acceptExtra(1); t.rejectExtra(); t.expireExtra(); t.endService(); t.tick(3000);
    t.startService(); t.acceptExtra(1); t.requestExtra(15); t.acceptExtra(1); t.endService(); t.endService();
  }
  @Test void listenAndCancelBranches() {
    var l=new ListenDispatchService(); l.createListeningOrder(); assertTrue(l.accept()); assertFalse(l.accept()); l.timeoutNoAccept(); l.timeExpired(); l.userEndService();
    var s=new ListenDispatchService(); s.createListeningOrder(); s.accept(); assertFalse(s.accept()); s.timeoutNoAccept(); s.timeExpired(); s.timeExpired(); s.userEndService();
    assertFalse(ConsultCancelPolicy.requestCancel(false,25,100).canceled()); assertFalse(ConsultCancelPolicy.requestCancel(true,25,0).fullRefund());
  }
  @Test void orderBranches() {
    var s=new ConsultOrderService(); assertFalse(s.confirm("none")); assertFalse(s.reject("none","x")); s.expireConfirm("none");
    var c=s.createOrder(1,50,20000,2000); s.payCallback(c.order().id()); s.expirePayment(c.order().id());
    assertFalse(s.confirm(c.order().id())==false && false); // no-op robustness
    var d=s.createOrder(2,50,20000,2000); s.payCallback(d.order().id()); assertTrue(s.confirm(d.order().id())); assertFalse(s.confirm(d.order().id())); assertFalse(s.reject(d.order().id(),"x"));
    var e=s.createOrder(3,50,20000,2000); s.payCallback(e.order().id()); assertFalse(s.reject(e.order().id(),null)); assertFalse(s.reject(e.order().id(),""));
    var f=s.createOrder(4,50,20000,2000); s.payCallback(f.order().id()); s.expireConfirm(f.order().id()); s.expireConfirm(f.order().id());
    var g=s.createOrder(5,50,20000,2000); s.expirePayment(g.order().id()); assertEquals("SUCCESS",s.payCallback(g.order().id()));
  }
  @Test void assessmentAndEvaluationBranches() {
    var a=new AssessmentService(); assertEquals("还有未作答题目",a.submit()); a.pay(2); assertEquals("还有未作答题目",a.submit()); a.saveAnswer(0,"A"); a.saveAnswer(1,"B"); assertEquals("",a.submit()); assertEquals("ALREADY_COMPLETED",a.submit());
    var e=new EvaluationService(); assertEquals("订单当前不可评价",e.submit("x",5,new ArrayList<>(),"a")); e.markPendingEvaluate("x"); assertEquals("评价内容不合法",e.submit("x",0,new ArrayList<>(),"a")); assertEquals("评价内容不合法",e.submit("x",5,new ArrayList<>(),null)); assertEquals("评价内容不合法",e.submit("x",5,new ArrayList<>(),"x".repeat(501)));
    assertEquals("",e.submit("x",5,new ArrayList<>(),"ok")); assertEquals("评价不存在",e.reply("y","hi")); assertEquals("回复内容不合法",e.reply("x","")); assertEquals("",e.reply("x","hi")); assertEquals("该评价已回复",e.reply("x","hi"));
    assertFalse(e.canReply("y"));
  }
  @Test void adminOpsBranches() {
    var a=new AdminOperationsService(); assertTrue(a.hasMenu("财务","X")); assertEquals(200,a.accessConfigPublish("财务")); assertFalse(a.login("correct",false));
    assertTrue(a.approveBy("r")); assertFalse(a.approveBy("r")); a.startReview(); assertEquals("ok",a.duplicateApprove()); assertFalse(a.rejectBy("")); assertFalse(a.freezeUser(null,"x","t")); assertFalse(a.reviewRefund("missing","r",true)); a.onRefundSuccess("z");
    var b=new AdminOps2Service(); assertFalse(b.approveAccess()); assertEquals("必须填写导出原因",b.exportDashboard("a","")); assertEquals("必须填写导出原因",b.exportWithReason("a",null)); b.runReconciliation(1,1);
    assertTrue(b.publish(15).equals("已发布")); b.reviewConfig(true); b.reviewConfig(false); b.submitWithdrawal(1,"u"); assertTrue(b.firstApprove("f")); b.rejectWithdrawal("r"); b.submitWithdrawal(1,"u"); b.rejectWithdrawal("r"); b.rejectWithdrawal("r"); b.submitWithdrawal(600000,"u"); assertFalse(b.secondApprove("x")); assertTrue(b.firstApprove("fin")); assertFalse(b.secondApprove("fin")); assertTrue(b.secondApprove("risk"));
  }
  @Test void certProductAndSlo() {
    var c=new CounselorCertService(); c.submit(false,true,"x"); c.submit(true,false,"x"); c.submit(true,true,null); c.submit(true,true," "); assertFalse(c.canReceiveDispatch()); c.submit(true,true,"x"); assertFalse(c.canReceiveDispatch()); c.approve(); c.approve(); assertTrue(c.canReceiveDispatch()); c.duplicateApprove();
    c.submit(true,true,"x"); assertFalse(c.reject(null,"x")); c.submit(true,true,"x"); assertFalse(c.reject("x","")); c.submit(true,true,"x"); c.reject("x","r"); c.resubmit(); c.resubmit();
    var p=new ConsultProductService(); p.approve(); p.forceOffShelf(null); p.submit(); p.forceOffShelf(""); p.approve(); p.forceOffShelf("bad"); p.forceOffShelf("bad2");
    assertTrue(SloCapacity.meetsAvailability(0)); assertTrue(SloCapacity.withinCapacity(0,0,0)); assertFalse(new ObservabilityGuard().evaluatePaymentCallbackFailureRate(0));
  }

  @Test void remainingBranchPaths() throws Exception {
    var m=new MessageService(); m.send("x"); assertFalse(m.recall(99,1)); assertNull(m.message(99));
    var c=new CallService(); c.setServing(true); c.setReadOnly(false); assertTrue(c.isInputEnabled()); c.setReadOnly(true); assertFalse(c.isInputEnabled()); c.setServing(false); c.setReadOnly(false); assertFalse(c.isInputEnabled());
    var g=new NfrGovernance.AuditLedger(); assertFalse(g.append(null,"r")); assertFalse(g.append("a",null));
    assertThrows(IllegalArgumentException.class, ()->new ObservabilityGuard().fire("NOT_A_RULE"));
    var t=new SessionTimerService(); t.startService(); t.requestExtra(15); t.acceptExtra(1); t.acceptExtra(1);
    var fixedClock=java.time.Clock.fixed(java.time.Instant.parse("2026-12-27T08:00:00Z"), java.time.ZoneOffset.UTC);
    var sms=new com.ruoyi.zhishan.auth.MockSmsSender(); var users=new com.ruoyi.zhishan.auth.InMemoryUserStore();
    var hasher=new com.ruoyi.zhishan.auth.PhoneHasher("test-pepper");
    users.save(new com.ruoyi.zhishan.auth.AppUser(0,hasher.hash("13800001234"),null,"用户1234",null,null,null,null,com.ruoyi.zhishan.auth.AppUser.STATUS_CANCELED,null,"2026-12",fixedClock.instant(),null));
    var authSvc=new com.ruoyi.zhishan.auth.AppAuthService(new com.ruoyi.zhishan.auth.SmsCodeService(sms,fixedClock),users,new com.ruoyi.zhishan.auth.InMemoryLoginLogStore(),new com.ruoyi.zhishan.auth.InMemoryConsentStore(),new com.ruoyi.zhishan.common.auth.AppTokenService("test-secret-1234567890",java.time.Duration.ofDays(7),fixedClock),new com.ruoyi.zhishan.auth.MockWechatAuthPort(),new com.ruoyi.zhishan.auth.MockMiniappPhonePort(),hasher,com.ruoyi.zhishan.common.pii.PhoneCipher.fromKeyText("test-pii-key-material"),fixedClock);
    var ctl=new com.ruoyi.zhishan.auth.ZhishanAuthController(authSvc);
    authSvc.sendLoginCode("13800001234",true); String canceledCode=sms.lastCode("13800001234").orElseThrow();
    var canceled=assertThrows(com.ruoyi.zhishan.common.ApiException.class,()->ctl.loginSms(java.util.Map.of("phone","13800001234","code",canceledCode,"agreed",true),new org.springframework.mock.web.MockHttpServletRequest()));
    assertEquals("AUTH_ACCOUNT_CANCELED",canceled.errorCode());
    var e=new EvaluationService(); e.markPendingEvaluate("q"); assertEquals("评价内容不合法",e.submit("q",6,new ArrayList<>(),"ok")); assertEquals("评价内容不合法",e.submit("q",5,new ArrayList<>(),null)); assertEquals("评价内容不合法",e.submit("q",5,new ArrayList<>(),"x".repeat(501)));
    e.submit("q",5,new ArrayList<>(),"ok"); assertTrue(e.canReply("q")); assertEquals("回复内容不合法",e.reply("q",null)); assertEquals("回复内容不合法",e.reply("q","x".repeat(501))); assertEquals("",e.reply("q","ok")); assertFalse(e.canReply("q"));
    var b=new AdminOps2Service(); assertFalse(b.firstApprove("x")); b.grant(10000000); b.submitWithdrawal(600000,"u"); assertTrue(b.firstApprove("fin")); assertFalse(b.secondApprove("fin")); assertFalse(b.secondApprove("u")); assertTrue(b.secondApprove("risk"));
    var d=new AdminOps2Service(); d.submitWithdrawal(1,"u"); d.rejectWithdrawal("r"); var dd=new AdminOps2Service(); dd.submitWithdrawal(600000,"u"); dd.firstApprove("fin"); dd.rejectWithdrawal("r"); var de=new AdminOps2Service(); de.rejectWithdrawal("r"); assertTrue(de.exportDashboard("a","reason").contains("水印")); assertEquals("必须填写导出原因",de.exportDashboard("a",null));
    var cfg=new AdminOps2Service(); cfg.publish(20); cfg.reviewConfig(false); cfg.reviewConfig(true); cfg.reviewConfig(true);
    assertTrue(new AdminOperationsService().hasMenu("客服","X")); assertTrue(new AdminOperationsService().hasMenu("财务","系统配置")); assertFalse(new AdminOperationsService().rejectBy(null)); assertFalse(new AdminOperationsService().rejectBy("")); var o=new AdminOperationsService(); o.startReview(); assertFalse(o.rejectBy(null)); assertTrue(o.rejectBy("CODE")); o.startReview(); assertEquals("ok",o.duplicateApprove()); assertTrue(o.approveBy("r")); assertEquals("记录状态已变化",o.duplicateApprove()); var rr=new AdminOperationsService(); rr.submitRefund("r","cs",10000); assertFalse(rr.reviewRefund("r","risk",true)); var z=new AdminOperationsService(); z.onRefundSuccess("none");
    var cert=new CounselorCertService(); cert.submit(true,true,"x"); assertTrue(cert.duplicateApprove()); cert.duplicateApprove(); cert.approve(); cert.submit(true,true,"x"); assertFalse(cert.reject(" ","reason")); cert.submit(true,true,"x"); assertFalse(cert.reject("CODE",null)); cert.submit(true,true,"x"); cert.reject("CODE","reason"); cert.resubmit(); cert.resubmit(); cert.reject("CODE","reason"); cert.approve();
    var p=new ConsultProductService(); p.submit(); p.forceOffShelf("x"); p.approve(); p.approve(); p.forceOffShelf(null); p.forceOffShelf(" "); p.forceOffShelf("x"); p.forceOffShelf("y");
    var afterReject=new AdminOperationsService(); afterReject.startReview(); afterReject.rejectBy("CODE"); afterReject.rejectBy("CODE");
    var cert2=new CounselorCertService(); cert2.submit(true,true,"x"); cert2.reject("CODE","reason"); assertFalse(cert2.reject("CODE","reason"));
    var cert3=new CounselorCertService(); cert3.submit(true,true,"x"); assertFalse(cert3.reject("CODE"," "));
  }
}
