# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ORD-05
@req-010
@req-030
@req-059
Feature: 服务评价与咨询师回复
  @sc-023 @core
  Scenario: 用户提交星级、标签和文字评价
    Given 订单状态为「待评价」
    When 用户完成星级、满意度标签与文字评价并提交
    Then 订单状态变为「已完成」
    And 评价记录保存，订单进入结算
    And 咨询师收到评价通知

  @sc-024 @core
  Scenario: 同一订单不能重复评价
    Given 用户已评价过该订单
    When 用户再次提交评价
    Then 系统提示「该订单已评价」且不新增评价记录

  @sc-025 @core
  Scenario: 咨询师可回复一次评价
    Given 存在用户评价且咨询师未回复
    When 咨询师提交不超过 500 字的回复
    Then 评价下展示咨询师回复
    And 咨询师再次回复入口不再可用
