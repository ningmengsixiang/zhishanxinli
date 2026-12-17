# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-CWB-01
@req-017
Feature: 咨询师工作台

  @sc-091 @core
  Scenario: 咨询师查看工作台数据并关闭接单开关
    Given 咨询师已登录且工作状态开关为开启
    When 咨询师在工作台关闭「倾听」分开关并保存
    Then 工作台不再展示倾听订单入口，不再接收倾听派单
    And 展示咨询数据指标、今日预计收益与待办快捷入口
