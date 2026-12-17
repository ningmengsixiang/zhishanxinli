# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-LIS-01
@req-011
@req-054
@req-056
@req-057
Feature: 在线倾听派单
  Background:
    Given 用户已登录且倾诉师 A 在线、B 忙碌
    And 倾诉服务包为 25 分钟 / 50 元

  @sc-026 @core
  Scenario: 用户发起倾诉成功进入派单
    When 用户选择倾诉师 A 的服务包与倾诉方式并提交
    Then 生成倾诉订单（支付后为「待服务」或按配置直接待服务）
    And 系统按匹配规则向在线倾听师派单

  @sc-027 @core
  Scenario: 倾诉师接单成功创建订单会话
    Given 派单记录为「等待接单」
    When 倾听师在超时前点击接单
    Then 派单记录变为「接单成功」
    And 订单进入「服务中」并开始计时
    And 创建订单会话并通知用户

  @sc-028 @core
  Scenario: 超时未接单进入接单失败
    Given 派单记录为「等待接单」
    When 超过派单超时时间无人接单
    Then 派单记录变为「接单失败：超时接单」
    And 按配置发起退款或提示用户重新发起
    And 不再向该订单派单
