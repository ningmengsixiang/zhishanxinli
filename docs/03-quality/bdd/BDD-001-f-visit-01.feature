# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-VISIT-01
@req-022
Feature: 来访管理

  @sc-095 @core
  Scenario: 咨询师仅可查看有服务关系的来访者
    Given 咨询师有两位来访者，其中一位无任何服务关系
    When 咨询师进入来访管理
    Then 列表仅展示与其有服务关系的来访者
    And 可按履约进度、距上一次服务与快捷标签筛选
    And 卡片展示昵称、总订单数与业务类型标签
