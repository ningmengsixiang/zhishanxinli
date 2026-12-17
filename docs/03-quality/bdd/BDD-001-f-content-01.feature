# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# source: PRD 缺口补全（2026-12-17），原 03_BDD V1.0 无对应场景
# legacy_feature: F-CONTENT-01
@req-013
Feature: 心理百科

  @sc-089 @core
  Scenario: 用户浏览心理百科内容并继续冥想练习
    Given 用户已进入心理百科
    When 用户按分类查看文章、视频、课程与冥想内容
    Then 内容列表支持分类与分页
    And 进入冥想详情后可按播放器暂停或继续练习
