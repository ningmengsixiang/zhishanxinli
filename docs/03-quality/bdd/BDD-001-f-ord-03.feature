# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ORD-03
@req-010
@req-021
@req-052
@req-053
Feature: 在线咨询计时与加时
  @sc-016 @core
  Scenario: 到达预约时间自动开始服务计时
    Given 订单状态为「待咨询」且预约开始时间为 2026-12-20 10:00，服务时长 50 分钟
    When 服务端时钟到达 2026-12-20 10:00
    Then 订单进入服务中，用户端与咨询师端显示剩余 50 分钟
    And 会话变为可发送消息状态

  @sc-017 @core
  Scenario: 剩余 5 分钟提示与时长用尽自动结束
    Given 服务已进行 45 分钟
    When 服务端计时到达剩余 5 分钟
    Then 双方会话内收到「剩余 5 分钟」系统提示
    When 服务时长归零且没有已生效的加时
    Then 系统自动结束服务并把订单转为「待评价」
    And 会话转为只读，不再接受新消息

  @sc-018 @core
  Scenario: 对方同意加时后顺延时长
    Given 服务剩余 10 分钟，用户在会话中发起 15 分钟加时申请
    When 咨询师在加时有效期内同意
    Then 生成加时费用记录并展示支付或扣款结果（按配置）
    And 会话剩余时长增加 15 分钟
    And 双方收到加时成功系统提示

  @sc-019 @core
  Scenario: 对方拒绝或超时则不加时
    Given 用户发起 15 分钟加时申请
    When 咨询师拒绝或超过响应时限未响应
    Then 加时申请变为已拒绝或已超时
    And 服务时长不增加，按原剩余时长继续计时
    And 不产生加时费用

  @sc-020 @core
  Scenario: 咨询师结束服务后转待评价
    Given 服务进行中且咨询师已填写咨询记录
    When 咨询师点击「结束咨询」
    Then 订单状态变为「待评价」
    And 会话立即只读
    And 用户在订单详情可进入评价页
