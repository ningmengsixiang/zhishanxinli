package com.ruoyi.zhishan.im;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class MessageAndCallTest {
  @Test void tc034_sendTextGetsIncrementingSeqAndDelivered() { var s=new MessageService(); assertEquals("",s.send("你好")); assertEquals(1,s.messages().size()); assertEquals(1,s.message(1).seq()); assertEquals("已送达",s.message(1).status()); }
  @Test void tc035_recallWithin2MinHidesContentAndAudits() { var s=new MessageService(); s.send("你好"); assertTrue(s.recall(1,120)); assertNull(s.message(1).content()); assertTrue(s.message(1).recalled()); assertTrue(s.auditLog().contains("RECALL 1")); assertEquals("对方撤回了一条消息",MessageService.RECALLED_TEXT); }
  @Test void tc036_recallAfter2MinIsRejected() { var s=new MessageService(); s.send("你好"); assertFalse(s.recall(1,121)); assertFalse(s.message(1).recalled()); assertEquals("你好",s.message(1).content()); }
  @Test void tc037_readOnlySessionRejectsNewMessage() { var s=new MessageService(); s.setReadOnly(true); assertEquals("会话已结束，仅可查看",s.send("hi")); assertEquals(0,s.messageCount()); }
  @Test void tc038_connectedVideoCallBillsWithinRemaining() { var s=new CallService(); s.setServing(true); assertEquals("",s.startCall("VIDEO")); assertEquals("",s.answer()); assertEquals("CONNECTED",s.state()); assertEquals("",s.hangup(600)); assertEquals(600,s.billedSec()); assertEquals(2400,s.remainingSec()); }
  @Test void tc039_rejectedOrUnansweredCallIsNotBilled() { var s=new CallService(); s.setServing(true); s.startCall("VOICE"); assertEquals("对方已拒绝",s.reject()); assertEquals(0,s.billedSec()); assertEquals("REJECTED",s.state()); s.startCall("VOICE"); assertEquals("对方无应答",s.noAnswer()); assertEquals(0,s.billedSec()); }
  @Test void tc040_callOutsideServiceOrReadOnlyIsRejected() { var s=new CallService(); assertEquals("当前不在服务时间内",s.startCall("VIDEO")); assertFalse(s.isInputEnabled()); s.setServing(true); s.setReadOnly(true); assertEquals("当前不在服务时间内",s.startCall("VIDEO")); }
}
