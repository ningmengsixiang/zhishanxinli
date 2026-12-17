# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-FEEDBACK-01
@req-033
Feature: 意见反馈与关于我们

  @sc-099 @core
  Scenario: 用户提交意见反馈并查看关于我们
    Given 用户已打开意见反馈页
    When 用户填写反馈内容并提交
    Then 系统存储反馈记录并提示提交成功
    And 「关于我们」展示品牌介绍、客服电话、工作日与版本号
