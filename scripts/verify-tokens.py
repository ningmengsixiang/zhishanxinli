#!/usr/bin/env python3
"""TK-058 / NFR-027：design-tokens.json 与四端 Token 逐项一致性校验（0 diff）。

校验范围：color（含 bento）、spacing、radius。
小程序按 1pt = 2rpx 换算；按 PDD 2.3，radius.pill 允许 9999rpx 表意胶囊。
用法：python3 scripts/verify-tokens.py [--json]
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOKENS_DIR = ROOT / "智善心理在线_设计系统与UI_Kit规范" / "tokens_and_code"
SOURCE = TOKENS_DIR / "design-tokens.json"


def camel(k: str) -> str:
    return k


def load_source():
    data = json.loads(SOURCE.read_text(encoding="utf-8"))
    colors, spaces, radii = [], [], []
    for fam, items in data["color"].items():
        for key, node in items.items():
            colors.append((f"{fam}.{key}", node["$value"].upper()))
    for key, node in data["spacing"].items():
        spaces.append((key, float(str(node["$value"]).replace("pt", ""))))
    for key, node in data["radius"].items():
        radii.append((key, float(str(node["$value"]).replace("pt", ""))))
    return colors, spaces, radii


def detect_platform_issues():
    colors, spaces, radii = load_source()
    problems: list[str] = []

    # ---------- iOS UIKit ----------
    swift = (TOKENS_DIR / "iOSUIKit" / "Sources" / "ZhishanUIKit" / "ZSTokens.swift").read_text(encoding="utf-8")
    swift_colors = {}
    for m in re.finditer(r"static let (zs\w+)\s*=\s*UIColor\(zsHex:\s*0x([0-9A-Fa-f]{6})\)", swift):
        swift_colors[m.group(1)] = "#" + m.group(2).upper()
    swift_color_map = {
        "brand.primary": "zsPrimary", "brand.primaryPressed": "zsPrimaryPressed",
        "brand.primaryDeep": "zsPrimaryDeep", "brand.primarySoft": "zsPrimarySoft",
        "brand.gold": "zsGold", "brand.tintBg": "zsTintBg", "brand.tintBorder": "zsTintBorder",
        "bg.brandGradientStart": "zsGradientStart", "bg.brandGradientMid": "zsGradientMid",
        "bg.page": "zsPageBg", "bg.pageMuted": "zsPageMutedBg", "bg.card": "zsPageBg",
        "bg.input": "zsInputBg", "bg.darkAction": "zsDarkAction",
        "bg.counselorData": "zsCounselorData", "bg.counselorEarnings": "zsCounselorEarnings",
        "text.primary": "zsTextPrimary", "text.body": "zsTextBody",
        "text.secondary": "zsTextSecondary", "text.tertiary": "zsTextTertiary",
        "border.divider": "zsDivider", "border.card": "zsBorderCard",
        "semantic.priceRed": "zsPriceRed", "semantic.success": "zsSuccess",
        "semantic.info": "zsInfo", "semantic.warning": "zsWarning", "semantic.workOnline": "zsWorkOnline",
        "bento.consultStart": "zsBentoConsultStart", "bento.consultEnd": "zsBentoConsultEnd",
        "bento.testStart": "zsBentoTestStart", "bento.testEnd": "zsBentoTestEnd",
        "bento.hotlineStart": "zsBentoHotlineStart", "bento.hotlineEnd": "zsBentoHotlineEnd",
        "bento.wikiStart": "zsBentoWikiStart", "bento.wikiEnd": "zsBentoWikiEnd",
    }
    for key, expected in colors:
        var = swift_color_map[key]
        got = swift_colors.get(var)
        if got != expected:
            problems.append(f"iOS-UIKit color {key}: expected {expected}, got {got} ({var})")
    swift_spaces = {m.group(1): float(m.group(2)) for m in re.finditer(r"public static let (\w+): CGFloat\s*=\s*([0-9.]+)", swift)}
    for key, val in spaces:
        if swift_spaces.get(key) != val:
            problems.append(f"iOS-UIKit spacing.{key}: expected {val}, got {swift_spaces.get(key)}")
    swift_radii = {}
    # radius enum region only
    rb = re.search(r"public enum ZSRadius \{(.*?)\}", swift, re.S)
    if rb:
        for m in re.finditer(r"public static let (\w+): CGFloat\s*=\s*([0-9.]+)", rb.group(1)):
            swift_radii[m.group(1)] = float(m.group(2))
    for key, val in radii:
        if swift_radii.get(key) != val:
            problems.append(f"iOS-UIKit radius.{key}: expected {val}, got {swift_radii.get(key)}")

    # ---------- Android native View ----------
    android = (TOKENS_DIR / "AndroidUIKit" / "zhishan-uikit" / "src" / "main" / "java" / "com" / "zhishan" / "uikit" / "theme" / "ZsTokens.kt").read_text(encoding="utf-8")
    android_colors = {m.group(1): "#" + m.group(2).upper() for m in re.finditer(r"val (\w+): Int = 0xFF([0-9A-Fa-f]{6})\.toInt\(\)", android)}
    for m in re.finditer(r"val (zsBento\w+): Int = 0xFF([0-9A-Fa-f]{6})\.toInt\(\)", android):
        android_colors[m.group(1)] = "#" + m.group(2).upper()
    android_color_map = {
        "brand.primary": "primary", "brand.primaryPressed": "primaryPressed",
        "brand.primaryDeep": "primaryDeep", "brand.primarySoft": "primarySoft",
        "brand.gold": "gold", "brand.tintBg": "tintBg", "brand.tintBorder": "tintBorder",
        "bg.brandGradientStart": "gradientStart", "bg.brandGradientMid": "gradientMid",
        "bg.page": "pageBg", "bg.pageMuted": "pageMutedBg", "bg.card": "cardBg",
        "bg.input": "inputBg", "bg.darkAction": "darkAction",
        "bg.counselorData": "counselorData", "bg.counselorEarnings": "counselorEarnings",
        "text.primary": "textPrimary", "text.body": "textBody",
        "text.secondary": "textSecondary", "text.tertiary": "textTertiary",
        "border.divider": "divider", "border.card": "borderCard",
        "semantic.priceRed": "priceRed", "semantic.success": "success",
        "semantic.info": "info", "semantic.warning": "warning", "semantic.workOnline": "workOnline",
        "bento.consultStart": "zsBentoConsultStart", "bento.consultEnd": "zsBentoConsultEnd",
        "bento.testStart": "zsBentoTestStart", "bento.testEnd": "zsBentoTestEnd",
        "bento.hotlineStart": "zsBentoHotlineStart", "bento.hotlineEnd": "zsBentoHotlineEnd",
        "bento.wikiStart": "zsBentoWikiStart", "bento.wikiEnd": "zsBentoWikiEnd",
    }
    for key, expected in colors:
        got = android_colors.get(android_color_map[key])
        if got != expected:
            problems.append(f"Android-View color {key}: expected {expected}, got {got}")
    ad_spaces = {m.group(1): float(m.group(2)) for m in re.finditer(r"const val (\w+) = ([0-9.]+)f", android)}
    space_name = {"xs": "SpaceXs", "sm": "SpaceSm", "md": "SpaceMd", "lg": "SpaceLg", "xl": "SpaceXl", "xxl": "SpaceXxl"}
    for key, val in spaces:
        if ad_spaces.get(space_name[key]) != val:
            problems.append(f"Android-View spacing.{key}: expected {val}, got {ad_spaces.get(space_name[key])}")
    radius_name = {"xs": "RadiusXs", "sm": "RadiusSm", "md": "RadiusMd", "lg": "RadiusLg", "pill": "RadiusPill"}
    ad_radii = {m.group(1): float(m.group(2)) for m in re.finditer(r"const val (\w+) = ([0-9.]+)f", android)}
    for key, val in radii:
        if ad_radii.get(radius_name[key]) != val:
            problems.append(f"Android-View radius.{key}: expected {val}, got {ad_radii.get(radius_name[key])}")

    # ---------- HarmonyOS ----------
    harmony = (TOKENS_DIR / "HarmonyOS" / "ZhishanTokens.ets").read_text(encoding="utf-8")
    harmony_colors = {m.group(1): "#" + m.group(2).upper() for m in re.finditer(r"static readonly (\w+): string = '#([0-9A-Fa-f]{6})'", harmony)}
    harmony_color_map = {
        "brand.primary": "PRIMARY", "brand.primaryPressed": "PRIMARY_PRESSED",
        "brand.primaryDeep": "PRIMARY_DEEP", "brand.primarySoft": "PRIMARY_SOFT",
        "brand.gold": "GOLD", "brand.tintBg": "TINT_BG", "brand.tintBorder": "TINT_BORDER",
        "bg.brandGradientStart": "GRADIENT_START", "bg.brandGradientMid": "GRADIENT_MID",
        "bg.page": "PAGE_BG", "bg.pageMuted": "PAGE_MUTED_BG", "bg.card": "CARD_BG",
        "bg.input": "INPUT_BG", "bg.darkAction": "DARK_ACTION",
        "bg.counselorData": "COUNSELOR_DATA", "bg.counselorEarnings": "COUNSELOR_EARNINGS",
        "text.primary": "TEXT_PRIMARY", "text.body": "TEXT_BODY",
        "text.secondary": "TEXT_SECONDARY", "text.tertiary": "TEXT_TERTIARY",
        "border.divider": "DIVIDER", "border.card": "BORDER_CARD",
        "semantic.priceRed": "PRICE_RED", "semantic.success": "SUCCESS",
        "semantic.info": "INFO", "semantic.warning": "WARNING", "semantic.workOnline": "WORK_ONLINE",
        "bento.consultStart": "BENTO_CONSULT_START", "bento.consultEnd": "BENTO_CONSULT_END",
        "bento.testStart": "BENTO_TEST_START", "bento.testEnd": "BENTO_TEST_END",
        "bento.hotlineStart": "BENTO_HOTLINE_START", "bento.hotlineEnd": "BENTO_HOTLINE_END",
        "bento.wikiStart": "BENTO_WIKI_START", "bento.wikiEnd": "BENTO_WIKI_END",
    }
    for key, expected in colors:
        got = harmony_colors.get(harmony_color_map[key])
        if got != expected:
            problems.append(f"HarmonyOS color {key}: expected {expected}, got {got}")
    ho_numbers = {m.group(1): float(m.group(2)) for m in re.finditer(r"static readonly (\w+): number = ([0-9.]+);", harmony)}
    ho_space = {"xs": "SPACE_XS", "sm": "SPACE_SM", "md": "SPACE_MD", "lg": "SPACE_LG", "xl": "SPACE_XL", "xxl": "SPACE_XXL"}
    for key, val in spaces:
        if ho_numbers.get(ho_space[key]) != val:
            problems.append(f"HarmonyOS spacing.{key}: expected {val}, got {ho_numbers.get(ho_space[key])}")
    ho_radius = {"xs": "RADIUS_XS", "sm": "RADIUS_SM", "md": "RADIUS_MD", "lg": "RADIUS_LG", "pill": "RADIUS_PILL"}
    for key, val in radii:
        if ho_numbers.get(ho_radius[key]) != val:
            problems.append(f"HarmonyOS radius.{key}: expected {val}, got {ho_numbers.get(ho_radius[key])}")

    # ---------- MiniProgram ----------
    mini = (TOKENS_DIR / "MiniProgram" / "zhishan-tokens.wxss").read_text(encoding="utf-8")
    mini_vars = {m.group(1): m.group(2).strip() for m in re.finditer(r"(--zs-[\w-]+)\s*:\s*([^;]+);", mini)}
    mini_color_map = {
        "brand.primary": "--zs-brand-primary", "brand.primaryPressed": "--zs-brand-primary-pressed",
        "brand.primaryDeep": "--zs-brand-deep", "brand.primarySoft": "--zs-brand-soft",
        "brand.gold": "--zs-brand-gold", "brand.tintBg": "--zs-brand-tint-bg", "brand.tintBorder": "--zs-brand-tint-border",
        "bg.brandGradientStart": "--zs-bg-gradient-start", "bg.brandGradientMid": "--zs-bg-gradient-mid",
        "bg.page": "--zs-bg-page", "bg.pageMuted": "--zs-bg-page-muted", "bg.card": "--zs-bg-card",
        "bg.input": "--zs-bg-input", "bg.darkAction": "--zs-bg-dark-action",
        "bg.counselorData": "--zs-bg-counselor-data", "bg.counselorEarnings": "--zs-bg-counselor-earnings",
        "text.primary": "--zs-text-primary", "text.body": "--zs-text-body",
        "text.secondary": "--zs-text-secondary", "text.tertiary": "--zs-text-tertiary",
        "border.divider": "--zs-border-divider", "border.card": "--zs-border-card",
        "semantic.priceRed": "--zs-semantic-price", "semantic.success": "--zs-semantic-success",
        "semantic.info": "--zs-semantic-info", "semantic.warning": "--zs-semantic-warning",
        "semantic.workOnline": "--zs-semantic-work-online",
        "bento.consultStart": "--zs-bento-consult-start", "bento.consultEnd": "--zs-bento-consult-end",
        "bento.testStart": "--zs-bento-test-start", "bento.testEnd": "--zs-bento-test-end",
        "bento.hotlineStart": "--zs-bento-hotline-start", "bento.hotlineEnd": "--zs-bento-hotline-end",
        "bento.wikiStart": "--zs-bento-wiki-start", "bento.wikiEnd": "--zs-bento-wiki-end",
    }
    for key, expected in colors:
        got = mini_vars.get(mini_color_map[key], "").upper()
        if got != expected:
            problems.append(f"MiniProgram color {key}: expected {expected}, got {got}")
    def rpx(v: str):
        m = re.match(r"([0-9.]+)rpx$", v.strip())
        return float(m.group(1)) if m else None
    for key, val in spaces:
        got = rpx(mini_vars.get(f"--zs-space-{key}", ""))
        if got != val * 2:
            problems.append(f"MiniProgram spacing.{key}: expected {val * 2}rpx, got {mini_vars.get(f'--zs-space-{key}')}")
    for key, val in radii:
        got = rpx(mini_vars.get(f"--zs-radius-{key}", ""))
        expected = 9999.0 if key == "pill" else val * 2  # PDD 2.3：胶囊 9999rpx
        if got != expected:
            problems.append(f"MiniProgram radius.{key}: expected {expected:g}rpx, got {mini_vars.get(f'--zs-radius-{key}')}")

    # ---------- 运营后台 CSS 派生（额外防回归） ----------
    css_path = ROOT / "frontend" / "apps" / "base-web" / "src" / "styles" / "zhishan-tokens.css"
    if css_path.exists():
        css = css_path.read_text(encoding="utf-8")
        css_vars = {m.group(1): m.group(2).strip() for m in re.finditer(r"(--zs-[\w-]+)\s*:\s*([^;]+);", css)}
        # 仅校验颜色：--zs-color-<family>-<kebab(key)>；card 与 page 同为 #FFFFFF
        def kebab(s: str) -> str:
            return re.sub(r"(?<!^)(?=[A-Z])", "-", s).lower()
        def expand_hex(v: str) -> str:
            v = v.strip().upper()
            if re.fullmatch(r"#[0-9A-F]{3}", v):
                return "#" + "".join(ch * 2 for ch in v[1:])
            return v
        for fam_key, expected in colors:
            fam, key = fam_key.split(".")
            name = f"--zs-color-{fam}-{kebab(key)}"
            got = expand_hex(css_vars.get(name, ""))
            if got != expected:
                problems.append(f"Web CSS color {fam_key}: expected {expected}, got {got} ({name})")

    return problems


def main() -> int:
    problems = detect_platform_issues()
    summary = {
        "source": str(SOURCE.relative_to(ROOT)),
        "platforms": ["iOS-UIKit", "Android-View", "HarmonyOS-ArkUI", "MiniProgram-Native", "WebCSS"],
        "diff": len(problems),
        "problems": problems,
        "result": "pass" if not problems else "fail",
    }
    if "--json" in sys.argv:
        print(json.dumps(summary, ensure_ascii=False, indent=2))
    else:
        for p in problems:
            print("DIFF:", p)
        print(f"TOKEN_CONSISTENCY_{'PASS' if not problems else 'FAIL'}: diff={len(problems)} platforms={','.join(summary['platforms'])}")
    return 0 if not problems else 1


if __name__ == "__main__":
    raise SystemExit(main())
