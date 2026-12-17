# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ASM-01
@req-012
Feature: 在线测评购买与答题
  @sc-031 @core
  Scenario: 测评支付后生成待完成订单
    Given 用户已登录并打开某测评详情
    When 用户支付测评费用
    Then 生成状态为「未完成」的测评订单
    And 用户进入答题页

  @sc-032 @core
  Scenario: 答题自动保存并在刷新后恢复
    Given 用户已作答 20 题并退出答题页
    When 用户重新进入该测评答题页
    Then 系统恢复到第 21 题且前 20 题答案保留

  @sc-033 @core
  Scenario: 提交后生成报告并展示免责声明
    Given 用户完成全部题目
    When 用户提交测评
    Then 测评订单状态变为「已完成」
    And 生成测评报告与解读
    And 结果页展示「不替代专业医疗诊断」与求助入口
