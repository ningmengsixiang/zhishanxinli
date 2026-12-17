# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-IM-02
@req-051
@req-060
Feature: 订单会话内语音和视频通话
  @sc-038 @core
  Scenario: 服务时段内发起视频通话并接通
    Given 订单会话处于服务中且双方在线
    When 用户发起视频通话且咨询师接听
    Then 双方进入视频通话页并开始通话计时
    And 通话记录写入会话
    When 双方挂断
    Then 通话时长计入订单服务时长且不超过剩余时长

  @sc-039 @core
  Scenario: 对方拒绝或未接听不产生计费
    Given 用户在服务时段内发起语音通话
    When 咨询师拒绝或在 60 秒内未接听
    Then 主叫方看到「对方已拒绝」或「对方无应答」
    And 会话生成未接通通话记录且不计入计费时长

  @sc-040 @core
  Scenario: 服务时段外不能发起通话
    Given 订单会话未到预约时间或已只读
    When 用户查看输入区
    Then 语音和视频入口置灰并提示原因
    And 服务端拒绝发起通话请求
