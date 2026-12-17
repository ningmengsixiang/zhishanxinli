# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-CSL-02
@req-024
@req-032
@req-057
Feature: 咨询师可约时间与特殊约定
  @sc-048 @core
  Scenario: 批量添加不重叠的可约时间段
    Given 咨询师选择日期 2026-12-21 并选择 09:00-10:00、10:00-11:00
    When 提交批量添加
    Then 两个可约时段保存成功并在用户端可选
    And 时间设置按日期展示

  @sc-049 @core
  Scenario: 重叠时间段被拒绝
    Given 咨询师已有 2026-12-21 09:00-10:00
    When 再次添加 09:30-10:30
    Then 系统提示时间重叠并拒绝保存
    And 原有可约时间不变

  @sc-050 @core
  Scenario: 已被预约的时段不可重复售卖
    Given 某可约时段已被用户订单占用
    When 另一个用户尝试选择该时段
    Then 该时段置灰不可选

  @sc-051 @core
  Scenario: 特殊约定在预约环节生效
    Given 咨询师配置了「家庭咨询需预约 2 节以上」
    When 用户只选择 1 节预约该服务
    Then 页面提示该约定并阻止提交
    And 选择 2 节后可以提交订单
