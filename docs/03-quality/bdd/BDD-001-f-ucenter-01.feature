# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-UCENTER-01
@req-015
Feature: 用户「我的」

  @sc-090 @core
  Scenario: 用户从「我的」进入订单、红包与课程入口
    Given 用户已登录
    When 用户打开「我的」页面
    Then 展示头像、昵称及咨询 / 倾诉 / 测评订单快捷入口
    And 「我的红包」按可用、已使用、已过期分类展示
    And 「我的课程」展示已购课程列表与继续学习入口
