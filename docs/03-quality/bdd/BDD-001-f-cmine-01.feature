# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-CMINE-01
@req-025
Feature: 咨询师「我的」

  @sc-097 @core
  Scenario: 咨询师在「我的」查看专业资料与数据卡
    Given 咨询师已登录
    When 咨询师打开「我的」页面
    Then 展示头像、粉丝数、浏览量与「个人主页」入口
    And 展示服务时长、专业受训、督导时长、个人体验数据卡
    And 展示身份认证、我的相册、联系客服、意见反馈与关于我们入口
