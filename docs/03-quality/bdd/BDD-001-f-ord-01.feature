# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ORD-01
@req-008
@req-056
@req-057
@req-058
Feature: 心理咨询预约下单与支付
  Background:
    Given 用户已登录且已进入咨询师 A 的预约页
    And 咨询师 A 的「50 分钟视频咨询」价格为 200 元
    And 该时段 2026-12-20 10:00 未被占用

  @sc-009 @core
  Scenario: 选择可用时段并成功支付
    When 用户填写咨询人信息，选择 2026-12-20 10:00 视频咨询 1 次并提交订单
    Then 生成状态为「待付款」的咨询订单
    And 系统锁定该预约时段并创建待支付超时任务
    When 用户在支付有效期内完成微信支付且支付回调成功
    Then 订单状态变为「待确认」
    And 订单记录价格、佣金比例、服务时长快照
    And 页面展示等待咨询师确认
    And 预约时段对用户端隐藏

  @sc-010 @core
  Scenario: 并发重复提交只生成一个订单
    Given 用户同时发起两次相同服务与时间的提交
    When 两个请求到达服务端
    Then 只生成一个订单，另一个返回「请求重复，请勿重复提交」
    And 该预约时段只被占用一次

  @sc-011 @core
  Scenario: 支付超时自动关闭订单并释放时段
    Given 用户已创建待付款订单但未支付
    When 超过支付有效时间
    Then 订单状态变为「已取消」
    And 预约时段恢复可约
    And 不产生资金流水

  @sc-012 @core
  Scenario: 支付回调重复到达保持幂等
    Given 订单已支付成功
    When 第三方支付回调重复到达
    Then 订单仍为「待确认」
    And 不重复记录支付流水
    And 返回成功应答避免渠道重试
