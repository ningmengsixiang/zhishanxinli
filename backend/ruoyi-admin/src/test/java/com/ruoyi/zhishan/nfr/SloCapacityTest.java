package com.ruoyi.zhishan.nfr;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class SloCapacityTest {
 @Test void tc221_30DayAvailabilityBudgetBoundaries() {
   assertEquals(43200, SloCapacity.MINUTES_30_DAYS);
   assertTrue(SloCapacity.meetsAvailability(43.2)); assertFalse(SloCapacity.meetsAvailability(43.21));
 }
 @Test void tc222_capacityAssumptionsAcceptedWithinPeak() {
   assertEquals(100000,SloCapacity.USERS); assertEquals(10000,SloCapacity.DAU); assertEquals(2000,SloCapacity.DAILY_ORDERS); assertEquals(2000,SloCapacity.ACTIVE_COUNSELORS);
   assertTrue(SloCapacity.withinCapacity(200,50,10000)); assertFalse(SloCapacity.withinCapacity(201,50,10000));
   assertFalse(SloCapacity.withinCapacity(200,51,10000)); assertFalse(SloCapacity.withinCapacity(200,50,10001));
 }
}
