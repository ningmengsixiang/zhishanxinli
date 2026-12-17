# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-HOME-01
@req-003
Feature: 首页与运营位

  @sc-086 @core
  Scenario: 首页加载后台配置的运营位与内容
    Given 后台已配置 banner、四大服务入口与首页推荐内容
    And 用户网络正常
    When 用户打开用户端首页
    Then 首页展示品牌区、5 个问题分类入口与四大服务入口
    And 展示后台配置的 banner、咨询指南与推荐内容
    And 点击问题分类进入对应咨询内容列表

  @sc-087 @core
  Scenario: 首页内容加载失败展示占位与重试
    Given 用户打开首页时接口请求失败
    When 首页数据加载失败
    Then 页面展示加载失败占位与「重试」入口
    And 点击重试后重新发起请求
