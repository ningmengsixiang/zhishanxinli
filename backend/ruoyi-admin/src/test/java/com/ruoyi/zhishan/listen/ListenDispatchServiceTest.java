package com.ruoyi.zhishan.listen;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class ListenDispatchServiceTest {
  @Test void tc026_createListeningOrderEntersDispatch() { var s=new ListenDispatchService(); s.createListeningOrder(); assertEquals("待服务",s.orderState()); assertEquals("等待接单",s.dispatchState()); }
  @Test void tc027_acceptCreatesConversationAndStartsServing() { var s=new ListenDispatchService(); s.createListeningOrder(); assertTrue(s.accept()); assertEquals("接单成功",s.dispatchState()); assertEquals("服务中",s.orderState()); assertTrue(s.isConversationCreated()); assertTrue(s.isNotified()); }
  @Test void tc028_timeoutMarksFailureAndRefund() { var s=new ListenDispatchService(); s.createListeningOrder(); s.timeoutNoAccept(); assertEquals("接单失败：超时接单",s.dispatchState()); assertTrue(s.isRefunded()); }
  @Test void tc029_timeExpiredEndsToPendingEvaluateAndReadOnly() { var s=new ListenDispatchService(); s.createListeningOrder(); s.accept(); s.timeExpired(); assertEquals("待评价",s.orderState()); assertTrue(s.isReadOnly()); assertTrue(s.isEvaluable()); }
  @Test void tc030_userEndNotifiesCounselorAndPendingEvaluate() { var s=new ListenDispatchService(); s.createListeningOrder(); s.accept(); s.userEndService(); assertEquals("待评价",s.orderState()); assertTrue(s.isNotified()); }
}
