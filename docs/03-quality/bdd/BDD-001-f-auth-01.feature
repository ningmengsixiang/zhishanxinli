# doc_id: BDD-001
# spec_version: 1.0.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-AUTH-01
@req-002
Feature: 用户手机号验证码登录
  Background:
    Given 系统配置验证码有效期为 300 秒且每个手机号 60 秒内只能发送 1 次
    And 访客已打开登录页

  @sc-001 @core
  Scenario: 未同意协议时不能登录
    Given 访客未勾选《用户协议》和《隐私政策》
    When 访客输入手机号 13800001234 并点击获取验证码
    Then 页面提示「请先阅读并同意《用户协议》《隐私政策》」
    And 系统不发送验证码

  @sc-002 @core
  Scenario: 新手机号验证码登录后自动注册
    Given 手机号 13800001234 尚未注册
    And 访客已同意协议
    When 访客获取验证码并输入正确验证码
    Then 系统创建用户账号并完成登录
    And 返回用户端首页且展示新用户资料补充引导
    And 生成一条登录日志

  @sc-003 @core
  Scenario: 验证码错误不消耗登录态
    Given 手机号 13800001234 已发送验证码
    When 访客输入错误验证码并提交
    Then 页面提示「验证码错误，请重新输入」
    And 访客仍停留在登录页
    And 登录失败次数加 1

  @sc-004 @core
  Scenario: 连续登录失败触发限制
    Given 同一手机号连续 5 次输入错误验证码
    When 访客第 6 次提交
    Then 系统提示「操作过于频繁，请稍后再试」
    And 在限制期内不再校验验证码
