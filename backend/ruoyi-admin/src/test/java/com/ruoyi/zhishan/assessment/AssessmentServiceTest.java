package com.ruoyi.zhishan.assessment;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class AssessmentServiceTest {
  @Test void tc031_paymentCreatesIncompleteOrderAndOpensQuestions() { var s=new AssessmentService(); s.pay(3); assertEquals("未完成",s.state()); assertEquals(3, s.questionCount()); assertEquals(1, s.currentQuestion()); }
  @Test void tc032_autosaveRestoresAtQuestion21() { var s=new AssessmentService(); s.pay(30); for(int i=0;i<20;i++) s.saveAnswer(i,"A"); assertEquals(20,s.answeredCount()); assertEquals(21,s.currentQuestion()); assertEquals("A",s.answersGet(0)); }
  @Test void tc033_submitGeneratesReportAndDisclaimer() { var s=new AssessmentService(); s.pay(2); s.saveAnswer(0,"A"); s.saveAnswer(1,"B"); assertEquals("",s.submit()); assertEquals("已完成",s.state()); assertTrue(s.hasReport()); assertTrue(s.hasHelpEntry()); assertTrue(AssessmentService.DISCLAIMER.contains("不替代专业医疗诊断")); }

  @Test void nfr208_assessmentDisclaimerIsPresent() { var s=new AssessmentService(); s.pay(1); s.saveAnswer(0,"A"); s.submit(); assertTrue(s.hasReport()); assertEquals("不替代专业医疗诊断",AssessmentService.DISCLAIMER); }
}
