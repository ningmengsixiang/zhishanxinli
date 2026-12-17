# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-IM-03
@req-040
@req-055
@req-061
Feature: 会话内容安全与危机干预
  @sc-041 @core
  Scenario: 命中高风险自伤词展示危机干预
    Given 会话处于服务中
    When 用户发送包含自伤高风险关键词的消息
    Then 消息可正常送达或按策略拦截并提示
    And 会话内展示危机干预热线卡片与求助入口
    And 记录一条内容安全事件供人工复核

  @sc-042 @core
  Scenario: 识别站外导流联系方式
    Given 咨询师在订单会话中发送手机号或微信号
    When 消息经过内容安全策略
    Then 系统提示违规或拦截该消息
    And 记录违规事件并按策略提示用户

  @sc-043 @core
  Scenario: 平台调取会话必须审批且留痕
    Given 客服提交了订单会话调阅申请
    When 风控复核人批准且未超过有效期
    Then 客服仅可只读查看指定会话且页面带水印
    And 每次查看写入会话访问日志
    When 超过有效期
    Then 调阅权限自动失效
