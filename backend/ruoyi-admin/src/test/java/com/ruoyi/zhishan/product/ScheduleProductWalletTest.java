package com.ruoyi.zhishan.product;
import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.zhishan.counselor.ScheduleSlotService;
import com.ruoyi.zhishan.wallet.WalletSettlementService;
import org.junit.jupiter.api.Test;
class ScheduleProductWalletTest {
  @Test void tc048_addNonOverlappingSlots() { var s=new ScheduleSlotService(); assertEquals("",s.addBatch(21,new int[][]{{540,600},{600,660}})); assertEquals(2,s.visibleSlots().size()); }
  @Test void tc049_overlappingSlotRejected() { var s=new ScheduleSlotService(); s.addBatch(21,new int[][]{{540,600}}); assertEquals("时间重叠",s.addBatch(21,new int[][]{{570,630}})); assertEquals(1,s.visibleSlots().size()); }
  @Test void tc050_bookedSlotNotVisible() { var s=new ScheduleSlotService(); s.addBatch(21,new int[][]{{540,600}}); s.book(21,540); assertEquals(0,s.visibleSlots().size()); }
  @Test void tc051_specialRuleBlocksOneSessionAllowsTwo() { var s=new ScheduleSlotService(); assertTrue(s.validateSpecialRule(2,1).contains("至少")); assertEquals("",s.validateSpecialRule(2,2)); }
  @Test void tc052_submittedProductPendingAndHidden() { var s=new ConsultProductService(); s.submit(); assertEquals("待审核",s.status()); assertFalse(s.visibleToUser()); }
  @Test void tc053_approvedProductVisible() { var s=new ConsultProductService(); s.submit(); s.approve(); assertEquals("已上架",s.status()); assertTrue(s.visibleToUser()); assertEquals(1,s.reviewLogCount()); }
  @Test void tc054_forceOffShelfBlocksNewOrdersKeepsPaid() { var s=new ConsultProductService(); s.submit(); s.approve(); s.forceOffShelf("违规"); assertEquals("已下架",s.status()); assertFalse(s.canCreateNewOrder()); assertTrue(s.existingPaidOrderStillDelivers()); }
  @Test void tc055_completedOrderSettlesBySnapshotCommission() { var s=new WalletSettlementService(); s.settleOrder(20000,2000); assertEquals(16000,s.availableCent()); assertEquals(16000,s.ledgerTotalCent()); }
  @Test void tc056_withdrawalFreezesBalance() { var s=new WalletSettlementService(); s.grantAvailable(50000); assertEquals("",s.withdraw(20000,true)); assertEquals(30000,s.availableCent()); assertEquals(20000,s.frozenCent()); assertEquals(1,s.withdrawalCount()); }
  @Test void tc057_missingBankCardBlocksWithdrawal() { var s=new WalletSettlementService(); s.grantAvailable(50000); assertTrue(s.withdraw(20000,false).contains("银行卡")); assertEquals(0,s.withdrawalCount()); assertEquals(50000,s.availableCent()); }
}
