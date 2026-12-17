# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-ADM-WB-01
@req-035
Feature: 运营工作台与待办

  @sc-100 @core
  Scenario: 运营人员查看看板概览与待办中心
    Given 运营人员已登录且有待审核认证待办
    When 运营人员打开运营工作台
    Then 展示其角色可见的数据概览指标卡片
    And 待办中心聚合展示业务类型、对象、提交时间与剩余处理时限
    And 接近或超过 SLA 的待办置顶并标红
