package com.ruoyi.zhishan.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.order.ConsultCancelPolicy;
import java.util.*;
import org.junit.jupiter.api.Test;

class CancelAndEvaluationTest {
    @Test void tc021_over24hCancelFullRefundReleaseReadOnly() {
        var r = ConsultCancelPolicy.requestCancel(true, 25, 20000);
        assertTrue(r.canceled()); assertTrue(r.fullRefund()); assertTrue(r.slotReleased()); assertTrue(r.readOnly());
    }
    @Test void tc022_under24hNeedsNegotiationAndKeepsOrder() {
        var r = ConsultCancelPolicy.requestCancel(true, 23, 20000);
        assertFalse(r.canceled()); assertTrue(r.contactSupport()); assertTrue(r.message().contains("协商")); assertFalse(r.fullRefund());
    }
    @Test void tc023_submitEvaluationCompletesAndSettles() {
        var s = new EvaluationService(); s.markPendingEvaluate("o1");
        assertEquals("", s.submit("o1", 5, new ArrayList<>(List.of("专业")), "很好"));
        assertTrue(s.isCompleted("o1")); assertTrue(s.isSettled("o1")); assertTrue(s.counselorNotified("o1")); assertEquals(1, s.evaluationCount());
    }
    @Test void tc024_duplicateEvaluationIsRejected() {
        var s = new EvaluationService(); s.markPendingEvaluate("o1"); s.submit("o1", 5, new ArrayList<>(), "好");
        assertEquals("该订单已评价", s.submit("o1", 4, new ArrayList<>(), "再次")); assertEquals(1, s.evaluationCount());
    }
    @Test void tc025_counselorCanReplyOnce() {
        var s = new EvaluationService(); s.markPendingEvaluate("o1"); s.submit("o1", 5, new ArrayList<>(), "好");
        assertEquals("", s.reply("o1", "感谢")); assertEquals("感谢", s.replyOf("o1")); assertFalse(s.canReply("o1"));
        assertEquals("该评价已回复", s.reply("o1", "再次"));
    }
}
