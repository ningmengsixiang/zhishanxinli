# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-02
@req-036
@req-037
@req-038
@req-045
@req-061
Feature: 运营审核与账号处置
  @sc-062 @core
  Scenario: 审核同时只允许一个审核员处理
    Given 认证记录为「审核中」
    When 审核员 A 打开详情并提交通过
    Then 记录状态变为「已通过」并生成审计日志
    When 审核员 B 再次提交通过
    Then 系统提示记录状态已变化，不重复处理

  @sc-063 @core
  Scenario: 驳回必须填写原因
    Given 审核员打开一条待审核认证
    When 审核员点击驳回但未选择原因码
    Then 提交被阻止并提示必须填写原因
    And 记录保持「审核中」

  @sc-064 @core
  Scenario: 冻结用户账号需原因并写审计
    Given 用户账号正常
    When 运营选择冻结账号并填写原因
    Then 用户账号变为冻结状态且不能登录
    And 记录操作人、原因、前后状态与 traceId

  @sc-065 @core
  Scenario: 限制咨询师接单不影响进行中订单
    Given 咨询师有服务中订单
    When 运营对咨询师执行「限制接单」
    Then 咨询师不能再接收新订单或派单
    And 进行中的订单仍可继续履约与结算
