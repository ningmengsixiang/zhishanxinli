# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-06
@req-042
@req-045
@req-061
Feature: 配置草稿、发布与回滚
  @sc-077 @core
  Scenario: 修改支付超时配置只对新订单生效
    Given 当前支付超时为 15 分钟
    When 管理员将支付超时改为 20 分钟并发布
    Then 新创建订单使用 20 分钟超时
    And 已创建订单仍按 15 分钟计

  @sc-078 @core
  Scenario: 配置发布需要复核时才生效
    Given 修改的是涉及资金或留存的配置
    When 管理员提交发布
    Then 配置进入待复核，线上值不变
    When 另一名复核人通过
    Then 新配置对新请求生效并生成版本记录

  @sc-079 @core
  Scenario: 回滚生成新版本而非删除历史
    Given 配置存在 V1、V2 两个版本
    When 管理员回滚到 V1
    Then 系统以 V1 内容生成 V3 并生效
    And V1、V2、V3 版本记录均保留

  @sc-080 @core
  Scenario: 草稿保存不生效
    Given 管理员修改配置并保存草稿
    When 用户发起新订单
    Then 订单仍使用已发布配置，不使用草稿值
