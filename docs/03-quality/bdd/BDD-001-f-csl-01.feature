# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-CSL-01
@req-016
@req-026
@req-027
@req-037
@req-061
Feature: 咨询师认证与专业资料审核
  @sc-044 @core
  Scenario: 提交实名和职业认证
    Given 咨询师已登录且未认证
    When 咨询师填写实名信息、上传证件并选择职业类型提交
    Then 生成「审核中」认证记录
    And 未通过前不能上架商品或接收派单

  @sc-045 @core
  Scenario: 审核通过后资料展示
    Given 认证记录为「审核中」
    When 审核员审核通过
    Then 认证记录变为「已通过」
    And 咨询师个人主页展示对应资质与统计
    And 通知咨询师审核结果

  @sc-046 @core
  Scenario: 资料被驳回需填写原因并可重提
    Given 认证记录为「审核中」
    When 审核员驳回并填写原因码与说明
    Then 认证记录变为「已驳回」并展示原因
    And 咨询师可修改后重新提交，新记录关联原申请

  @sc-047 @core
  Scenario: 审核操作不可重复提交
    Given 认证记录已被审核通过
    When 另一审核员再次点击通过
    Then 系统提示状态已变化并刷新，不重复写审核日志
