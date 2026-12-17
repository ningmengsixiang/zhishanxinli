# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-CSL-04
@req-029
@req-041
@req-058
Feature: 咨询师钱包结算与提现
  @sc-055 @core
  Scenario: 订单完成后生成结算流水
    Given 咨询订单状态变为「已完成」且未退款
    When 结算任务执行
    Then 按订单快照佣金比例计算咨询师收入并记入钱包流水
    And 钱包余额与流水一致

  @sc-056 @core
  Scenario: 提现申请冻结余额
    Given 咨询师可提现余额 500 元
    When 咨询师申请提现 200 元并填写银行卡
    Then 生成「待审核」提现单
    And 可提现余额减少 200 元并记录冻结

  @sc-057 @core
  Scenario: 银行卡信息不完整时不能提现
    Given 咨询师未绑定有效银行卡
    When 咨询师点击提现
    Then 页面引导先绑定银行卡
    And 不生成提现单
