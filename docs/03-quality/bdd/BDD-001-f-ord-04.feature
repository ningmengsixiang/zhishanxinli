# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ORD-04
@req-009
@req-057
@req-058
Feature: 用户取消预约与退款
  @sc-021 @core
  Scenario: 距预约开始超过 24 小时可自助取消
    Given 订单处于「待咨询」且距预约开始时间超过 24 小时
    When 用户确认取消订单并选择原因
    Then 订单取消并释放预约时段
    And 系统按支付金额发起全额退款
    And 会话与订单转为只读状态

  @sc-022 @core
  Scenario: 距预约开始不足 24 小时需协商
    Given 订单处于「待咨询」且距预约开始不足 24 小时
    When 用户点击取消预约
    Then 页面提示需先与咨询师协商，并展示联系客服入口
    And 系统不直接取消订单
