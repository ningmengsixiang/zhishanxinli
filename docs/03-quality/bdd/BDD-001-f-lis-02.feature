# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-LIS-02
@req-011
@req-052
@req-054
@req-059
Feature: 在线倾听服务结束与评价
  @sc-029 @core
  Scenario: 倾听服务时长用尽自动结束
    Given 倾诉订单处于「服务中」且剩余时长 0 分钟
    When 计时归零且未加时
    Then 订单转为「待评价」且会话只读
    And 用户可对倾听师进行评价

  @sc-030 @core
  Scenario: 用户结束服务后进入待评价
    Given 倾诉订单处于「服务中」
    When 用户点击「结束服务」并确认
    Then 订单转为「待评价」
    And 倾听师端收到结束通知
