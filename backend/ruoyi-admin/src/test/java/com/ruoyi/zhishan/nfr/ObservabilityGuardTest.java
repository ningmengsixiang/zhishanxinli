package com.ruoyi.zhishan.nfr;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class ObservabilityGuardTest {
  @Test void tc230_allNineAlertRulesExistAndFire() {
    var o=new ObservabilityGuard(); assertEquals(9,ObservabilityGuard.ALERT_RULES.size());
    for(String rule:ObservabilityGuard.ALERT_RULES) assertTrue(o.fire(rule));
    assertEquals(9,o.firedCount());
  }
  @Test void tc230_traceIdEveryLogAndSensitiveRedacted() {
    var o=new ObservabilityGuard(); o.log("phone 13800001234 id 110101199001011234"); o.log("ok");
    assertEquals(2,o.logs().size()); for(String l:o.logs()) assertTrue(l.startsWith(o.traceId()));
    assertFalse(o.logs().get(0).contains("13800001234")); assertFalse(o.logs().get(0).contains("110101199001011234"));
  }
  @Test void tc230_paymentFailureAboveOnePercentTriggersAlert() {
    var o=new ObservabilityGuard(); assertFalse(o.evaluatePaymentCallbackFailureRate(1.0)); assertTrue(o.evaluatePaymentCallbackFailureRate(1.01)); assertEquals(1,o.firedCount());
  }
}
