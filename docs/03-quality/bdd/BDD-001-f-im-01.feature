# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-IM-01
@req-014
@req-049
@req-050
@req-060
Feature: 订单会话消息收发与撤回
  @sc-034 @core
  Scenario: 服务时段内双方发送文本消息
    Given 订单会话处于服务中
    When 用户发送文本消息「你好」
    Then 消息按服务端序号持久化并推送给咨询师
    And 用户消息状态从发送中变为已送达

  @sc-035 @core
  Scenario: 2 分钟内撤回消息
    Given 用户发送了一条文本消息且未超过 2 分钟
    When 用户点击撤回
    Then 原消息内容对其他成员不可见
    And 会话内展示「对方撤回了一条消息」
    And 审计记录保留撤回事件

  @sc-036 @core
  Scenario: 超过 2 分钟不可撤回
    Given 消息发送已超过 2 分钟
    When 用户长按该消息
    Then 页面不提供撤回操作
    And 服务端拒绝撤回请求

  @sc-037 @core
  Scenario: 会话只读后拒绝新消息
    Given 订单会话已因服务结束或退款转为只读
    When 客户端尝试发送消息
    Then 服务端返回会话只读错误
    And 客户端展示「会话已结束，仅可查看」
