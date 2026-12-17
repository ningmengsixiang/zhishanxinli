package com.ruoyi.zhishan.supplement;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
class SupplementalViewsTest {
  @Test void tc086_homeLoadsConfiguredPositions() { var h=SupplementalViews.home(true); assertEquals(5,((List<?>)h.get("categories")).size()); assertEquals(4,((List<?>)h.get("services")).size()); assertEquals(true,h.get("banner")); }
  @Test void tc087_homeFailureShowsPlaceholderAndRetry() { var h=SupplementalViews.home(false); assertEquals(true,h.get("retry")); assertTrue(((String)h.get("error")).contains("加载失败")); }
  @Test void tc088_themeCardHasFieldsAndRouteToBooking() { var t=SupplementalViews.themeCard(); assertTrue(t.containsKey("tags")); assertTrue(t.containsKey("title")); assertTrue(t.containsKey("priceCent")); assertEquals("/booking",t.get("route")); }
  @Test void tc089_encyclopediaHasFourKinds() { assertEquals(Set.of("文章","视频","课程","冥想"),new HashSet<>(SupplementalViews.encyclopedia())); }
  @Test void tc090_userCenterHasOrderEntriesCouponsAndCourses() { assertTrue(SupplementalViews.userCenterEntries().containsAll(List.of("咨询订单","倾诉订单","测评订单","我的红包","我的课程"))); assertEquals(3,SupplementalViews.couponStates().size()); }
  @Test void tc091_workbenchListenSwitchHidesEntry() { assertTrue(SupplementalViews.listenEntryVisible(true)); assertFalse(SupplementalViews.listenEntryVisible(false)); }
  @Test void tc092_scheduleGroupsAndDayView() { assertEquals(List.of("上午","下午","晚上"),SupplementalViews.scheduleGroups()); }
  @Test void tc093_counselorOrderTabsAndSubtabs() { assertTrue(SupplementalViews.orderTabs().containsAll(List.of("待付款","待咨询","待评价","已完成"))); assertEquals(3,SupplementalViews.subTabs().size()); }
  @Test void tc094_orderProgressHasFiveSteps() { assertEquals(5,SupplementalViews.progressSteps().size()); assertEquals("已下单",SupplementalViews.progressSteps().get(0)); assertEquals("待评价",SupplementalViews.progressSteps().get(4)); }
  @Test void tc095_visitorOnlyWithRelationship() { assertTrue(SupplementalViews.visitorVisible(true)); assertFalse(SupplementalViews.visitorVisible(false)); }
  @Test void tc096_messageKindsAndSwitch() { assertEquals(3,SupplementalViews.messageKinds().size()); assertFalse(SupplementalViews.pushEnabled(false)); }
  @Test void tc097_counselorProfileDataCardsAndEntries() { assertTrue(SupplementalViews.counselorProfileFields().containsAll(List.of("服务时长","专业受训","督导时长","个人体验","我的相册","意见反馈"))); }
  @Test void tc098_albumActions() { assertTrue(SupplementalViews.albumActions().containsAll(List.of("多选","删除","排序","分享","修改封面"))); }
  @Test void tc099_feedbackStoredAndAboutFields() { var f=SupplementalViews.feedbackResult(); assertEquals(true,f.get("stored")); assertEquals(4,((List<?>)f.get("about")).size()); }
  @Test void tc100_adminWorkbenchOverviewTodoAndSLA() { assertTrue(SupplementalViews.adminWorkbench().containsAll(List.of("数据概览","待办中心","SLA置顶标红"))); }
}
