# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-THEME-01
@req-007
Feature: 选择服务主题

  @sc-088 @core
  Scenario: 选择服务主题进入预约并查看服务详情
    Given 用户已进入咨询师详情并查看服务主题列表
    When 用户选择任一服务主题点击「去预约」
    Then 页面进入该服务主题的预约咨询页
    And 服务主题卡片展示标签、标题 / 描述与价格
