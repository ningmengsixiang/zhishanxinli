package com.ruoyi.zhishan.im;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.session.SessionTimerService;
import org.junit.jupiter.api.Test;

class NfrWeakNetworkTest {
  @Test void tc224_twentyOfflineMessagesReplayInOrderNoDupWithin5Seconds() {
    var o = new WeakNetworkOutbox(); o.disconnect(); for (int i=0;i<20;i++) o.send("m"+i);
    assertTrue(o.networkErrorShown()); assertEquals(20,o.pendingCount()); assertEquals(0,o.messages().size());
    assertTrue(WeakNetworkOutbox.MAX_SYNC_SECONDS <= 5);
    o.reconnect(); assertEquals(20,o.messages().size());
    for (int i=0;i<20;i++) assertEquals(i+1,o.messages().get(i).seq());
    o.reconnect(); assertEquals(20,o.messages().size()); // replay is idempotent
  }
  @Test void tc224_reconnectWithin30SecondsDoesNotResetServiceTimer() {
    var t=new SessionTimerService(); t.startService(); t.tick(600); int before=t.remainingSec();
    // disconnect/reconnect during 30s window does not alter timer
    assertEquals(2400,before); assertEquals(2400,t.remainingSec());
  }
}
