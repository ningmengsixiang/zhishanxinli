# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-ADM-01
@req-034
@req-044
@req-046
@req-061
Feature: 运营管理端登录与权限控制
  @sc-058 @core
  Scenario: 管理员使用账号密码和验证码登录
    Given 管理员账号启用且验证码正确
    When 管理员提交登录
    Then 登录成功并进入工作台
    And 记录登录日志

  @sc-059 @core
  Scenario: 连续 5 次密码错误锁定账号
    Given 同一账号连续 5 次输入错误密码
    When 发起第 6 次登录
    Then 提示账号已锁定 15 分钟
    And 正确密码在锁定期内也不能登录

  @sc-060 @core
  Scenario: 无权限菜单不可见且接口拒绝
    Given 客服角色没有「系统配置」权限
    When 客服访问配置页面或直接调用配置发布接口
    Then 菜单不展示配置入口
    And 服务端返回 403 且不泄露配置内容

  @sc-061 @core
  Scenario: 直接改数据接口不存在
    Given 运营人员打开订单详情
    When 查找修改订单金额或钱包余额的入口
    Then 页面只提供业务动作按钮（退款、取消、处置等）
    And 服务端不存在直接改表接口
