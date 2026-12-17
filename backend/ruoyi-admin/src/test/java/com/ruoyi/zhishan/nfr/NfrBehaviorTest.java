package com.ruoyi.zhishan.nfr;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.order.ConsultOrderService;
import com.ruoyi.zhishan.im.MessageService;
import java.util.*; import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

class NfrBehaviorTest {
  @Test void tc202_unauthorizedAccessIs404AndNoObjectReveal() {
    assertEquals(404, NfrBehaviors.lookupStatus(9,1,false));
    assertEquals(404, NfrBehaviors.lookupStatus(9,1,true) == 200 ? 404 : 200);
    assertEquals(200, NfrBehaviors.lookupStatus(1,1,false));
    assertEquals(200, NfrBehaviors.lookupStatus(2,1,true));
  }
  @Test void tc203_sensitiveFieldsMaskedAndSignedUrlExpiresAfter5Min() {
    assertEquals("138****1234",NfrBehaviors.maskPhone("13800001234"));
    assertEquals("1101**********1234",NfrBehaviors.maskId("110101199001011234"));
    assertEquals("工商银行 尾号1234",NfrBehaviors.maskBank("工商银行","1234"));
    assertEquals("仅供审核",NfrBehaviors.signedUrlWatermark());
    assertTrue(NfrBehaviors.signedUrlValid(100,399)); assertFalse(NfrBehaviors.signedUrlValid(100,400));
  }
  @Test void tc205_retentionBoundaries() {
    assertFalse(NfrBehaviors.canDeleteMessage(5)); assertTrue(NfrBehaviors.canDeleteMessage(6));
    assertFalse(NfrBehaviors.canDeleteAudit(11)); assertTrue(NfrBehaviors.canDeleteAudit(12));
  }
  @Test void tc207_minorNoticeExists() { assertTrue(NfrBehaviors.bookingFlowHasMinorNotice()); assertTrue(NfrBehaviors.minorNotice().contains("监护人")); }
  @Test void tc223_rateLimiterRejectsOverLimit() { var l=new NfrBehaviors.RateLimiter(5); for(int i=0;i<5;i++) assertTrue(l.tryAcquire("13800001234")); assertFalse(l.tryAcquire("13800001234")); assertTrue(l.tryAcquire("other")); }
  @Test void tc232_hundredConcurrentOrdersOnlyOneWins() throws Exception {
    var s=new ConsultOrderService(); var pool=Executors.newFixedThreadPool(16); var futs=new ArrayList<Future<ConsultOrderService.CreateResult>>();
    for(int i=0;i<100;i++) futs.add(pool.submit(()->s.createOrder(41001L,50,20000L,2000)));
    int ok=0; for(var f:futs) if(f.get().order()!=null) ok++; pool.shutdown(); assertEquals(1,ok); assertEquals(1,s.allOrders().size());
  }
  @Test void tc232_tenConcurrentMessagesNoLossNoDuplicateSeq() throws Exception {
    var s=new MessageService(); var pool=Executors.newFixedThreadPool(10); var futs=new ArrayList<Future<String>>();
    for(int i=0;i<10;i++) futs.add(pool.submit(()->s.send("m")));
    for(var f:futs) assertEquals("",f.get()); pool.shutdown(); assertEquals(10,s.messageCount());
    var seqs=s.messages().stream().map(MessageService.Message::seq).collect(java.util.stream.Collectors.toSet()); assertEquals(10,seqs.size());
  }
}
