# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-07
@req-043
@req-046
@req-047
Feature: 数据看板与导出
  @sc-081 @core
  Scenario: 看板按权限展示指标
    Given 财务角色仅被授予财务看板权限
    When 打开数据看板
    Then 只展示财务相关指标卡片与图表
    And 不返回无权限的咨询师明细字段

  @sc-082 @core
  Scenario: 导出需填写原因并打水印
    Given 管理员在看板页面
    When 点击导出并填写原因确认
    Then 生成带管理员姓名与时间的导出文件
    And 写入导出审计日志
