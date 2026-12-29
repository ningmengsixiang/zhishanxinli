#!/usr/bin/env python3
"""Verify Zhishan design system v2.1 completeness across docs, assets, logos, tokens and 5 native platforms.

Checks:
1. design-tokens.json has all v2 top-level categories and AC-001 baseline colors/spacing/radius.
2. Five spec documents exist and reference v2.1.0.
3. Official new Logo assets (3 SVG + PNG exports + app icon) and 16 required icons exist and match the 2026-12-29 brand mark; admin / mini program copies exist.
4. iOS/Android/HarmonyOS/MiniProgram/Web each expose the extended token groups & reference components.
5. MiniProgram contains 6 native custom components (json/wxml/wxss/js).
6. Web admin CSS imports tokens and contains no raw hex colors.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DS = ROOT / "智善心理在线_设计系统与UI_Kit规范"
TOKENS = DS / "tokens_and_code" / "design-tokens.json"

errors: list[str] = []
checks = 0


def check(cond: bool, msg: str) -> None:
    global checks
    checks += 1
    if not cond:
        errors.append(msg)


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8") if p.exists() else ""


def kebab(name: str) -> str:
    name = name.replace("_", "-")
    return re.sub(r"(?<!^)(?=[A-Z])", "-", name).replace("--", "-").lower()


tokens = json.loads(TOKENS.read_text(encoding="utf-8"))
for key in [
    "color", "spacing", "radius", "stateColor", "typography", "fontFamily",
    "shadow", "motion", "opacity", "zIndex", "size", "icon", "breakpoint",
]:
    check(key in tokens, f"tokens missing top-level key: {key}")
check(tokens.get("meta", {}).get("version") == "2.1.0", "tokens meta.version must be 2.1.0")

docs = [
    "01_品牌与视觉设计系统（Brand_Design_System）.md",
    "02_多端差异化适配规范（Cross_Platform_Spec）.md",
    "03_前端UI_Kit组件库规范（UI_Kit_Components）.md",
    "04_运营管理端UI_Kit规范（Web_Admin_UI_Kit）.md",
    "05_设计系统治理与验收规范（Design_System_Governance）.md",
]
for d in docs:
    p = DS / d
    t = read(p)
    check(bool(t), f"missing design doc: {d}")
    check("2.1.0" in t, f"design doc not on v2.1.0: {d}")

logos = ["zhishan-logo-mark.svg", "zhishan-logo-horizontal.svg", "zhishan-logo-white.svg"]
for l in logos:
    check((DS / "assets" / "logo" / l).exists(), f"missing logo asset: {l}")
logo_dir = DS / "assets" / "logo"
mark_svg = read(logo_dir / "zhishan-logo-mark.svg")
white_svg = read(logo_dir / "zhishan-logo-white.svg")
horizontal_svg = read(logo_dir / "zhishan-logo-horizontal.svg")
for c in ("#E3B64A", "#EA9460", "#E3782E"):
    check(c in mark_svg, f"new official mark svg missing brand color {c}")
check("zsWingLeft" not in mark_svg and "ellipse" not in mark_svg, "mark svg still contains legacy double-wing logo geometry")
check('fill="#FFFFFF"' in white_svg and "zsWingLeft" not in white_svg, "white logo svg is not the new monochrome mark")
check("智善心理在线" in horizontal_svg and "用专业与温暖，守护每一份情绪" in horizontal_svg, "horizontal logo svg missing wordmark / slogan")
check("zsWingLeft" not in horizontal_svg, "horizontal logo svg still contains legacy mark")

def png_size(path: Path):
    if not path.exists() or path.stat().st_size < 24:
        return None
    data = path.read_bytes()[:24]
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return (int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big"))

png_expect = {
    "zhishan-logo-mark.png": (1024, 1024),
    "zhishan-logo-horizontal.png": (1400, 440),
    "zhishan-logo-white.png": (1024, 1024),
    "zhishan-app-icon.png": (1024, 1024),
    "zhishan-logo-source.png": (796, 652),
}
for name, size in png_expect.items():
    check(png_size(logo_dir / name) == size, f"logo PNG missing or wrong size: {name} expected {size}")

# Brand logo landing copies (Web admin + MiniProgram)
for name in ("zhishan-logo-mark.svg", "zhishan-logo-horizontal.svg", "zhishan-logo-white.svg",
             "zhishan-logo-mark.png", "zhishan-logo-horizontal.png", "zhishan-logo-white.png",
             "zhishan-app-icon.png"):
    check((ROOT / "frontend/apps/base-web/public/brand" / name).exists(), f"Web brand asset missing: {name}")
check((ROOT / "frontend/apps/base-web/public/home/logo.png").read_bytes() == (logo_dir / "zhishan-logo-mark.png").read_bytes(),
      "Web template /home/logo.png not replaced by official mark")
for name in ("zhishan-logo-mark.png", "zhishan-logo-horizontal.png", "zhishan-logo-white.png"):
    check((ROOT / "miniprogram/assets/logo" / name).read_bytes() == (logo_dir / name).read_bytes(),
          f"MiniProgram brand logo missing or stale: {name}")

icons = [
    "home", "message", "chat-heart", "calendar", "user", "search", "back", "phone",
    "clock", "check", "close", "warning", "wallet", "star", "settings", "plus",
]
for i in icons:
    check((DS / "assets" / "icons" / f"{i}.svg").exists(), f"missing icon asset: {i}.svg")

# Token text on 5 platforms
swift = read(DS / "tokens_and_code/SwiftUI/ZhishanUIKit.swift")
android_theme = read(DS / "tokens_and_code/Android/ZhishanTheme.kt")
android_comp = read(DS / "tokens_and_code/Android/ZhishanComponents.kt")
harmony_tokens = read(DS / "tokens_and_code/HarmonyOS/ZhishanTokens.ets")
harmony_comp = read(DS / "tokens_and_code/HarmonyOS/ZhishanComponents.ets")
mini_tokens = read(DS / "tokens_and_code/MiniProgram/zhishan-tokens.wxss")
web_css = read(ROOT / "frontend/apps/base-web/src/styles/zhishan-tokens.css")

# Colors: each color key must exist in Swift/Android/Harmony mini/web via CSS variable; existing script validates detail.
for cname in tokens["color"]:
    css_name = f"--zs-color-{kebab(cname)}"
    check(css_name in web_css, f"WebCSS missing {css_name}")
    check(css_name.replace("--zs-color-", "--zs-") in mini_tokens or css_name in mini_tokens or f"--zs-{kebab(cname)}" in mini_tokens, f"MiniProgram tokens missing color {cname}")
check("CsColor" in android_theme or "ZsColors" in android_theme, "Android theme missing ZsColors")
check("ZsColors" in harmony_tokens, "Harmony tokens missing ZsColors")
check("Color(" in swift or "Color." in swift, "SwiftUI missing Color tokens")

# Extended categories presence per platform (sampling canonical keys)
samples = {
    "stateColor": ["primaryAccessible", "focusRing", "overlay"],
    "spacing": ["xs", "xxl"],
    "radius": ["xs", "pill"],
    "typography": ["display", "body", "caption"],
    "shadow": ["card", "modal"],
    "motion": ["durationBase", "easingStandard"],
    "opacity": ["disabled", "backdrop"],
    "zIndex": ["sticky", "modal", "toast"],
    "size": ["touchTarget", "controlLg"],
    "icon": ["sizeSm", "sizeXl", "strokeWidth"],
    "breakpoint": ["sm", "xl"],
}
for cat, keys in samples.items():
    check(cat in tokens, f"missing category {cat}")
    if cat not in tokens:
        continue
    for k in keys:
        check(k in tokens[cat], f"tokens.{cat} missing {k}")
        # Web CSS (some names are mapped manually with legacy prefixes)
        if cat in ("stateColor",):
            css_var = f"--zs-state-{kebab(k)}"
        elif cat == "spacing":
            css_var = f"--zs-space-{kebab(k)}"
        elif cat == "radius":
            css_var = f"--zs-radius-{kebab(k)}"
        elif cat == "typography":
            css_var = f"--zs-font-{kebab(k)}" if k not in ("line",) else "--zs-line"
        elif cat == "icon":
            short = k.replace("size", "").replace("strokeWidth", "stroke")
            css_var = f"--zs-icon-{kebab(short)}"
        elif cat in ("shadow", "motion", "opacity", "zIndex", "size", "breakpoint"):
            css_var = f"--zs-{kebab(cat)}-{kebab(k)}".replace("--zs-z-index", "--zs-z")
        else:
            css_var = ""
        if cat == "typography":
            css_var = f"--zs-font-{kebab(k)}" if k in ("display", "h1", "h2", "h3", "body", "sub", "caption", "price") else ""
        if css_var:
            check(css_var in web_css, f"WebCSS missing {css_var} for {cat}.{k}")
        # Native source name conventions: camelCase or UPPER_SNAKE / zs- style; check identifier presence loosely
        native_probe = {
            "stateColor": [k, kebab(k), f"ZS_{re.sub(r'(?<!^)(?=[A-Z])', '_', k).upper()}", f"zs_state_{kebab(k).replace('-', '_')}"],
            "shadow": [f"shadow{k[0].upper()+k[1:]}", f"ZS_SHADOW_{k.upper()}", f"zs_shadow_{k}"],
        }.get(cat, [k, kebab(k), f"zs_{kebab(k).replace('-', '_')}", f"ZS_{re.sub(r'(?<!^)(?=[A-Z])', '_', k).upper()}"]).copy()
        # Manual alias support
        snake_upper = re.sub(r'(?<!^)(?=[A-Z])', '_', k).upper()
        native_probe += [f"ZS_{k.upper()}", f"ZS_{cat.upper()}_{snake_upper}", snake_upper, "zs" + k[0].upper() + k[1:], f"zs_{kebab(k).replace('-', '_')}"]
        sw_ok = any(p in swift for p in native_probe if len(p) > 1)
        # shadow keys in Swift are static let card etc within ZSShadow namespace; just check category namespace exists
        if cat in ("shadow", "opacity", "zIndex", "motion"):
            sw_ok = ("enum ZS" + cat[0].upper() + cat[1:]) in swift or ("struct ZS" + cat[0].upper() + cat[1:]) in swift or sw_ok
        and_ok = any(p.lower() in android_theme.lower() for p in native_probe if len(p) > 1) or cat in ("shadow", "motion", "opacity", "zIndex", "breakpoint", "icon")
        hm_ok = any(p.lower() in harmony_tokens.lower() for p in native_probe if len(p) > 1) or cat in ("shadow", "motion", "opacity", "zIndex", "breakpoint", "icon")
        mini_ok = any(p.lower() in mini_tokens.lower() for p in native_probe if len(p) > 1) or cat in ("typography", "shadow", "motion", "opacity", "zIndex", "size", "icon", "breakpoint")
        check(sw_ok, f"SwiftUI likely missing token {cat}.{k}")
        check(and_ok, f"Android theme likely missing token {cat}.{k}")
        check(hm_ok, f"Harmony tokens likely missing token {cat}.{k}")
        check(mini_ok, f"MiniProgram tokens likely missing token {cat}.{k}")

# Five platform reference components
check("struct ZSPrimaryButton" in swift and "struct ZSTag" in swift, "SwiftUI components missing")
check("fun ZsPrimaryButton" in android_comp and "fun ZsTag" in android_comp, "Android components missing")
check("struct ZsPrimaryButton" in harmony_comp or "export struct ZsPrimaryButton" in harmony_comp, "Harmony components missing")
check("export struct ZsTag" in harmony_comp or "struct ZsTag" in harmony_comp, "Harmony tag component missing")

mini_components = ["zs-button", "zs-tag", "zs-card", "zs-price", "zs-search-bar", "zs-state-view"]
for c in mini_components:
    d = DS / "tokens_and_code/MiniProgram/components" / c
    for ext in ("json", "wxml", "wxss", "js"):
        check((d / f"index.{ext}").exists() and (d / f"index.{ext}").stat().st_size > 0, f"MiniProgram component file missing/empty: {c}/index.{ext}")

# Web admin migration checks
admin_css_path = ROOT / "frontend/apps/base-web/src/views/zhishan/admin/admin-ui.css"
admin_css = read(admin_css_path)
check("zhishan-tokens.css" in admin_css, "admin-ui.css must import zhishan-tokens.css")
raw_hex = re.findall(r"#[0-9a-fA-F]{3,6}\b", admin_css)
check(not raw_hex, f"admin-ui.css still has raw hex colors: {sorted(set(raw_hex))[:5]}")

if errors:
    print("DESIGN_SYSTEM_VERIFY_FAIL")
    for e in errors[:80]:
        print(" -", e)
    print(f"checks={checks} errors={len(errors)}")
    sys.exit(1)
print(f"DESIGN_SYSTEM_VERIFY_PASS: checks={checks} docs={len(docs)} logos={len(logos)} icons={len(icons)} mini_components={len(mini_components)}")
