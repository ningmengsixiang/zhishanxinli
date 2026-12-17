# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-03
@req-039
@req-045
@req-058
@req-061
Feature: 退款仲裁与双人复核
  @sc-066 @core
  Scenario: 小额退款初审后直接生效
    Given 订单已支付且退款金额低于双人复核阈值
    When 客服提交退款并填写责任方与原因
    Then 生成退款单并进入渠道退款
    And 订单按退款结果更新状态与流水

  @sc-067 @core
  Scenario: 大额退款需要不同复核人
    Given 退款金额达到双人复核阈值
    When 客服提交退款申请
    Then 退款单状态为「待复核」
    And 初审人不能作为复核人
    When 另一名有权限的复核人同意
    Then 退款进入渠道处理并更新资金流水

  @sc-068 @core
  Scenario: 复核人拒绝则退款不执行
    Given 退款单处于「待复核」
    When 复核人驳回并填写原因
    Then 退款单关闭且不发起渠道退款
    And 通知申请人并写审计日志

  @sc-069 @core
  Scenario: 退款结果幂等
    Given 渠道退款成功回调已到达
    When 相同回调再次到达
    Then 订单退款状态不重复变化、资金流水不重复记录
