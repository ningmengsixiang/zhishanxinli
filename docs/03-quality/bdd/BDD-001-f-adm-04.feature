# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-04
@req-040
@req-045
@req-046
Feature: 投诉工单与会话调阅
  @sc-070 @core
  Scenario: 用户提交投诉生成工单
    Given 用户已登录且存在已完成订单
    When 用户选择投诉原因、填写描述并提交
    Then 生成投诉工单并进入待处理
    And 用户可查看处理进度

  @sc-071 @core
  Scenario: 调阅会话需审批、限时、水印、留痕
    Given 客服因工单需要申请调阅订单会话
    When 填写原因与调阅范围并提交
    Then 调阅申请进入待审批，客服暂时不可查看
    When 风控审批通过
    Then 客服可在有效期内只读查看指定消息，页面带水印
    And 每次查看和导出（若允许）写入访问日志
    When 有效期结束
    Then 访问入口关闭，需重新申请

  @sc-072 @core
  Scenario: 调阅查看不提供下载与编辑
    Given 客服处于获批调阅页面
    Then 页面无消息编辑、撤回、删除与下载入口
    And 复制内容被禁止或水印可追踪
