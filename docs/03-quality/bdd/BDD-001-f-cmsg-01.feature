# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-CMSG-01
@req-023
Feature: 咨询师消息

  @sc-096 @core
  Scenario: 咨询师查看订单会话消息并开关新消息提醒
    Given 咨询师有进行中的订单会话
    When 咨询师打开消息页并关闭新消息提醒
    Then 展示私聊、订单会话与系统通知
    And 关闭提醒后不再收到该通知的推送
