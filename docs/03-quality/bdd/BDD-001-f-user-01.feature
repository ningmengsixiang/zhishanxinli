# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-USER-01
@req-004
@req-005
@req-006
Feature: 用户浏览和筛选咨询师
  Background:
    Given 咨询师 A 支持视频与图文，价格 200 元 50 分钟，擅长「情绪压力」
    And 咨询师 B 不支持「情绪压力」且当前不可预约

  @sc-007 @core
  Scenario: 按问题分类与咨询方式筛选
    Given 用户已登录
    When 用户选择「情绪压力」分类并勾选「视频」筛选
    Then 列表只展示同时满足分类与方式的咨询师
    And 咨询师 A 出现在结果中，咨询师 B 不出现

  @sc-008 @core
  Scenario: 不可预约咨询师展示不可约状态
    Given 咨询师 B 在列表中
    When 用户查看咨询师 B 的可约时间
    Then 页面提示「暂无可约时间」并置灰「立即预约咨询」
    And 用户仍可通过「先聊聊」发起售前私聊
