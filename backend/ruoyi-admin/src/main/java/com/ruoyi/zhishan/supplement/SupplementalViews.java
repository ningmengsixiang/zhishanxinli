package com.ruoyi.zhishan.supplement;
import java.util.*;
public final class SupplementalViews {
  public static Map<String,Object> home(boolean ok){ if(!ok) return Map.of("error","加载失败占位","retry",true); return Map.of("categories",List.of("恋爱情感","婚姻家庭","情绪压力","人际关系","个人成长"),"services",List.of("心理咨询","情绪自测","倾诉热线","心理百科"),"banner",true); }
  public static Map<String,Object> themeCard(){ return Map.of("tags",List.of("情感创伤"),"title","情绪疗愈","priceCent",20000,"route","/booking"); }
  public static List<String> encyclopedia(){ return List.of("文章","视频","课程","冥想"); }
  public static List<String> userCenterEntries(){ return List.of("咨询订单","倾诉订单","测评订单","我的红包","我的课程"); }
  public static List<String> couponStates(){ return List.of("可用","已使用","已过期"); }
  public static boolean listenEntryVisible(boolean listenSwitch){ return listenSwitch; }
  public static List<String> scheduleGroups(){ return List.of("上午","下午","晚上"); }
  public static List<String> orderTabs(){ return List.of("全部","待付款","待咨询","待评价","已完成"); }
  public static List<String> subTabs(){ return List.of("待预约","待确认","待服务"); }
  public static List<String> progressSteps(){ return List.of("已下单","已付款","已确认","待咨询","待评价"); }
  public static List<String> messageKinds(){ return List.of("私聊","订单会话","系统通知"); }
  public static List<String> counselorProfileFields(){ return List.of("头像","粉丝数","浏览量","个人主页","服务时长","专业受训","督导时长","个人体验","身份认证","我的相册","联系客服","意见反馈","关于我们"); }
  public static List<String> albumActions(){ return List.of("多选","删除","排序","分享","修改封面"); }
  public static Map<String,Object> feedbackResult(){ return Map.of("stored",true,"about",List.of("品牌介绍","客服电话","工作日","版本号")); }
  public static List<String> adminWorkbench(){ return List.of("数据概览","待办中心","SLA置顶标红"); }
  public static boolean visitorVisible(boolean hasRelationship){ return hasRelationship; }
  public static boolean pushEnabled(boolean switchOn){ return switchOn; }
}
