# doc_id: BDD-001
# spec_version: 1.1.0
# status: 已冻结
# language: zh-CN
# legacy_feature: F-DSN-01
@req-001
Feature: 设计系统一致性验收
  @sc-083 @core
  Scenario: 四端 Token 与 design-tokens.json 一致
    Given design-tokens.json 为最新版本
    When 执行 Token 一致性检查
    Then SwiftUI、Android、HarmonyOS、小程序 Token 文件解析值全部一致
    And 检查结果为 0 diff

  @sc-084 @core
  Scenario: 页面不出现规范外色值
    Given 用户端首页、咨询师详情、咨询师工作台、运营后台工作台已实现
    When 执行静态扫描与页面走查
    Then 颜色、字号、圆角全部来自 Token 或图灵 --base-* 变量
    And 无规范外硬编码色值

  @sc-085 @core
  Scenario: 小程序顶部避让胶囊且安全区正确
    Given 在微信小程序真机打开首页与咨询师详情
    When 页面加载完成
    Then 品牌栏和返回按钮位于胶囊左侧安全区
    And 底部吸底操作栏不被安全区遮挡
