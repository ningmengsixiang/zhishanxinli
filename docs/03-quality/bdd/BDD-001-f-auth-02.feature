# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-AUTH-02
@req-002
Feature: 账号注销与数据留存
  @sc-005 @core
  Scenario: 账号存在未完成订单时禁止注销
    Given 用户存在待付款或服务中的订单
    When 用户提交账号注销申请
    Then 系统提示「存在未完成订单，暂不能注销」
    And 账号保持正常状态

  @sc-006 @core
  Scenario: 注销成功后按法规处理数据
    Given 用户无未完成订单且已通过注销二次确认
    When 注销申请生效
    Then 用户无法再次登录且会话失效
    And 手机号与可删除个人资料被匿名化，交易与 IM 记录按法定期限留存
    And 写入注销操作日志
