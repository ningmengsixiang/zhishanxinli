# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-CSL-03
@req-031
@req-037
@req-042
@req-048
@req-059
Feature: 咨询商品上架与平台审核
  @sc-052 @core
  Scenario: 咨询师提交商品待审核
    Given 咨询师已认证通过
    When 咨询师创建 50 分钟视频咨询商品并提交上架
    Then 商品状态变为「待审核」
    And 用户端不展示该商品

  @sc-053 @core
  Scenario: 审核通过后商品可售
    Given 商品为「待审核」
    When 审核员通过
    Then 商品状态变为「已上架」并在用户端可见
    And 记录审核日志

  @sc-054 @core
  Scenario: 平台强制下架后不可继续售卖
    Given 商品已上架
    When 运营填写原因并强制下架
    Then 商品状态变为「已下架」
    And 新订单不能选择该商品，已支付订单按订单快照继续履约
