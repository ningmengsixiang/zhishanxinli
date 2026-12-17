# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-SCHEDULE-01
@req-018
Feature: 咨询师日程

  @sc-092 @core
  Scenario: 咨询师按月历查看当日日程
    Given 咨询师已有待咨询服务，预约时间为 2026-12-20 10:00
    When 咨询师打开日程并选中该日期
    Then 当日日程按上午 / 下午 / 晚上分组展示
    And 卡片展示时间段、咨询主题、来访者昵称与咨询方式
    And 点击日程进入对应订单详情
