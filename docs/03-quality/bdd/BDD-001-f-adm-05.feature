# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-05
@req-029
@req-041
@req-045
@req-046
Feature: 提现审核与对账
  @sc-073 @core
  Scenario: 小额提现审核通过后打款
    Given 提现单金额低于复核阈值且余额冻结充足
    When 财务审核通过
    Then 提现单进入打款并更新为「已打款」
    And 钱包可提现余额与已提现累计一致

  @sc-074 @core
  Scenario: 大额提现需要双人复核
    Given 提现单金额达到复核阈值
    When 财务初审通过
    Then 提现单为「待复核」
    And 初审人不能复核
    When 复核人通过
    Then 进入打款流程

  @sc-075 @core
  Scenario: 提现被驳回解冻余额
    Given 提现单为「待审核」
    When 审核员驳回并填写原因
    Then 提现单变为「已驳回」
    And 冻结金额解冻回可提现余额

  @sc-076 @core
  Scenario: 对账差异进入差异清单
    Given 平台余额与渠道对账数据存在 1 笔差异
    When 对账任务执行
    Then 生成差异记录并展示在差异清单
    And 允许受控导出并记录导出审计
