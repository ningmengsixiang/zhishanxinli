# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-CORDER-01
@req-019
@req-020
Feature: 咨询师订单管理

  @sc-093 @core
  Scenario: 咨询师按状态查看咨询订单列表
    Given 咨询师存在待付款、待咨询与待评价订单
    When 咨询师打开订单管理并切换到「待咨询」tab
    Then 页面提供待预约、待确认、待服务二级 tab 并显示数量
    And 每条订单展示订单号、状态、用户昵称、咨询方式与金额

  @sc-094 @core
  Scenario: 咨询师查看订单详情并进入在线会话
    Given 咨询师存在已确认的待咨询订单
    When 咨询师打开该订单详情
    Then 展示五步进度条与当前步骤高亮
    And 展示预约信息、用户信息、次数卡与订单操作
    And 已到预约时间时展示「进入在线会话」入口
