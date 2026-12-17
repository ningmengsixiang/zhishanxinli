# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ORD-02
@req-008
@req-009
@req-056
@req-057
Feature: 咨询师确认或拒绝咨询预约
  @sc-013 @core
  Scenario: 咨询师在确认期限内确认接单
    Given 用户订单处于「待确认」且咨询师未超时
    When 咨询师点击「确认接单」
    Then 订单状态变为「待咨询」并记录待服务
    And 系统创建订单会话并通知用户
    And 订单确认超时任务被取消

  @sc-014 @core
  Scenario: 咨询师拒绝接单自动退款
    Given 用户订单处于「待确认」且已支付
    When 咨询师选择「拒绝接单」并填写原因
    Then 订单状态变为「已取消」并生成全额退款单
    And 原预约时段释放
    And 用户与咨询师均收到通知

  @sc-015 @core
  Scenario: 超过确认期限未处理自动退款
    Given 用户订单处于「待确认」且支付成功
    When 超过配置的确认期限
    Then 系统发起全额退款并取消订单
    And 原预约时段释放并通知用户
