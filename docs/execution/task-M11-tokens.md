---
project_id: zhishanxinli-v2
doc_id: TASK-M11-TOKENS
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK058 任务卡：四端 Token 同步（design-tokens.json ↔ SwiftUI/Android/HarmonyOS/MiniProgram/WebCSS）
---

# 任务卡 M11-TK058 · 四端 Token 同步

- 关联：任务登记册 TK-058（T-91-02）；NFR-027 / TC-227；PDD §2；DCF-031；EVD-175；spec_version 1.1.0
- 事实源：`智善心理在线_设计系统与UI_Kit规范/tokens_and_code/design-tokens.json` 为唯一 Token 来源

## 范围

- 新增 `scripts/verify-tokens.py`：读取 color（brand/bg/text/border/semantic/bento 共 32 项）、spacing（6）、radius（5），逐项比对 SwiftUI `ZhishanUIKit.swift`、Android `ZhishanTheme.kt`、HarmonyOS `ZhishanTokens.ets`、MiniProgram `zhishan-tokens.wxss`，并校验 Web CSS `frontend/apps/base-web/src/styles/zhishan-tokens.css` 颜色（3 位 hex 归一化）；小程序 1pt=2rpx，`radius.pill` 允许 9999rpx；支持 `--json`
- 四端补齐缺失 Token：SwiftUI 增 `ZSRadius.pill=9999` + 8 个 `zsBento*`；Android 增 `cardBg` + `XsShape=4dp`/`SmallShape=8dp`/`CardShape=12dp`/`LargeCardShape=16dp`/`PillShape`；HarmonyOS 增 `CARD_BG` + 8 个 `BENTO_*`；MiniProgram 增 `--zs-bg-card` + `--zs-space-xxl: 48rpx`
- 验收：`python3 scripts/verify-tokens.py` 输出 `TOKEN_CONSISTENCY_PASS: diff=0` 覆盖 5 平台

## 非目标

- 不修改 `design-tokens.json` 既有结构（仅 color/spacing/radius，不新增 typography）；不改业务页面样式语义；不改冻结文档

## 交付物

`scripts/verify-tokens.py`、四端 Token 文件更新、EVD-175、DCF-031。

## 验收命令

```bash
python3 scripts/verify-tokens.py
python3 scripts/verify-tokens.py --json
```

## 结果

- EVD-175：`TOKEN_CONSISTENCY_PASS: diff=0 platforms=SwiftUI,Android,HarmonyOS,MiniProgram,WebCSS`；JSON `result=pass / diff=0 / problems=[]`
- TK-058 → 已完成；下一步 TK-059 运营后台品牌主题与 ui-kit 适配
