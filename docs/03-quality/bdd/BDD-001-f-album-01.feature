# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-ALBUM-01
@req-028
Feature: 我的相册

  @sc-098 @core
  Scenario: 咨询师编辑相册并预览分享
    Given 咨询师已进入我的相册
    When 咨询师点击编辑、选择照片并预览
    Then 相册支持多选、删除、排序与分享
    And 预览页支持修改封面
