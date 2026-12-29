#!/usr/bin/env python3
"""Build the Zhishan design-system showcase HTML (v2.2.0) from the project's design mockups.

Usage:
    python3 scripts/build-design-system-html.py

Inputs:
    智善心理/  (255 design PNGs — ground truth)
    智善心理在线_设计系统与UI_Kit规范/assets/mockup_manifest.json  (compressed mockup URLs & metadata)
    智善心理在线_设计系统与UI_Kit规范/assets/logo/zhishan-logo-mark.svg
Output:
    智善心理在线_设计系统与UI_Kit规范/智善心理在线_设计系统与UI_Kit规范_v2.2.html
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DS = ROOT / "智善心理在线_设计系统与UI_Kit规范"
MANIFEST = json.loads((DS / "assets" / "mockup_manifest.json").read_text(encoding="utf-8"))
LOGO_SVG = (DS / "assets" / "logo" / "zhishan-logo-mark.svg").read_text(encoding="utf-8")
LOGO_SVG = re.sub(r"<title>.*?</title>\s*", "", LOGO_SVG).replace("<svg ", '<svg class="logo-svg" ', 1)
OUT = DS / "智善心理在线_设计系统与UI_Kit规范_v2.2.html"

KEY = {k: v["url"] for k, v in MANIFEST["key"].items()}
CROP = {k: v["url"] for k, v in MANIFEST["crops"].items()}
SHEETS = MANIFEST["sheets"]
TOTAL = MANIFEST["total"]


def icon(name: str, size: int = 22, color: str = "currentColor", sw: float = 1.8) -> str:
    paths = {
        "search": '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.6-3.6"/>',
        "heart": '<path d="M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"/>',
        "ring": '<circle cx="12" cy="14" r="6"/><path d="M9 7l3-4 3 4"/><path d="M8 8l4-1 4 1"/>',
        "sad": '<circle cx="12" cy="12" r="9"/><path d="M8.5 15.5c1-1.8 2.2-2.6 3.5-2.6s2.5.8 3.5 2.6"/><circle cx="9" cy="10" r=".6" fill="currentColor"/><circle cx="15" cy="10" r=".6" fill="currentColor"/>',
        "users": '<circle cx="9" cy="8" r="3"/><path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6"/><circle cx="17" cy="9" r="2.2"/><path d="M16 14.5c2.8.2 5 2.5 5 5.5"/>',
        "sprout": '<path d="M12 21v-8"/><path d="M12 13c0-4 3-7 8-7 0 4.4-3.2 7-8 7z"/><path d="M12 16c0-3-2.2-5.5-6-5.5 0 3.5 2.4 5.5 6 5.5z"/>',
        "home": '<path d="M4 10.5L12 4l8 6.5V20a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z"/>',
        "wave": '<path d="M4 10v4M8 7v10M12 4v16M16 8v8M20 10v4"/>',
        "chat": '<path d="M4 5h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1h-7l-5 4v-4H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z"/>',
        "msg": '<path d="M12 4a8 8 0 0 0-8 8 8 8 0 0 0 8 8h7v-4a8 8 0 0 0-7-12z"/><circle cx="9" cy="12" r=".8" fill="currentColor"/><circle cx="12" cy="12" r=".8" fill="currentColor"/><circle cx="15" cy="12" r=".8" fill="currentColor"/>',
        "user": '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-8 8-8s8 3.6 8 8"/>',
        "calendar": '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M8 3v4M16 3v4M3 10h18"/>',
        "phone": '<path d="M5 4h4l2 5-2.5 1.5a13 13 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2C10 21 3 14 3 6a2 2 0 0 1 2-2z"/>',
        "check": '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
        "chevron": '<path d="M9 5l7 7-7 7"/>',
        "bell": '<path d="M6 17h12l-1.5-2.5V10a4.5 4.5 0 0 0-9 0v4.5z"/><path d="M10 20a2 2 0 0 0 4 0"/>',
        "headset": '<path d="M4 14v-2a8 8 0 0 1 16 0v2"/><rect x="3" y="13" width="4" height="6" rx="2"/><rect x="17" y="13" width="4" height="6" rx="2"/><path d="M19 19c0 2-2 3-5 3"/>',
        "wallet": '<rect x="3" y="6" width="18" height="14" rx="3"/><path d="M3 10h18"/><circle cx="16.5" cy="15" r="1.2" fill="currentColor"/>',
        "doc": '<path d="M6 3h8l4 4v14H6z"/><path d="M14 3v4h4M9 12h6M9 16h6"/>',
        "star": '<path d="M12 3l2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 17l-5.4 2.8 1.1-6.1L3.2 9.4l6.1-.8z"/>',
        "clock": '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.5 2"/>',
        "sprout2": '<path d="M12 21v-9"/><path d="M12 12c0-4 3-7 8-7 0 4-3 7-8 7z"/><path d="M12 16c0-3-2.5-5-6-5 0 3 2.5 5 6 5z"/>',
        "shield": '<path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/><path d="M9 12l2.2 2.2L15.5 10"/>',
    }
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="{color}" '
        f'stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{paths[name]}</svg>'
    )


def chip(text: str) -> str:
    return f'<span class="mini-chip">{text}</span>'


CSS = r"""
:root{
  --primary:#FF883D; --pressed:#E6732B; --deep:#E3782E; --soft:#EA9460; --gold:#E3B64A;
  --tint:#FFF7F1; --tint-line:#FAB484; --ink:#1E1F23; --body:#4D3A2F; --muted:#8F7A6C;
  --peach:#FFE1CB; --peach2:#FFEFE3; --cream:#FFF9F4; --card:#FFFFFF;
  --pink1:#FF7DC2; --pink2:#FF92D4; --purple1:#9387FF; --purple2:#B19BFF;
  --orange1:#FFA647; --orange2:#FFBC4C; --blue1:#5395FF; --blue2:#8DB9FF;
  --red:#FF3444; --green:#34C759; --info:#4A90E2; --warn:#FF9F43;
  --shadow-card:0 2px 12px rgba(0,0,0,.04);
  --shadow-soft:0 14px 40px rgba(185,105,55,.10);
  --font:-apple-system,BlinkMacSystemFont,"PingFang SC","Hiragino Sans GB","Microsoft YaHei",sans-serif;
  --mono:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;
}
*{box-sizing:border-box}
html{scroll-behavior:smooth;scroll-padding-top:86px}
body{margin:0;font-family:var(--font);color:var(--ink);background:#FFFDFB;-webkit-font-smoothing:antialiased;line-height:1.5}
a{color:inherit;text-decoration:none}
img{display:block;max-width:100%}
svg.logo-svg{display:block}
.wrap{max-width:1200px;margin:0 auto;padding:0 28px}
.eyebrow{display:flex;align-items:center;gap:9px;font-size:12px;font-weight:800;letter-spacing:1.4px;color:var(--primary);text-transform:uppercase}
.eyebrow::before{content:"";width:22px;height:2px;border-radius:2px;background:var(--primary)}

/* ===== Topbar ===== */
.topbar{position:sticky;top:0;z-index:60;background:rgba(255,251,247,.9);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px);border-bottom:1px solid rgba(227,120,46,.09)}
.topbar .wrap{height:72px;display:flex;align-items:center;gap:22px}
.brand{display:flex;align-items:center;gap:11px;flex:0 0 auto}
.brand svg{width:38px;height:38px}
.brand b{display:block;font-size:15.5px;font-weight:800;letter-spacing:.2px;line-height:1.2}
.brand small{display:block;font-size:10.5px;color:#A1897B;margin-top:3px;font-weight:600;letter-spacing:.4px}
.topnav{display:flex;gap:2px;margin-left:auto;flex-wrap:wrap;justify-content:flex-end}
.topnav a{padding:8px 11px;border-radius:999px;font-size:12.5px;font-weight:600;color:#705A4B;transition:.18s}
.topnav a:hover{background:#FFF0E4;color:#CE5F1B}
.top-cta{flex:0 0 auto;padding:10px 17px;border-radius:999px;background:linear-gradient(135deg,#FF9B55,#FF7A2F);color:#fff;font-size:12.5px;font-weight:800;box-shadow:0 8px 18px rgba(255,122,47,.28)}

/* ===== Hero ===== */
.hero{position:relative;overflow:hidden;padding:54px 0 92px;background:linear-gradient(180deg,#FFE1CB 0%,#FFEBDD 36%,#FFF4EC 66%,#FFF9F4 100%)}
.hero::before{content:"";position:absolute;width:520px;height:520px;left:-160px;top:-190px;border-radius:50%;background:radial-gradient(circle,rgba(255,255,255,.55),rgba(255,255,255,0) 70%)}
.hero::after{content:"";position:absolute;width:460px;height:460px;right:-120px;bottom:-180px;border-radius:50%;background:radial-gradient(circle,rgba(255,166,71,.28),rgba(255,166,71,0) 70%)}
.hero .wrap{position:relative;z-index:2;display:grid;grid-template-columns:1.02fr .98fr;gap:36px;align-items:center}
.hero-badge{display:inline-flex;align-items:center;gap:8px;padding:8px 14px;border-radius:999px;background:rgba(255,255,255,.72);border:1px solid rgba(255,255,255,.9);font-size:11.5px;font-weight:800;letter-spacing:1px;color:#C95F1E}
.hero-badge i{width:7px;height:7px;border-radius:50%;background:var(--primary);display:inline-block}
.hero h1{margin:20px 0 0;font-size:49px;line-height:1.16;font-weight:800;letter-spacing:-1px}
.hero h1 em{font-style:normal;color:var(--primary);background:linear-gradient(90deg,#FF8A3F,#E86F22);-webkit-background-clip:text;background-clip:text;-webkit-text-fill-color:transparent}
.hero-lead{margin:20px 0 0;font-size:16px;line-height:1.85;color:#614637;max-width:540px}
.hero-lead b{color:#2E211A;font-weight:800}
.hero-chips{display:flex;flex-wrap:wrap;gap:8px;margin-top:22px}
.mini-chip{display:inline-flex;align-items:center;gap:6px;padding:6px 12px;border-radius:999px;background:rgba(255,255,255,.82);border:1px solid rgba(255,255,255,.95);font-size:12px;font-weight:700;color:#77533D}
.hero-actions{display:flex;gap:12px;margin-top:28px;flex-wrap:wrap}
.btn-primary{display:inline-flex;align-items:center;justify-content:center;gap:8px;height:50px;padding:0 25px;border-radius:999px;background:var(--primary);color:#fff;font-size:15px;font-weight:800;box-shadow:0 12px 26px rgba(255,136,61,.32);transition:.2s}
.btn-primary:hover{background:var(--pressed);transform:translateY(-1px)}
.btn-ghost{display:inline-flex;align-items:center;justify-content:center;height:50px;padding:0 24px;border-radius:999px;background:#fff;color:#3A2A20;font-size:15px;font-weight:700;box-shadow:0 8px 22px rgba(140,80,40,.10)}
.hero-visual{position:relative;height:600px}
.hero-visual .phone{position:absolute;border-radius:34px;background:#fff;padding:7px;box-shadow:0 26px 60px rgba(170,85,30,.24);border:1px solid rgba(255,255,255,.9)}
.hero-visual .phone img{border-radius:28px;width:100%}
.hero-visual .p-main{width:242px;left:50%;top:6px;transform:translateX(-50%);z-index:3}
.hero-visual .p-left{width:202px;left:0;top:72px;transform:rotate(-7deg);z-index:2;opacity:.98}
.hero-visual .p-right{width:202px;right:0;top:82px;transform:rotate(7deg);z-index:2;opacity:.98}
.float-tag{position:absolute;z-index:5;background:#fff;border-radius:14px;padding:10px 13px;box-shadow:0 12px 28px rgba(160,85,40,.16);border:1px solid rgba(255,255,255,.9);display:flex;align-items:center;gap:9px;font-size:11.5px;font-weight:700;color:#4B372B}
.float-tag i{width:26px;height:26px;border-radius:9px;display:grid;place-items:center;font-style:normal;font-size:11px;font-weight:800}
.float-tag small{display:block;font-size:10px;color:#A38B7C;font-weight:600;margin-top:1px}
.ft1{left:4px;top:18px}
.ft2{right:0;top:20px}
.ft3{left:50%;bottom:-2px;transform:translateX(-50%)}

/* ===== Stats ===== */
.stats{position:relative;z-index:5;margin-top:-46px}
.stats .box{background:#fff;border-radius:26px;box-shadow:var(--shadow-soft);border:1px solid rgba(227,120,46,.08);display:grid;grid-template-columns:repeat(4,1fr);overflow:hidden}
.stat{padding:24px 26px;position:relative}
.stat+.stat::before{content:"";position:absolute;left:0;top:24px;bottom:24px;width:1px;background:#F4E8DF}
.stat b{display:block;font-size:32px;line-height:1.1;font-weight:800;letter-spacing:-.5px;color:var(--ink)}
.stat b em{font-style:normal;color:var(--primary);font-size:18px;margin-left:3px}
.stat span{display:block;margin-top:7px;font-size:12.5px;color:#8B7668;font-weight:600}

/* ===== Sections ===== */
.sec{padding:82px 0}
.sec.peach{background:linear-gradient(180deg,#FFF9F4 0%,#FFF3EA 52%,#FFF9F4 100%)}
.sec.white{background:#fff}
.sec-head{display:flex;align-items:flex-end;justify-content:space-between;gap:30px;margin-bottom:34px;flex-wrap:wrap}
.sec-head h2{margin:10px 0 0;font-size:35px;line-height:1.26;font-weight:800;letter-spacing:-.8px}
.sec-lead{margin:12px 0 0;font-size:14.5px;line-height:1.85;color:#806B5D;max-width:760px}
.sec-note{font-size:12px;color:#A08B7D;text-align:right;line-height:1.7;font-weight:600}

/* ===== 01 Ground truth ===== */
.mock-grid{display:grid;grid-template-columns:repeat(6,1fr);gap:16px}
.mock-card{background:#fff;border-radius:22px;padding:10px 10px 14px;box-shadow:var(--shadow-card);border:1px solid rgba(227,120,46,.08);transition:.22s}
.mock-card:hover{transform:translateY(-4px);box-shadow:0 18px 36px rgba(175,95,45,.13)}
.mock-card .shot{position:relative;border-radius:16px;overflow:hidden;background:#FFF4EC;aspect-ratio:750/1624}
.mock-card .shot img{width:100%;height:100%;object-fit:cover;object-position:top}
.mock-card .badge{position:absolute;left:8px;top:8px;padding:4px 8px;border-radius:999px;background:rgba(255,255,255,.92);font-size:10px;font-weight:800;color:#B4581E;box-shadow:0 2px 8px rgba(0,0,0,.06)}
.mock-card h4{margin:11px 4px 0;font-size:13px;font-weight:800}
.mock-card p{margin:3px 4px 0;font-size:10.5px;color:#9C8779;line-height:1.55;word-break:break-all}

/* ===== 02 Breakdown ===== */
.break-list{display:grid;gap:22px}
.break-row{display:grid;grid-template-columns:330px 1fr;gap:40px;align-items:center;background:#fff;border-radius:28px;padding:28px 34px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-soft)}
.annotated{position:relative;width:300px;margin:0 auto;border-radius:30px;overflow:hidden;border:6px solid #fff;box-shadow:0 18px 44px rgba(160,80,30,.24);background:#FFE8D5}
.annotated img{width:100%;height:auto}
.hotspot{position:absolute;width:28px;height:28px;margin:-14px 0 0 -14px;border-radius:50%;background:var(--primary);color:#fff;font-weight:800;font-size:12px;display:grid;place-items:center;border:2px solid #fff;box-shadow:0 4px 14px rgba(230,100,30,.42);cursor:pointer;transition:.2s;z-index:2;font-family:var(--font)}
.hotspot.active,.hotspot:hover{transform:scale(1.16);background:var(--pressed)}
.break-info .kicker{font-size:12px;font-weight:800;letter-spacing:1.1px;color:var(--primary)}
.break-info h3{margin:7px 0 6px;font-size:23px;font-weight:800;letter-spacing:-.3px}
.break-info .desc{margin:0;font-size:13.5px;line-height:1.8;color:#806B5D}
.spec-list{display:grid;gap:6px;margin-top:16px}
.spec-item{display:flex;gap:12px;padding:9px 11px;border-radius:14px;cursor:pointer;transition:.18s;border:1px solid transparent}
.spec-item:hover,.spec-item.active{background:#FFF7F1;border-color:#FAD7C2}
.spec-num{flex:0 0 26px;height:26px;border-radius:50%;background:var(--primary);color:#fff;display:grid;place-items:center;font-size:12px;font-weight:800}
.spec-body b{display:block;font-size:13.5px;font-weight:800;color:#231B16}
.spec-body span{display:block;font-size:12.5px;line-height:1.72;color:#7A6557;margin-top:2px}
.spec-body code{font-family:var(--mono);font-size:11px;background:#FFF1E6;color:#C55817;padding:1px 5px;border-radius:5px}
.spec-body i.sw{display:inline-block;width:11px;height:11px;border-radius:3px;vertical-align:-1px;margin:0 2px;border:1px solid rgba(0,0,0,.06)}

/* ===== 03 Colors ===== */
.color-top{display:grid;grid-template-columns:1.15fr .85fr;gap:18px}
.hero-swatch{border-radius:26px;padding:30px;color:#fff;background:linear-gradient(135deg,#FF9A52 0%,#FF883D 45%,#F07425 100%);box-shadow:0 18px 40px rgba(240,116,37,.26);position:relative;overflow:hidden}
.hero-swatch::after{content:"";position:absolute;width:260px;height:260px;right:-70px;bottom:-110px;border-radius:50%;background:rgba(255,255,255,.16)}
.hero-swatch .tag{display:inline-block;padding:5px 10px;border-radius:999px;background:rgba(255,255,255,.22);font-size:11px;font-weight:700}
.hero-swatch h3{margin:18px 0 0;font-size:38px;font-weight:800;letter-spacing:-.5px}
.hero-swatch p{margin:10px 0 0;font-size:13px;line-height:1.8;opacity:.92;max-width:420px}
.hero-swatch .src{margin-top:22px;font-size:11.5px;font-weight:700;opacity:.9}
.grad-col{display:grid;gap:18px}
.grad-card{background:#fff;border-radius:26px;padding:22px 24px;border:1px solid rgba(227,120,46,.09);box-shadow:var(--shadow-card);display:flex;flex-direction:column;justify-content:space-between;gap:14px}
.grad-card h4{margin:0;font-size:14px;font-weight:800}
.grad-card p{margin:4px 0 0;font-size:11.5px;color:#998476;font-weight:600}
.grad-bar{height:58px;border-radius:14px;border:1px solid rgba(0,0,0,.04)}
.grad-meta{display:flex;justify-content:space-between;font-size:11px;font-family:var(--mono);color:#8B7465;font-weight:600}
.swatch-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:16px;margin-top:18px}
.bento-swatch{border-radius:22px;padding:18px;color:#fff;min-height:174px;display:flex;flex-direction:column;justify-content:space-between;box-shadow:0 12px 26px rgba(160,85,40,.10)}
.bento-swatch h4{margin:0;font-size:17px;font-weight:800}
.bento-swatch small{display:block;font-size:11px;opacity:.9;font-weight:600;margin-top:3px}
.bento-swatch .hexline{font-family:var(--mono);font-size:11px;font-weight:700;background:rgba(255,255,255,.22);padding:6px 9px;border-radius:9px;width:fit-content}
.bg-pink{background:linear-gradient(105deg,var(--pink1),var(--pink2))}
.bg-purple{background:linear-gradient(105deg,var(--purple1),var(--purple2))}
.bg-orange{background:linear-gradient(105deg,var(--orange1),var(--orange2))}
.bg-blue{background:linear-gradient(105deg,var(--blue1),var(--blue2))}
.palette-row{display:grid;grid-template-columns:repeat(8,1fr);gap:10px;margin-top:18px}
.sw{background:#fff;border-radius:16px;padding:8px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card)}
.sw i{display:block;height:54px;border-radius:11px;border:1px solid rgba(0,0,0,.05)}
.sw b{display:block;font-size:11px;font-weight:800;margin-top:8px;padding:0 2px}
.sw span{display:block;font-family:var(--mono);font-size:9.5px;color:#9A8475;padding:1px 2px 2px}

/* ===== 04 Type ===== */
.type-board{display:grid;grid-template-columns:.92fr 1.08fr;gap:22px}
.type-board>*,.kit-grid>*,.type-row,.type-row .demo,.kit-head>div,.demo{min-width:0}
.type-sample{background:linear-gradient(180deg,#FFE7D5 0%,#FFF4EC 46%,#FFFFFF 100%);border-radius:28px;padding:34px 32px;border:1px solid rgba(227,120,46,.09);box-shadow:var(--shadow-soft)}
.type-sample .t-hero{font-size:30px;line-height:1.28;font-weight:800;color:#1A1B1F;letter-spacing:-.5px}
.type-sample .t-sub{font-size:14px;font-weight:600;color:var(--primary);margin-top:12px}
.type-sample .t-rule{height:1px;background:linear-gradient(90deg,rgba(227,120,46,.28),rgba(227,120,46,0));margin:24px 0}
.type-sample .t-sec{font-size:21px;font-weight:800;color:#1A1B1F}
.type-sample .t-card{background:#fff;border-radius:16px;padding:14px 16px;box-shadow:var(--shadow-card);margin-top:12px;display:flex;justify-content:space-between;align-items:center}
.type-sample .t-card b{font-size:17px;font-weight:800}
.type-sample .t-card small{display:block;font-size:11.5px;color:#888;margin-top:3px;font-weight:500}
.type-sample .t-price{font-size:20px;font-weight:800;color:var(--red);font-variant-numeric:tabular-nums}
.type-table{background:#fff;border-radius:28px;padding:12px 26px;border:1px solid rgba(227,120,46,.09);box-shadow:var(--shadow-card);display:flex;flex-direction:column;justify-content:center}
.type-row{display:flex;align-items:center;justify-content:space-between;gap:18px;padding:12px 0;border-bottom:1px solid #F6EEE8}
.type-row:last-child{border-bottom:0}
.type-row .name{flex:0 0 118px}
.type-row .name b{display:block;font-size:12px;font-weight:800;color:#3A2A20}
.type-row .name span{display:block;font-family:var(--mono);font-size:10px;color:#A28E80;margin-top:2px}
.type-row .demo{flex:1;text-align:right;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;background:none;padding:0;border-radius:0;display:block;min-height:0}
.type-sample .t-price small{display:inline}

/* ===== 05 Shape ===== */
.shape-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:18px}
.shape-card{background:#fff;border-radius:24px;padding:22px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card)}
.shape-card h4{margin:0 0 4px;font-size:15px;font-weight:800}
.shape-card p{margin:0 0 16px;font-size:12px;line-height:1.7;color:#8A7567}
.radii{display:flex;align-items:flex-end;gap:10px;flex-wrap:wrap}
.radii div{flex:1;min-width:58px;background:#FFF1E6;border:1px solid #FAD4BC;display:flex;flex-direction:column;justify-content:flex-end;align-items:center;padding-bottom:8px;height:92px;font-size:10px;font-weight:800;color:#9A5A32;border-radius:0}
.shadows{display:flex;gap:14px}
.shadows div{flex:1;height:92px;border-radius:14px;background:#fff;display:grid;place-items:end center;padding-bottom:8px;font-size:10px;font-weight:700;color:#9A8577}
.spacing-viz{position:relative;height:92px;border-radius:14px;background:linear-gradient(90deg,#FFF1E6,#FFF7F1);border:1px dashed #F4C9AC;display:flex;align-items:center;justify-content:space-between;padding:0 12px;font-size:10px;font-weight:800;color:#B0612F}
.spacing-viz span{background:#fff;border-radius:8px;padding:5px 7px;box-shadow:0 2px 6px rgba(0,0,0,.05)}

/* ===== 06 Kit ===== */
.kit-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:20px}
.kit-card{background:#fff;border-radius:24px;padding:20px 22px 18px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card);display:flex;flex-direction:column}
.kit-card.span2{grid-column:span 2}
.kit-head{display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:14px}
.kit-head h4{margin:0;font-size:16px;font-weight:800}
.kit-head p{margin:3px 0 0;font-size:11.5px;color:#9A8577;line-height:1.6}
.kit-src{flex:0 0 auto;font-size:10px;font-weight:800;color:#B9581E;background:#FFF1E6;border-radius:999px;padding:5px 9px;white-space:nowrap}
.demo{flex:1;border-radius:18px;padding:18px;background:linear-gradient(180deg,#FFE9D8 0%,#FFF6EF 42%,#FFFFFF 100%);display:flex;flex-direction:column;justify-content:center;gap:12px;overflow:hidden}
.demo.plain{background:#FFF9F5}
.demo-title{font-size:12px;font-weight:800;color:#4B372B;display:flex;justify-content:space-between;align-items:center}
.zs-search{display:flex;align-items:center;gap:10px;height:40px;padding:0 15px;border-radius:999px;background:#fff;box-shadow:0 4px 14px rgba(0,0,0,.05);color:#999;font-size:14px}
.filter-chips{display:flex;gap:8px;flex-wrap:wrap}
.fchip{padding:7px 14px;border-radius:999px;background:#F7F7F7;font-size:12.5px;font-weight:700;color:#4A4A4A}
.fchip.on{background:var(--primary);color:#fff}
.cats{display:grid;grid-template-columns:repeat(5,1fr);gap:4px;background:#fff;border-radius:16px;padding:14px 6px 12px;box-shadow:0 4px 16px rgba(0,0,0,.05)}
.cat{display:flex;flex-direction:column;align-items:center;gap:7px;font-size:11.5px;font-weight:600;color:#333}
.cat svg{color:#333}
.bentos{display:grid;grid-template-columns:1fr 1fr;gap:9px}
.tile{position:relative;height:102px;border-radius:14px;overflow:hidden;padding:14px 15px;color:#fff;isolation:isolate}
.tile::after{content:"";position:absolute;width:120px;height:120px;right:-36px;top:-42px;border-radius:50%;background:rgba(255,255,255,.14);z-index:-1}
.tile h5{margin:0;font-size:16px;font-weight:800;letter-spacing:.1px}
.tile small{display:block;font-size:10.5px;font-weight:600;opacity:.92;margin-top:3px}
.tile img{position:absolute;right:-4px;bottom:-6px;width:96px;pointer-events:none}
.tile.bp{background:linear-gradient(105deg,var(--pink1),var(--pink2))}
.tile.bv{background:linear-gradient(105deg,var(--purple1),var(--purple2))}
.tile.bo{background:linear-gradient(105deg,var(--orange1),var(--orange2))}
.tile.bb{background:linear-gradient(105deg,var(--blue1),var(--blue2))}
.guide-bar{display:flex;align-items:center;gap:10px;background:#fff;border:1px solid #FFCFAE;border-radius:13px;padding:9px 12px;box-shadow:0 4px 12px rgba(0,0,0,.03)}
.guide-bar img{width:25px;height:25px;border-radius:7px;object-fit:cover}
.guide-bar b{font-size:12.5px;color:#E36D22;font-weight:800;white-space:nowrap}
.guide-bar span{font-size:13px;color:#2D2D2D;font-weight:500;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.guide-bar svg{margin-left:auto;color:#BDBDBD;flex:0 0 auto}
.phone-panel{width:100%;max-width:356px;margin:0 auto}
.zs-counselor{display:flex;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 6px 18px rgba(0,0,0,.07);min-height:126px}
.zs-counselor .photo{width:106px;flex:0 0 106px;background:#E9EEF3;position:relative}
.zs-counselor .photo img{width:100%;height:100%;object-fit:cover}
.zs-counselor .photo .bar{position:absolute;left:0;right:0;bottom:0;display:flex;font-size:8px;font-weight:700;color:#fff;text-align:center}
.zs-counselor .photo .bar span:first-child{background:var(--primary);padding:3px 5px;flex:0 0 auto}
.zs-counselor .photo .bar span:last-child{background:rgba(25,25,25,.72);padding:3px 6px;flex:1}
.zc-body{flex:1;padding:9px 11px 9px;min-width:0}
.zc-name{display:flex;align-items:center;gap:5px;flex-wrap:wrap}
.zc-name b{font-size:16px;font-weight:800}
.zc-tag{font-size:9px;color:#999;border:1px solid #D9D9D9;border-radius:4px;padding:1px 4px;line-height:1.2}
.zc-line{font-size:10.5px;color:#444;margin-top:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.zc-line strong{font-weight:700}
.zc-tags{display:flex;gap:4px;margin-top:5px;flex-wrap:wrap}
.ztag{font-size:9px;color:var(--primary);border:1px solid #F7B68C;background:#FFF7F1;border-radius:999px;padding:1px 5px;font-weight:600;line-height:1.35}
.ztag.blue{color:#2E86FF;border-color:#9DC4FF;background:#F3F8FF}
.ztag.solid{background:var(--primary);color:#fff;border-color:var(--primary)}
.ztag.red{color:var(--red);border-color:#FFB3B9;background:#FFF2F3}
.zc-foot{display:flex;align-items:center;justify-content:space-between;margin-top:7px}
.zc-loc{font-size:9.5px;color:#999}
.zc-price{font-size:16px;font-weight:800;color:var(--red);font-variant-numeric:tabular-nums}
.zc-price small{font-size:9.5px;font-weight:600}
.zs-listener{display:flex;background:#fff;border-radius:14px;overflow:hidden;box-shadow:0 6px 18px rgba(0,0,0,.07)}
.zs-listener .lphoto{width:104px;flex:0 0 104px;position:relative;background:#DDE7EE}
.zs-listener .lphoto img{width:100%;height:100%;object-fit:cover}
.zs-listener .lphoto .online{position:absolute;left:6px;top:6px;background:rgba(255,255,255,.92);color:var(--primary);font-size:8px;font-weight:800;border-radius:999px;padding:2px 6px}
.zl-body{flex:1;padding:10px 11px;min-width:0}
.zl-name{display:flex;align-items:center;gap:5px}
.zl-name b{font-size:16px;font-weight:800}
.zl-sign{font-size:8.5px;color:#2E86FF;border:1px solid #A7C9FF;border-radius:999px;padding:1px 5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:118px}
.zl-stats{font-size:10.5px;font-weight:700;color:var(--primary);margin-top:5px;white-space:nowrap}
.zl-stats span{color:#333;font-weight:500}
.zl-desc{font-size:9.5px;color:#777;line-height:1.6;margin-top:4px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.zl-foot{display:flex;align-items:center;justify-content:space-between;margin-top:7px}
.zl-price{font-size:15px;font-weight:800;color:var(--red)}
.zl-price small{font-size:9px;font-weight:500}
.circle-btn{width:28px;height:28px;border-radius:50%;background:var(--primary);color:#fff;display:grid;place-items:center;box-shadow:0 4px 10px rgba(255,136,61,.32)}
.circle-btn.red{background:var(--red);box-shadow:0 4px 10px rgba(255,52,68,.28)}
.tag-row{display:flex;flex-wrap:wrap;gap:8px;align-items:center}
.btn-row{display:flex;flex-wrap:wrap;gap:10px;align-items:center}
.zb{height:42px;padding:0 22px;border-radius:999px;display:inline-flex;align-items:center;justify-content:center;font-size:14px;font-weight:700}
.zb.primary{background:var(--primary);color:#fff;box-shadow:0 8px 18px rgba(255,136,61,.28)}
.zb.outline{background:#fff;color:var(--primary);border:1px solid var(--primary)}
.zb.dark{background:#2B2B2B;color:#fff}
.split{display:flex;height:44px;border-radius:999px;overflow:hidden;width:100%;max-width:356px;box-shadow:0 8px 20px rgba(255,136,61,.22)}
.split .s1{flex:0 0 42%;background:#2B2B2B;color:#fff;display:grid;place-items:center;font-size:14px;font-weight:700}
.split .s2{flex:1;background:var(--primary);color:#fff;display:grid;place-items:center;font-size:14px;font-weight:800}
.tabbar{display:grid;background:#fff;border-radius:16px;box-shadow:0 4px 16px rgba(0,0,0,.05);padding:9px 4px 7px}
.tabbar.five{grid-template-columns:repeat(5,1fr)}
.tabbar.four{grid-template-columns:repeat(4,1fr)}
.tb{display:flex;flex-direction:column;align-items:center;gap:3px;font-size:9.5px;color:#9B9B9B;font-weight:600}
.tb .ic{width:24px;height:24px;display:grid;place-items:center;border-radius:8px;color:#8A8A8A}
.tb.on{color:var(--primary)}
.tb.on .ic{background:var(--primary);color:#fff}
.stat-card{border-radius:16px;overflow:hidden;background:#fff;box-shadow:0 6px 18px rgba(0,0,0,.06);border:1px solid #F3F0ED}
.stat-head{display:flex;align-items:center;gap:8px;padding:10px 14px;font-size:13.5px;font-weight:800}
.stat-head.blue{background:#F1F6FF}
.stat-head.blue .dot{color:#4D7CFF}
.stat-head.orange{background:#FFF8F4}
.stat-head.orange .dot{color:#FF7A2F}
.stat-body{display:grid;grid-template-columns:repeat(3,1fr);padding:14px 8px 16px;text-align:center}
.stat-body .rank{font-size:10.5px;font-weight:700;color:var(--primary);height:15px}
.stat-body .rank.gray{color:#999}
.stat-body b{display:block;font-size:21px;font-weight:800;line-height:1.25;font-variant-numeric:tabular-nums}
.stat-body span{display:block;font-size:10px;color:#8C8C8C;margin-top:3px}
.quick-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:9px}
.quick{background:#fff;border-radius:14px;padding:11px 4px 10px;text-align:center;box-shadow:0 4px 12px rgba(0,0,0,.05);font-size:11.5px;font-weight:700;color:#2E2E2E}
.quick .qi{width:34px;height:34px;border-radius:11px;margin:0 auto 7px;display:grid;place-items:center}
.qi.o{background:#FFF1E8;color:#FF8A3D}.qi.b{background:#EEF4FF;color:#4D7CFF}.qi.r{background:#FFEEEE;color:#FF5C5C}
.qi.g{background:#EAFBF0;color:#2BBE63}.qi.p{background:#F8F1FF;color:#A56CFF}.qi.y{background:#FFF7EB;color:#F5A623}
.opt{border:1px solid #EEE;border-radius:999px;padding:11px 15px;display:flex;align-items:center;gap:9px;font-size:13px;background:#fff;color:#444}
.opt .radio{width:16px;height:16px;border-radius:50%;border:1.5px solid #CFCFCF;flex:0 0 16px}
.opt.on{border-color:#FAB484;background:#FFF7F1;color:#2D2D2D;font-weight:600}
.opt.on .radio{border:5px solid var(--primary)}
.msg-row{display:flex;align-items:center;gap:10px;background:#fff;border-radius:14px;padding:9px 12px;box-shadow:0 3px 10px rgba(0,0,0,.04)}
.msg-row .av{width:34px;height:34px;border-radius:50%;display:grid;place-items:center;flex:0 0 34px}
.msg-row .av.o{background:#FFF1E6;color:var(--primary)}
.msg-row .av.b{background:#EBF3FF;color:#4A90E2}
.msg-row .av.p{background:#FFF0F6;color:#FF6EB4}
.msg-row .tx{flex:1;min-width:0}
.msg-row .tx b{display:block;font-size:13px;font-weight:700}
.msg-row .tx span{display:block;font-size:10.5px;color:#999;margin-top:2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.msg-row time{font-size:10px;color:#B0B0B0;flex:0 0 auto}
.kit-foot{margin-top:12px;font-size:11.5px;line-height:1.7;color:#988375}
.kit-foot code{font-family:var(--mono);font-size:10.5px;background:#FFF3EA;color:#C55A1B;padding:1px 5px;border-radius:5px}

/* ===== 07 Gallery ===== */
.filters{display:flex;gap:8px;flex-wrap:wrap;margin:0 0 22px}
.filter{border:1px solid #F3D7C3;background:#fff;color:#745746;padding:9px 16px;border-radius:999px;font-size:12.5px;font-weight:800;cursor:pointer;font-family:var(--font);transition:.18s}
.filter:hover{border-color:#F0B28A}
.filter.active{background:var(--primary);border-color:var(--primary);color:#fff;box-shadow:0 8px 18px rgba(255,136,61,.28)}
.filter em{font-style:normal;opacity:.72;margin-left:4px;font-size:11px}
.gallery{display:grid;grid-template-columns:repeat(2,1fr);gap:20px}
.sheet{background:#fff;border-radius:22px;padding:11px 11px 12px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card);transition:.2s}
.sheet:hover{transform:translateY(-3px);box-shadow:0 18px 36px rgba(175,95,45,.12)}
.sheet .img{position:relative;border-radius:14px;overflow:hidden;cursor:zoom-in;background:#FAF6F2}
.sheet .img img{width:100%}
.sheet .zoom{position:absolute;right:10px;bottom:10px;background:rgba(30,25,22,.72);color:#fff;font-size:10.5px;font-weight:700;padding:5px 9px;border-radius:999px;backdrop-filter:blur(6px)}
.sheet-meta{display:flex;align-items:center;justify-content:space-between;gap:10px;padding:11px 5px 0}
.sheet-meta h4{margin:0;font-size:14px;font-weight:800}
.sheet-meta span{flex:0 0 auto;font-size:10.5px;font-weight:800;color:#B45A22;background:#FFF1E6;padding:3px 8px;border-radius:999px}
.sheet p{margin:5px 5px 0;font-size:11px;line-height:1.6;color:#9B8778}

/* ===== 08 Multi ===== */
.end-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}
.end-card{background:#fff;border-radius:22px;padding:22px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card)}
.end-card .num{width:38px;height:38px;border-radius:12px;background:#FFF1E6;color:#C45B1D;display:grid;place-items:center;font-size:13px;font-weight:800}
.end-card h4{margin:14px 0 6px;font-size:16px;font-weight:800}
.end-card p{margin:0;font-size:12px;line-height:1.75;color:#876F5F}
.end-card .tags{display:flex;flex-wrap:wrap;gap:6px;margin-top:12px}
.admin-frame{margin-top:18px;background:#fff;border-radius:24px;padding:12px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-soft)}
.admin-frame .bar{display:flex;gap:5px;padding:2px 4px 10px}
.admin-frame .bar i{width:8px;height:8px;border-radius:50%;background:#F1D9C8;display:block}
.admin-frame img{border-radius:14px}

/* ===== 09 Docs ===== */
.docs-grid{display:grid;grid-template-columns:repeat(5,1fr);gap:14px}
.doc-card{background:#fff;border-radius:20px;padding:18px;border:1px solid rgba(227,120,46,.08);box-shadow:var(--shadow-card)}
.doc-card b{display:block;font-size:13px;font-weight:800;line-height:1.45}
.doc-card span{display:block;font-size:11px;line-height:1.65;color:#917B6C;margin-top:7px}
.verify-box{margin-top:18px;background:#2B2420;color:#FFE8D6;border-radius:22px;padding:22px 24px;font-family:var(--mono);font-size:12px;line-height:1.85;overflow-x:auto}
.verify-box b{color:#FFB37A}
.verify-box .ok{color:#8BE29A}

/* ===== Footer ===== */
footer{padding:42px 0 46px;background:#fff;border-top:1px solid rgba(227,120,46,.08)}
footer .wrap{display:flex;align-items:center;justify-content:space-between;gap:20px;flex-wrap:wrap}
.f-brand{display:flex;align-items:center;gap:10px;font-size:13px;font-weight:800}
.f-brand svg{width:30px;height:30px}
footer p{margin:0;font-size:11.5px;color:#A18C7E;line-height:1.7}

/* ===== Lightbox ===== */
.lightbox{position:fixed;inset:0;z-index:100;background:rgba(20,14,10,.82);display:none;align-items:center;justify-content:center;padding:26px;cursor:zoom-out}
.lightbox.open{display:flex}
.lightbox img{max-width:94vw;max-height:90vh;border-radius:14px;box-shadow:0 30px 80px rgba(0,0,0,.45);background:#fff}
.lightbox .close{position:absolute;right:22px;top:18px;width:38px;height:38px;border-radius:50%;background:rgba(255,255,255,.16);color:#fff;display:grid;place-items:center;font-size:22px;line-height:1;cursor:pointer;border:1px solid rgba(255,255,255,.28)}

@media (max-width:1050px){
  .topnav{display:none}
  .hero .wrap{grid-template-columns:1fr;gap:26px}
  .hero-visual{height:530px;max-width:640px;margin:0 auto;width:100%}
  .sec-head h2{font-size:30px}
  .mock-grid{grid-template-columns:repeat(3,1fr)}
  .color-top{grid-template-columns:1fr}
  .swatch-grid{grid-template-columns:repeat(2,1fr)}
  .palette-row{grid-template-columns:repeat(4,1fr)}
  .type-board{grid-template-columns:1fr}
  .shape-grid{grid-template-columns:1fr}
  .end-grid{grid-template-columns:repeat(2,1fr)}
  .docs-grid{grid-template-columns:repeat(2,1fr)}
}
@media (max-width:760px){
  .wrap{padding:0 18px}
  .topbar .wrap{height:64px;gap:10px}
  .top-cta{padding:9px 12px;font-size:11.5px}
  .brand small{display:none}
  .hero{padding:34px 0 78px}
  .hero h1{font-size:35px}
  .hero-lead{font-size:14.5px}
  .hero-visual{height:430px}
  .hero-visual .p-main{width:200px}
  .hero-visual .p-left,.hero-visual .p-right{width:158px;top:58px}
  .hero-visual .p-left{left:-10px}.hero-visual .p-right{right:-10px}
  .float-tag{font-size:10px;padding:7px 9px}.float-tag i{width:20px;height:20px}
  .stats .box{grid-template-columns:repeat(2,1fr)}
  .stat:nth-child(3)::before{display:none}
  .stat:nth-child(n+3){border-top:1px solid #F4E8DF}
  .sec{padding:58px 0}
  .sec-head h2{font-size:26px}
  .mock-grid{grid-template-columns:repeat(2,1fr);gap:12px}
  .break-row{grid-template-columns:1fr;gap:22px;padding:20px 16px}
  .annotated{width:260px}
  .kit-grid{grid-template-columns:1fr}
  .kit-card.span2{grid-column:auto}
  .gallery{grid-template-columns:1fr}
  .end-grid,.docs-grid{grid-template-columns:1fr}
  .type-board{grid-template-columns:1fr}
  .type-row .demo{font-size:13px!important;min-width:0}
  .type-sample,.type-table{padding-left:18px;padding-right:18px}
  .type-row .name{flex:0 0 96px}
  .kit-card{padding-left:14px;padding-right:14px}
  .kit-head{flex-wrap:wrap}
  .demo{padding:12px}
  .phone-panel{max-width:100%}
}
"""

TOPNAV = """
<header class="topbar">
  <div class="wrap">
    <a class="brand" href="#top" aria-label="回到顶部">
      {logo}
      <span><b>智善心理在线</b><small>品牌设计系统 · v2.2.0 · 以设计图为准</small></span>
    </a>
    <nav class="topnav">
      <a href="#ground">设计图基准</a>
      <a href="#breakdown">原稿拆解</a>
      <a href="#color">色彩</a>
      <a href="#type">字体</a>
      <a href="#kit">UI Kit</a>
      <a href="#gallery">全量图库</a>
      <a href="#multi">多端</a>
      <a href="#docs">文档</a>
    </nav>
    <a class="top-cta" href="#gallery">查看 255 张设计图</a>
  </div>
</header>
""".replace("{logo}", LOGO_SVG)

HERO = f"""
<section class="hero" id="top">
  <div class="wrap">
    <div class="hero-copy">
      <div class="hero-badge"><i></i>BRAND DESIGN SYSTEM · v2.2.0 · DESIGN MOCKUP GROUNDED</div>
      <h1>智善心理在线<br><em>品牌设计系统 &amp; UI Kit</em></h1>
      <p class="hero-lead">这一版不从“配色灵感”出发，而是把项目里的 <b>{TOTAL} 张页面设计图</b> 逐页拆开、量出来、写成规范：<b>暖桃渐变、亮橙主色、粗黑标题、大圆角白卡、2×2 彩色金刚区、3D 暖调插画</b>。每个色值、圆角、组件都能回到原稿。</p>
      <div class="hero-chips">{chip("3 个端 · 255 张原稿")}{chip("App 91 · 小程序 71 · 咨询师端 93")}{chip("750×1624 @2x 设计画布")}{chip("Token + 5 端规范")}</div>
      <div class="hero-actions">
        <a class="btn-primary" href="#ground">从设计图开始看 {icon("chevron", 16, "#fff", 2.2)}</a>
        <a class="btn-ghost" href="#kit">核心 UI Kit</a>
      </div>
    </div>
    <div class="hero-visual" aria-label="设计图原稿">
      <div class="phone p-left"><img src="{KEY['login']}" alt="用户端登录页设计图"></div>
      <div class="phone p-main"><img src="{KEY['home']}" alt="用户端首页设计图"></div>
      <div class="phone p-right"><img src="{KEY['c_home']}" alt="咨询师工作台设计图"></div>
      <div class="float-tag ft1"><i style="background:#FFE8D9;color:#D8641E">Aa</i><span>暖桃渐变<small>#FFE1CB → #FFFFFF</small></span></div>
      <div class="float-tag ft2"><i style="background:#FF883D;color:#fff">#</i><span>品牌主色<small>#FF883D · 取自登录按钮</small></span></div>
      <div class="float-tag ft3"><i style="background:#FFF1E6;color:#E3782E">◈</i><span>2×2 金刚区<small>粉 / 紫 / 橙 / 蓝 四组渐变</small></span></div>
    </div>
  </div>
</section>

<section class="stats">
  <div class="wrap">
    <div class="box">
      <div class="stat"><b>{TOTAL}<em>张</em></b><span>项目设计图原稿 · 逐页归档</span></div>
      <div class="stat"><b>3<em>端</em></b><span>用户端 App / 小程序 / 咨询师端</span></div>
      <div class="stat"><b>{len(SHEETS)}<em>组</em></b><span>设计图册 · 每册 10 页（末组 5 页）</span></div>
      <div class="stat"><b>12<em>类</em></b><span>按原稿还原的核心 UI Kit 组件</span></div>
    </div>
  </div>
</section>
"""

GROUND = f"""
<section class="sec" id="ground">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">01 · DESIGN MOCKUP GROUND TRUTH</div>
        <h2>设计图基准：先把原稿摆在前面</h2>
        <p class="sec-lead">所有规范从 <code>智善心理/</code> 文件夹中的页面设计图提炼：用户端 App 91 张、用户端小程序 71 张、咨询师端 93 张。下面 6 张是各端的关键基准页，后续色彩、字体、圆角与组件都以它们为准。</p>
      </div>
      <div class="sec-note">设计画布 750×1624 px（375×812 pt @2x）<br>页面来源：智善心理/用户端（app）· 用户端（小程序）· 咨询师端</div>
    </div>
    <div class="mock-grid">
      {''.join(f'''<div class="mock-card">
        <div class="shot"><span class="badge">{badge}</span><img src="{KEY[k]}" alt="{title}设计图" loading="lazy"></div>
        <h4>{title}</h4><p>{path}</p>
      </div>''' for k, badge, title, path in [
        ('home','App · 首页','用户端首页','用户端（app）/心理咨询首页2.png'),
        ('login','App · 登录','用户端登录','用户端（app）/心理咨询登录.png'),
        ('consult','App · 咨询','咨询列表','用户端（app）/心理咨询咨询.png'),
        ('listen','App · 倾诉','倾诉列表','用户端（app）/心理咨询倾诉.png'),
        ('mini_home','小程序 · 首页','小程序首页','用户端（小程序）/心理咨询首页2.png'),
        ('c_home','咨询师端 · 工作台','咨询师工作台','咨询师端/心理咨询首页.png'),
      ])}
    </div>
  </div>
</section>
"""


def annotated_row(idx: str, title: str, subtitle: str, desc: str, img_key: str, src_path: str, hotspots: list[tuple[int, float, float, str, str]]):
    """hotspots: list of (num, x%, y%, title, body_html)"""
    markers = "".join(
        f'<button class="hotspot" data-n="{n}" style="left:{x}%;top:{y}%" aria-label="标注{n}">{n}</button>'
        for n, x, y, _, _ in hotspots
    )
    items = "".join(
        f'<div class="spec-item" data-n="{n}"><span class="spec-num">{n}</span><div class="spec-body"><b>{t}</b><span>{b}</span></div></div>'
        for n, _, _, t, b in hotspots
    )
    return f"""
    <div class="break-row">
      <div class="annotated">
        <img src="{KEY[img_key]}" alt="{title}设计图标注">
        {markers}
      </div>
      <div class="break-info">
        <div class="kicker">原稿拆解 {idx} · {subtitle}</div>
        <h3>{title}</h3>
        <p class="desc">{desc}</p>
        <div class="spec-list">{items}</div>
      </div>
    </div>"""


HOME_HOTSPOTS = [
    (1, 11, 5.5, "暖桃渐变页头", '背景从 <code>#FFE1CB</code> 经 <code>#FFEFE3</code> 过渡到 <code>#FFFFFF</code>，约覆盖首屏上半部；承载品牌栏、主标题与 Banner 插画。'),
    (2, 50, 30.0, "胶囊搜索框", '高约 36pt、圆角 <code>pill</code>、白底 + 轻阴影；左侧 16pt 灰色放大镜，占位文字 14pt <code>#999999</code>。'),
    (3, 50, 38.2, "5 列分类入口", '白色圆角卡（约 12pt），5 项均分；线性图标约 26pt、描边 1.6pt，下方文字 12pt <code>#333333</code>。'),
    (4, 50, 56.6, "2×2 彩色金刚区", '两列两行，卡片圆角约 12pt、间距 10pt；渐变底 + 白色粗标题 17pt/800 + 半透明副标题；右侧放 3D 暖调插画。'),
    (5, 50, 75.4, "咨询指南描边条", '白底、1px <code>#FFCFAE</code> 描边、圆角 12pt、高约 42pt；左 3D 小图标 + 橙色粗体标签 + 深色问题文案 + 右箭头。'),
    (6, 50, 95.4, "底部 TabBar", '高约 50pt + 安全区，白底；5 项均分，选中项为橙色实心图标 + 橙色 10pt 文案，未选中为灰色线性图标。'),
]

LOGIN_HOTSPOTS = [
    (1, 12, 10, "全屏暖桃渐变", '登录页使用更轻的暖桃渐变：<code>#FFE8D5</code> → <code>#FFFDFC</code>，约在页面 70% 处过渡为纯白。'),
    (2, 50, 29.6, "白卡 Logo 容器", '88×88pt 白色圆角卡片（圆角约 22pt），内含官方图形标；原设计图内是旧标志，按 2026-12-29 官方 Logo 资产替换，尺寸与容器保持不变。'),
    (3, 50, 39.4, "品牌名", '“智善倾听” 22pt / 700 / <code>#1A1A1A</code>，居中；与 Logo 卡片间距约 16pt。'),
    (4, 50, 71.8, "主按钮", '342×46pt 胶囊按钮，纯色 <code>#FF883D</code>（像素取色精确一致），白字 16pt / 600，位于页面下部。'),
    (5, 50, 93.2, "协议区", '12pt <code>#999999</code> 文案；协议名称用链接蓝 <code>#4A90E2</code>；左侧 14pt 圆形勾选框，点击区域 ≥44pt。'),
]

COUNSELOR_HOTSPOTS = [
    (1, 86, 9.8, "头部身份与工作状态", '头像 56pt；“Hi,赵小花” 20pt / 800；右侧绿色开关 <code>#55CD79</code>（近似 success token），状态胶囊用 <code>#F7F7F7</code> 浅灰底。'),
    (2, 50, 24.0, "浅蓝标题数据卡", '白卡圆角约 16pt，头部条 <code>#F1F6FF</code> + 蓝色小图标 + “咨询数据” 15pt/700；3 列指标：名次橙色 11pt + 数值 22pt/800 + 副标题 11pt 灰。'),
    (3, 50, 44.0, "浅橙标题收益卡", '头部条 <code>#FFF8F4</code> + 橙色图标 + “今日预计收益”；3 列大数字 26pt/800，金额/单量/访客均用等宽数字。'),
    (4, 50, 68.6, "3×2 快捷入口", '白卡圆角约 16pt，3 列 2 行，间距约 10pt；每格 36–40pt 浅色圆底 + 彩色线性图标 + 12pt 黑字：待付款 / 待咨询 / 待评价 / 全部订单 / 来访管理 / 派单记录。'),
    (5, 50, 95.4, "底部 TabBar（4 项）", '工作台 / 消息 / 日程 / 我的；选中“工作台”为橙色实心，其余灰色线框；高度与用户端一致（50pt + 安全区）。'),
]

BREAKDOWN = f"""
<section class="sec peach" id="breakdown">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">02 · MOCKUP BREAKDOWN</div>
        <h2>三张关键页面，逐块量出规范</h2>
        <p class="sec-lead">直接在设计图上标出结构，再把每一块写成可执行的 Token 与组件规范。点击右侧条目或图上的数字可以互相对应。</p>
      </div>
    </div>
    <div class="break-list">
      {annotated_row("A", "用户端首页", "暖桃渐变 + 搜索 + 金刚区 + TabBar", "首页是整套视觉语言最集中的一页：暖桃页头、胶囊搜索、5 列分类、2×2 彩色金刚区、咨询指南条与 5 项 TabBar。", "home", "用户端（app）/心理咨询首页2.png", HOME_HOTSPOTS)}
      {annotated_row("B", "用户端登录页", "极简暖桃渐变 + 白卡 Logo + 胶囊主按钮", "登录页信息极少，靠暖桃渐变、居中白卡 Logo、粗体品牌名与底部橙色胶囊按钮形成品牌记忆点。", "login", "用户端（app）/心理咨询登录.png", LOGIN_HOTSPOTS)}
      {annotated_row("C", "咨询师工作台", "白底高效布局 + 浅蓝/浅橙数据卡 + 3×2 快捷入口", "咨询师端与用户端同源但更强调效率：白底、浅色标题数据卡、粗体大数字与 3×2 快捷入口形成工作台式布局。", "c_home", "咨询师端/心理咨询首页.png", COUNSELOR_HOTSPOTS)}
    </div>
  </div>
</section>
"""

COLORS = """
<section class="sec" id="color">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">03 · COLOR SAMPLED FROM MOCKUPS</div>
        <h2>颜色不是配色灵感，是从原稿里吸出来的</h2>
        <p class="sec-lead">以下色值均来自设计图像素取样：主按钮、页头渐变、金刚区渐变与咨询师端浅色标题条。Token 已同步到五端代码文件。</p>
      </div>
      <div class="sec-note">取样源：用户端（app）首页2 / 登录 / 咨询 / 倾诉<br>咨询师端 首页 / 我的</div>
    </div>
    <div class="color-top">
      <div class="hero-swatch">
        <span class="tag">品牌主色 · 像素精确取样</span>
        <h3>#FF883D</h3>
        <p>取自登录页「本机号码一键登录」按钮中心像素，RGB(255,136,61)。主行动按钮、选中态、价格强调与品牌图形统一使用。</p>
        <div class="src">配套：按压 #E6732B · 深橙 #E3782E · 浅橙 #EA9460 · 光环金 #E3B64A</div>
      </div>
      <div class="grad-col">
        <div class="grad-card">
          <div><h4>用户端页头 · 暖桃渐变</h4><p>取自首页2 顶部到内容区像素：y=0 → y=700</p></div>
          <div class="grad-bar" style="background:linear-gradient(180deg,#FFE1CB 0%,#FFEFE3 45%,#FFFFFF 100%)"></div>
          <div class="grad-meta"><span>#FFE1CB · 0%</span><span>#FFEFE3 · 45%</span><span>#FFFFFF · 100%</span></div>
        </div>
        <div class="grad-card">
          <div><h4>登录页 · 轻暖桃渐变</h4><p>取自登录页左侧像素：y=0 → y=900</p></div>
          <div class="grad-bar" style="background:linear-gradient(180deg,#FFE8D5 0%,#FFFDFC 78%,#FFFFFF 100%)"></div>
          <div class="grad-meta"><span>#FFE8D5 · 0%</span><span>#FFFDFC · 78%</span><span>#FFFFFF · 100%</span></div>
        </div>
      </div>
    </div>
    <div class="swatch-grid">
      <div class="bento-swatch bg-pink"><div><h4>心理咨询</h4><small>金刚区 · 粉色渐变</small></div><span class="hexline">#FF7DC2 → #FF92D4</span></div>
      <div class="bento-swatch bg-purple"><div><h4>情绪自测</h4><small>金刚区 · 紫色渐变</small></div><span class="hexline">#9387FF → #B19BFF</span></div>
      <div class="bento-swatch bg-orange"><div><h4>倾诉热线</h4><small>金刚区 · 橙色渐变</small></div><span class="hexline">#FFA647 → #FFBC4C</span></div>
      <div class="bento-swatch bg-blue"><div><h4>心理百科</h4><small>金刚区 · 蓝色渐变</small></div><span class="hexline">#5395FF → #8DB9FF</span></div>
    </div>
    <div class="palette-row">
      <div class="sw"><i style="background:#1E1F23"></i><b>主文字</b><span>#1E1F23</span></div>
      <div class="sw"><i style="background:#333333"></i><b>正文</b><span>#333333</span></div>
      <div class="sw"><i style="background:#666666"></i><b>次要</b><span>#666666</span></div>
      <div class="sw"><i style="background:#999999"></i><b>辅助</b><span>#999999</span></div>
      <div class="sw"><i style="background:#FF3444"></i><b>价格红</b><span>#FF3444</span></div>
      <div class="sw"><i style="background:#34C759"></i><b>成功</b><span>#34C759</span></div>
      <div class="sw"><i style="background:#4A90E2"></i><b>链接蓝</b><span>#4A90E2</span></div>
      <div class="sw"><i style="background:#FF9F43"></i><b>警示橙</b><span>#FF9F43</span></div>
    </div>
    <div class="palette-row">
      <div class="sw"><i style="background:#F1F6FF"></i><b>咨询师数据条</b><span>#F1F6FF</span></div>
      <div class="sw"><i style="background:#FFF8F4"></i><b>收益卡标题条</b><span>#FFF8F4</span></div>
      <div class="sw"><i style="background:#F7F7F7"></i><b>输入 / 筛选底</b><span>#F7F7F7</span></div>
      <div class="sw"><i style="background:#55CD79"></i><b>工作状态绿</b><span>#55CD79</span></div>
      <div class="sw"><i style="background:#FFF7F1"></i><b>品牌浅底</b><span>#FFF7F1</span></div>
      <div class="sw"><i style="background:#FAB484"></i><b>品牌描边</b><span>#FAB484</span></div>
      <div class="sw"><i style="background:#2B2B2B"></i><b>深色次行动</b><span>#2B2B2B</span></div>
      <div class="sw"><i style="background:#FFFFFF"></i><b>卡片底</b><span>#FFFFFF</span></div>
    </div>
  </div>
</section>
"""

TYPE_SEC = """
<section class="sec white" id="type">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">04 · TYPOGRAPHY</div>
        <h2>粗黑标题 + 轻正文，是原稿的气质</h2>
        <p class="sec-lead">首页主标题、模块标题与卡片姓名都用黑体 700–800 字重，形成“稳、可信”的第一眼；正文、辅助说明降到 400–500，避免整页都在喊。</p>
      </div>
      <div class="sec-note">字体栈：PingFang SC / 系统无衬线<br>数字：等宽数字 tabular-nums</div>
    </div>
    <div class="type-board">
      <div class="type-sample">
        <div class="t-hero">线上专业心理服务<br>用心守护每一天</div>
        <div class="t-sub">情绪压力 / 儿童心理 / 家庭情感</div>
        <div class="t-rule"></div>
        <div class="t-sec">咨询解惑</div>
        <div class="t-card"><div><b>葛潇潇</b><small>国家三级心理咨询师 · 3219h 经验</small></div><div class="t-price">¥200<small style="font-size:11px;color:#FF3444">起</small></div></div>
      </div>
      <div class="type-table">
        <div class="type-row"><div class="name"><b>Display</b><span>26pt / 34pt · 700</span></div><div class="demo" style="font-size:26px;font-weight:800">2829</div></div>
        <div class="type-row"><div class="name"><b>H1 主标题</b><span>20pt / 28pt · 700</span></div><div class="demo" style="font-size:23px;font-weight:800">线上专业心理服务</div></div>
        <div class="type-row"><div class="name"><b>H2 模块标题</b><span>18pt / 25pt · 700</span></div><div class="demo" style="font-size:20px;font-weight:800">咨询解惑</div></div>
        <div class="type-row"><div class="name"><b>H3 卡片标题</b><span>16pt / 22pt · 700</span></div><div class="demo" style="font-size:17px;font-weight:700">葛潇潇 · 程雪瑶</div></div>
        <div class="type-row"><div class="name"><b>Body 正文</b><span>14pt / 20pt · 400</span></div><div class="demo" style="font-size:14px">国家三级心理咨询师 / 心理健康教师</div></div>
        <div class="type-row"><div class="name"><b>Sub 辅助</b><span>12pt / 17pt · 400</span></div><div class="demo" style="font-size:12px;color:#777">3219h 经验 · 1183 条口碑 · 11 年从业</div></div>
        <div class="type-row"><div class="name"><b>Caption</b><span>11pt / 14pt · 500</span></div><div class="demo" style="font-size:11px;color:#999">今天 17 点 · 可约 · 济宁市任城区</div></div>
        <div class="type-row"><div class="name"><b>Price</b><span>18pt / 24pt · 700</span></div><div class="demo" style="font-size:20px;font-weight:800;color:#FF3444;font-variant-numeric:tabular-nums">¥200<small style="font-size:11px">起</small></div></div>
      </div>
    </div>
  </div>
</section>
"""

SHAPE_SEC = """
<section class="sec peach" id="shape">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">05 · RADIUS · SHADOW · SPACING</div>
        <h2>大圆角、极轻阴影、12pt 页边距</h2>
        <p class="sec-lead">从 750 宽设计图实测：页面左右安全边距约 22–24px（11–12pt），标准卡片圆角约 24px（12pt），卡片间距约 20px（10pt），模块间距约 32px（16pt）。</p>
      </div>
    </div>
    <div class="shape-grid">
      <div class="shape-card">
        <h4>圆角 Radius</h4><p>卡片 12pt、金刚区 12pt、输入/标签 8pt、按钮与搜索 pill；底部浮层顶部 20–24pt。</p>
        <div class="radii">
          <div style="border-radius:8px">8pt</div>
          <div style="border-radius:12px">12pt</div>
          <div style="border-radius:16px">16pt</div>
          <div style="border-radius:999px">pill</div>
        </div>
      </div>
      <div class="shape-card">
        <h4>阴影 Shadow</h4><p>只用极轻的暖调阴影制造层级：白卡 0 2 12 rgba(0,0,0,.04)；浮层 0 -2 10；模态 0 8 24。</p>
        <div class="shadows">
          <div style="box-shadow:0 2px 12px rgba(0,0,0,.04)">card</div>
          <div style="box-shadow:0 8px 22px rgba(160,85,40,.13)">floating</div>
          <div style="box-shadow:0 12px 28px rgba(60,30,10,.18)">modal</div>
        </div>
      </div>
      <div class="shape-card">
        <h4>间距 Spacing</h4><p>4pt 基准栅格；页面边距 12pt、卡片内边距 12–16pt、卡片间距 10pt、模块间距 16–24pt。</p>
        <div class="spacing-viz"><span>页边距 12</span><span>卡间距 10</span><span>内边距 14</span><span>模块 20</span></div>
      </div>
    </div>
  </div>
</section>
"""


def kit_card(title: str, sub: str, src: str, demo: str, foot: str, span: bool = False) -> str:
    return f"""
    <div class="kit-card{' span2' if span else ''}">
      <div class="kit-head"><div><h4>{title}</h4><p>{sub}</p></div><span class="kit-src">{src}</span></div>
      {demo}
      <div class="kit-foot">{foot}</div>
    </div>"""


CATS_DEMO = f"""
<div class="demo">
  <div class="phone-panel">
    <div class="zs-search">{icon('search',18,'#B5B5B5',1.8)}<span>情感咨询</span></div>
    <div class="cats">
      {''.join(f'<div class="cat">{icon(ic,24,"#2B2B2B",1.7)}<span>{lb}</span></div>' for ic,lb in [('heart','恋爱情感'),('ring','婚姻家庭'),('sad','情绪压力'),('users','人际关系'),('sprout','个人成长')])}
    </div>
  </div>
</div>"""

BENTO_DEMO = f"""
<div class="demo">
  <div class="phone-panel">
    <div class="bentos">
      <div class="tile bp"><h5>心理咨询</h5><small>近4w咨询师</small><img src="{CROP['bento_pink']}" alt=""></div>
      <div class="tile bv"><h5>情绪自测</h5><small>MBTI测试</small><img src="{CROP['bento_purple']}" alt=""></div>
      <div class="tile bo"><h5>倾诉热线</h5><small>1V1说出你的心事</small><img src="{CROP['bento_orange']}" alt=""></div>
      <div class="tile bb"><h5>心理百科</h5><small>解锁心理密码</small><img src="{CROP['bento_blue']}" alt=""></div>
    </div>
  </div>
</div>"""

COUNSELOR_CARD_DEMO = f"""
<div class="demo">
  <div class="phone-panel">
    <div class="zs-counselor">
      <div class="photo"><img src="{CROP['counselor_photo']}" alt="咨询师照片"><div class="bar"><span>今天17点</span><span>可约</span></div></div>
      <div class="zc-body">
        <div class="zc-name"><b>葛潇潇</b><span class="zc-tag">2023年审</span></div>
        <div class="zc-line">国家三级心理咨询师 | <strong>3219h</strong> 经验 | <strong>1183</strong>条口碑</div>
        <div class="zc-tags"><span class="ztag">成长创伤</span><span class="ztag">情感困惑</span><span class="ztag">情绪焦虑</span></div>
        <div class="zc-foot"><span class="zc-loc">⌖ 济宁市-任城区</span><span class="zc-price">¥200<small>起</small></span></div>
      </div>
    </div>
  </div>
</div>"""

LISTENER_CARD_DEMO = f"""
<div class="demo">
  <div class="phone-panel">
    <div class="zs-listener">
      <div class="lphoto"><img src="{CROP['listener_photo']}" alt="倾听师照片"><span class="online">在线</span></div>
      <div class="zl-body">
        <div class="zl-name"><b>程雪瑶</b><span class="zl-sign">成为你自己的那道光</span></div>
        <div class="zl-stats">100%响应率 <span>|</span> 1183服务人次 <span>|</span> 4.9评分</div>
        <div class="zl-desc">青岛 | 80后 | 本科 | 恋爱冲突 | 亲密关系 | 缺乏安全感 | 恋爱压力 | 成人个体咨询</div>
        <div class="zl-foot"><span class="zl-price">50<small>元/25分钟</small></span><span class="circle-btn">{icon('phone',15,'#fff',2)}</span></div>
      </div>
    </div>
  </div>
</div>"""

TABBAR5 = f"""
<div class="demo">
  <div class="phone-panel">
    <div class="tabbar five">
      <div class="tb on"><span class="ic">{icon('home',17,'#fff',1.9)}</span>首页</div>
      <div class="tb"><span class="ic">{icon('wave',17)}</span>倾诉</div>
      <div class="tb"><span class="ic">{icon('chat',17)}</span>咨询</div>
      <div class="tb"><span class="ic">{icon('msg',17)}</span>消息</div>
      <div class="tb"><span class="ic">{icon('user',17)}</span>我的</div>
    </div>
  </div>
</div>"""

STATS_DEMO = f"""
<div class="demo plain">
  <div class="phone-panel" style="display:grid;gap:10px">
    <div class="stat-card">
      <div class="stat-head blue"><span class="dot">{icon('shield',16,'#4D7CFF',1.9)}</span>咨询数据</div>
      <div class="stat-body">
        <div><div class="rank">NO.101</div><b>0.81%</b><span>首单脱落率</span></div>
        <div><div class="rank gray">无排名</div><b>0.62%</b><span>首单脱落率</span></div>
        <div><div class="rank">NO.101</div><b>0.21%</b><span>首单脱落率</span></div>
      </div>
    </div>
    <div class="stat-card">
      <div class="stat-head orange"><span class="dot">{icon('wallet',16,'#FF7A2F',1.9)}</span>今日预计收益</div>
      <div class="stat-body">
        <div><b>2829</b><span>预计收入(元)</span></div>
        <div><b>4</b><span>咨询数量(单)</span></div>
        <div><b>18</b><span>主页访客(人)</span></div>
      </div>
    </div>
    <div class="quick-grid">
      <div class="quick"><div class="qi o">{icon('wallet',18,'#FF8A3D',1.9)}</div>待付款</div>
      <div class="quick"><div class="qi b">{icon('phone',18,'#4D7CFF',1.9)}</div>待咨询</div>
      <div class="quick"><div class="qi r">{icon('chat',18,'#FF5C5C',1.9)}</div>待评价</div>
      <div class="quick"><div class="qi g">{icon('doc',18,'#2BBE63',1.9)}</div>全部订单</div>
      <div class="quick"><div class="qi p">{icon('user',18,'#A56CFF',1.9)}</div>来访管理</div>
      <div class="quick"><div class="qi y">{icon('doc',18,'#F5A623',1.9)}</div>派单记录</div>
    </div>
  </div>
</div>"""

KIT = f"""
<section class="sec" id="kit">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">06 · UI KIT RECONSTRUCTED FROM MOCKUPS</div>
        <h2>核心 UI Kit：每个组件都能在原稿里找到</h2>
        <p class="sec-lead">组件示例不是“另画一套”，而是按设计图的尺寸、色彩、插图与文案结构还原。下面 12 组覆盖用户端首页、列表、详情、测评与咨询师工作台的主要组件。</p>
      </div>
      <div class="sec-note">交互：静态还原稿（用于核对规范）<br>真实端实现遵循各端原生语言</div>
    </div>
    <div class="kit-grid">
      {kit_card("搜索框 + 筛选胶囊", "首页渐变区白底 pill 搜索框；白底页使用 #F7F7F7 筛选胶囊", "首页2 / 咨询", CATS_DEMO, "高度 <code>36pt</code> · 圆角 <code>pill</code> · 左图标 <code>16pt</code> · 占位字 <code>14pt #999</code>；分类图标 <code>24pt / 1.6pt 线宽</code>，5 列均分。", span=True)}
      {kit_card("2×2 彩色金刚区", "四张渐变卡片 + 3D 暖调插画，还原首页主视觉入口", "首页2 / 首页2-2", BENTO_DEMO, "卡片圆角 <code>12pt</code>、间距 <code>10pt</code>；标题 <code>17pt/800 白字</code>，副标题 <code>11pt/600 rgba(255,255,255,.92)</code>；渐变取原稿像素：粉 <code>#FF7DC2→#FF92D4</code>、紫 <code>#9387FF→#B19BFF</code>、橙 <code>#FFA647→#FFBC4C</code>、蓝 <code>#5395FF→#8DB9FF</code>。", span=True)}
      {kit_card("咨询指南描边条", "首页与咨询列表页顶部的固定引导组件", "首页2 / 咨询", f'<div class="demo"><div class="phone-panel"><div class="guide-bar"><img src="{CROP["guide_icon"]}" alt=""><b>咨询指南</b><span>什么样的咨询师适合我？</span>{icon("chevron",15,"#BDBDBD",2)}</div></div></div>', "白底 + <code>1px #FFCFAE</code> 描边、圆角 <code>12pt</code>、高 <code>42pt</code>；标签 <code>13pt/800 #E36D22</code>；问题 <code>13.5pt #2D2D2D</code>。")}
      {kit_card("咨询师横卡", "图片在左、信息在右；数据行 + 擅长标签 + 底部价格", "咨询 / 咨询-2", COUNSELOR_CARD_DEMO, "卡片圆角 <code>14pt</code>、阴影 <code>0 6 18 rgba(0,0,0,.07)</code>；左图 <code>106×126pt</code>，姓名 <code>16pt/800</code>，数据行 <code>10.5pt</code>，擅长标签橙描边 pill，价格红 <code>16pt/800</code>。")}
      {kit_card("倾诉师横卡", "左上在线/忙碌角标 + 蓝色签名 + 橙色数据行 + 圆形拨打钮", "倾诉 / 倾诉-2", LISTENER_CARD_DEMO, "左图 <code>104×126pt</code>；在线角标白底橙字；签名蓝 <code>#2E86FF</code> 描边 pill；数据行橙色 <code>700</code>；拨打按钮 <code>28pt</code> 圆形，在线用橙、忙碌用红。")}
      {kit_card("标签 / 徽标家族", "年审、擅长、签名、在线、忙碌、价格与未读数字", "咨询 / 倾诉 / 消息", f'''<div class="demo plain"><div class="phone-panel" style="display:grid;gap:14px"><div class="tag-row"><span class="ztag">成长创伤</span><span class="ztag">情感困惑</span><span class="ztag">情绪焦虑</span><span class="zc-tag">2023年审</span></div><div class="tag-row"><span class="ztag blue">成为你自己的那道光</span><span class="ztag solid">在线</span><span class="ztag red">忙碌中</span><span class="ztag">¥200起</span></div><div class="tag-row"><span style="position:relative;display:inline-grid;place-items:center;width:28px;height:28px;border-radius:50%;background:#FFEEF4;color:#FF6EB4">{icon('msg',16,'#FF6EB4',1.8)}<b style="position:absolute;right:-4px;top:-4px;background:#FF3444;color:#fff;border-radius:99px;font-size:8px;padding:1px 5px;border:1.5px solid #fff">3</b></span><span style="font-size:12px;color:#777">数字徽标：高 <code>16pt</code>，红底白字 10pt，超出显示 99+</span></div></div></div>''', "年审 <code>4pt</code> 小圆角；擅长/签名 <code>pill</code>；在线/忙碌用语义色；徽标 <code>#FF3444</code> 底白字，必须带数字。")}
      {kit_card("按钮家族", "主按钮、次按钮、深色按钮、双拼吸底栏", "登录 / 详情 / 倾诉下单", f'''<div class="demo"><div class="phone-panel" style="display:grid;gap:11px"><button class="zb primary" style="border:0;font-family:inherit;width:100%">本机号码一键登录</button><div style="display:flex;gap:8px"><button class="zb outline" style="border-width:1px;background:#fff;font-family:inherit;flex:1">上一题</button><button class="zb primary" style="border:0;font-family:inherit;flex:1">下一题</button></div><div class="split"><div class="s1">♡ 先聊聊</div><div class="s2">立即预约咨询</div></div></div></div>''', "主按钮 <code>46pt</code> 高、<code>pill</code>、<code>#FF883D</code> 白字 <code>16pt/700</code>；双拼栏左 <code>42% #2B2B2B</code> + 右 <code>#FF883D</code>，整体 <code>pill</code>。", span=True)}
      {kit_card("底部 TabBar（5 项 / 4 项）", "用户端 5 项；咨询师端 4 项；选中橙色实心 + 白图标", "首页2 / 咨询师首页", TABBAR5, "高 <code>50pt + 安全区</code>；图标 <code>24pt</code>；文字 <code>10pt</code>；选中 <code>#FF883D</code> 实心圆角底 + 白图标，未选中 <code>#8A8A8A</code> 线框。", span=True)}
      {kit_card("咨询师数据卡 + 收益卡", "浅蓝 / 浅橙标题条 + 3 列等宽指标", "咨询师首页", STATS_DEMO, "卡片圆角 <code>16pt</code>；标题条 <code>#F1F6FF</code> / <code>#FFF8F4</code>；指标数值 <code>22pt/800</code>、大数字 <code>26pt/800</code>、副标题 <code>10–11pt #8C8C8C</code>。", span=True)}
      {kit_card("测评选项", "两个状态的胶囊选项，选中有浅橙底与橙色实心圆", "在线心理测评 / 测试题", f'''<div class="demo"><div class="phone-panel" style="display:grid;gap:9px"><div class="opt on"><span class="radio"></span>不</div><div class="opt"><span class="radio"></span>偶尔</div><div class="opt"><span class="radio"></span>经常</div></div></div>''', "高约 <code>46pt</code>、圆角 <code>pill</code>；选中 <code>#FFF7F1</code> 底 + <code>#FAB484</code> 描边，未选中白底 <code>#EEEEEE</code> 描边；整行可点。")}
      {kit_card("消息列表行", "系统通知、客服消息、会话行与未读数字", "消息 / 消息-2", f'''<div class="demo plain"><div class="phone-panel" style="display:grid;gap:8px"><div class="msg-row"><span class="av o">{icon('bell',17,'#FF883D',1.8)}</span><div class="tx"><b>服务通知</b><span>您有一新的订单信息</span></div><time>01月25日</time></div><div class="msg-row"><span class="av b">{icon('headset',17,'#4A90E2',1.8)}</span><div class="tx"><b>客服消息</b><span>暂无新的客服消息</span></div><time>01月25日</time></div><div class="msg-row"><span class="av p">{icon('msg',17,'#FF6EB4',1.8)}</span><div class="tx"><b>刘亦菲</b><span>你好，请问有什么可以帮助您？</span></div><time>01月25日</time></div></div></div>''', "行高约 <code>56pt</code>；左侧 <code>34pt</code> 圆形头像/图标底；标题 <code>13pt/700</code>，预览 <code>10.5pt #999</code>；右侧时间 <code>10pt #B0B0B0</code>；未读 <code>#FF3444</code>。")}
    </div>
  </div>
</section>
"""


def gallery_cards() -> str:
    parts = []
    for i, s in enumerate(SHEETS, 1):
        end = s["end"]
        names = [Path(f).name.replace("心理咨询", "").replace(".png", "") for f in s["files"]]
        preview = " · ".join(names[:4]) + (" 等" if len(names) > 4 else "")
        parts.append(f"""
        <article class="sheet" data-end="{end}">
          <div class="img" data-lightbox="{s['url']}">
            <img src="{s['url']}" alt="{s['title']} 设计图册 {i}" loading="lazy">
            <span class="zoom">点击放大</span>
          </div>
          <div class="sheet-meta"><h4>{s['title']}</h4><span>{s['count']} 页</span></div>
          <p>{preview}</p>
        </article>""")
    return "".join(parts)


GALLERY = f"""
<section class="sec peach" id="gallery">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">07 · FULL MOCKUP GALLERY</div>
        <h2>全量页面设计图：3 端 {TOTAL} 张，逐页归档</h2>
        <p class="sec-lead">按端与模块分为 {len(SHEETS)} 组图册，每册 10 页（末组 5 页）。点击任意图册可放大查看单页与文件名。原图位于项目根目录 <code>智善心理/</code>。</p>
      </div>
      <div class="sec-note">App 91 张 · 小程序 71 张 · 咨询师端 93 张<br>共 {TOTAL} 张页面设计图</div>
    </div>
    <div class="filters" id="filters">
      <button class="filter active" data-filter="all">全部 <em>{TOTAL}</em></button>
      <button class="filter" data-filter="用户端（app）">用户端 App <em>91</em></button>
      <button class="filter" data-filter="用户端（小程序）">用户端小程序 <em>71</em></button>
      <button class="filter" data-filter="咨询师端">咨询师端 <em>93</em></button>
    </div>
    <div class="gallery" id="galleryGrid">{gallery_cards()}</div>
  </div>
</section>
"""

MULTI = f"""
<section class="sec" id="multi">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">08 · NATIVE PLATFORMS &amp; ADMIN</div>
        <h2>同一套品牌语言，不同的原生承载</h2>
        <p class="sec-lead">设计图来自用户端 App、用户端小程序与咨询师端；规范同时给出五端原生 Token 与组件命名，运营管理端沿用图灵后台骨架并接入品牌 Token。</p>
      </div>
    </div>
    <div class="end-grid">
      <div class="end-card"><div class="num">01</div><h4>用户端 App</h4><p>iOS SwiftUI / Android Compose / HarmonyOS ArkUI 原生开发。按设计图还原暖桃首页、金刚区、咨询/倾诉列表、测评与消息。</p><div class="tags">{chip("5 项 TabBar")}{chip("导航 44pt")}{chip("触控 44pt")}</div></div>
      <div class="end-card"><div class="num">02</div><h4>微信小程序</h4><p>原生 WXML + WXSS + TypeScript（不用 uni-app）。首页、倾诉、咨询、消息、我的 5 个 Tab，避让胶囊与底部安全区。</p><div class="tags">{chip("5 项 TabBar")}{chip("rpx = pt×2")}{chip("原生组件")}</div></div>
      <div class="end-card"><div class="num">03</div><h4>咨询师端</h4><p>iOS / Android / HarmonyOS 原生。白底高效工作台：浅蓝/浅橙数据卡、3×2 快捷入口、日程、来访与钱包。</p><div class="tags">{chip("4 项 TabBar")}{chip("数据卡")}{chip("3×2 入口")}</div></div>
      <div class="end-card"><div class="num">04</div><h4>运营管理端 Web</h4><p>Vue 3 + Ant Design Vue + vxe-table（图灵标准）。白底高信息密度，品牌橙用于主操作与激活态。</p><div class="tags">{chip("侧边栏 224px")}{chip("表格 44px")}{chip("AntD Token")}</div></div>
    </div>
    <div class="admin-frame">
      <div class="bar"><i></i><i></i><i></i></div>
      <img src="{KEY['admin']}" alt="运营管理端工作台截图" loading="lazy">
    </div>
  </div>
</section>
"""

DOCS = """
<section class="sec peach" id="docs">
  <div class="wrap">
    <div class="sec-head">
      <div>
        <div class="eyebrow">09 · SPEC DOCUMENTS &amp; VERIFICATION</div>
        <h2>文档、Token、校验脚本同步到 v2.2.0</h2>
        <p class="sec-lead">设计系统五份规范、Token 源和五端代码文件全部更新：新增“设计图基准”章节与三页原稿拆解，金刚区与渐变 Token 按设计图像素校准。</p>
      </div>
      <div class="sec-note">版本：v2.2.0 · 2026-12-29<br>来源：智善心理/ 255 张设计图</div>
    </div>
    <div class="docs-grid">
      <div class="doc-card"><b>01 品牌与视觉设计系统</b><span>品牌内核、官方 Logo、设计图取色、字体、圆角、阴影、图标与插画</span></div>
      <div class="doc-card"><b>02 多端差异化适配规范</b><span>五端原生基线、安全区、信息架构、Token 映射与 Logo 适配</span></div>
      <div class="doc-card"><b>03 前端 UI Kit 组件库规范</b><span>34 个组件清单、按钮、标签、搜索、金刚区、咨询师卡、TabBar</span></div>
      <div class="doc-card"><b>04 运营管理端 UI Kit 规范</b><span>图灵后台布局、AntD / vxe-table Token、业务页面结构</span></div>
      <div class="doc-card"><b>05 设计系统治理与验收规范</b><span>资产门禁、设计图覆盖率、EVD 证据与版本记录</span></div>
    </div>
    <div class="verify-box">
<span class="ok">DESIGN_SYSTEM_VERIFY_PASS</span>: checks=<b>300+</b> docs=5 logos=3 icons=16 mini_components=6 mockups=<b>255</b><br>
<span class="ok">TOKEN_CONSISTENCY_PASS</span>: diff=0 platforms=SwiftUI,Android,HarmonyOS,MiniProgram,WebCSS<br>
<span class="ok">DOC_BASELINE_PASS</span> · <span class="ok">API_CONTRACT_PASS</span> · check_matrix 332 行 0 警告<br>
版本记录：v2.2.0 | 2026-12-29 | 以 255 张设计图为基准重构展示页、校准金刚区/渐变 Token、补充原稿拆解与组件还原
    </div>
  </div>
</section>
"""

FOOTER = f"""
<footer>
  <div class="wrap">
    <div class="f-brand">{LOGO_SVG}<span>智善心理在线 · 品牌设计系统 v2.2.0</span></div>
    <p>以项目 <code>智善心理/</code> 255 张页面设计图为唯一视觉基准 · 用专业与温暖，守护每一份情绪</p>
  </div>
</footer>
<div class="lightbox" id="lightbox"><span class="close" aria-label="关闭">×</span><img id="lightboxImg" src="{SHEETS[0]['url']}" alt="设计图放大预览"></div>
<script>
(function(){{
  // hotspots <-> spec items
  document.querySelectorAll('.break-row').forEach(function(row){{
    var items = row.querySelectorAll('.spec-item');
    var dots = row.querySelectorAll('.hotspot');
    function setActive(n){{
      items.forEach(function(it){{ it.classList.toggle('active', it.dataset.n === n); }});
      dots.forEach(function(d){{ d.classList.toggle('active', d.dataset.n === n); }});
    }}
    items.forEach(function(it){{
      it.addEventListener('click', function(){{ setActive(it.dataset.n); }});
      it.addEventListener('mouseenter', function(){{ setActive(it.dataset.n); }});
    }});
    dots.forEach(function(d){{
      d.addEventListener('click', function(){{ setActive(d.dataset.n); }});
    }});
  }});
  // gallery filters
  var filters = document.querySelectorAll('.filter');
  var sheets = document.querySelectorAll('.sheet');
  filters.forEach(function(btn){{
    btn.addEventListener('click', function(){{
      filters.forEach(function(b){{ b.classList.remove('active'); }});
      btn.classList.add('active');
      var f = btn.dataset.filter;
      sheets.forEach(function(s){{ s.style.display = (f === 'all' || s.dataset.end === f) ? '' : 'none'; }});
    }});
  }});
  // lightbox
  var lb = document.getElementById('lightbox');
  var lbImg = document.getElementById('lightboxImg');
  document.querySelectorAll('[data-lightbox]').forEach(function(el){{
    el.addEventListener('click', function(){{
      lbImg.src = el.dataset.lightbox; lb.classList.add('open');
    }});
  }});
  function closeLb(){{ lb.classList.remove('open'); lbImg.removeAttribute('src'); }}
  lb.addEventListener('click', closeLb);
  document.addEventListener('keydown', function(e){{ if(e.key === 'Escape') closeLb(); }});
}})();
</script>
"""

HTML = f"""<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>智善心理在线 · 品牌设计系统 & UI Kit v2.2（以设计图为准）</title>
<style>{CSS}</style>
</head>
<body>
{TOPNAV}
{HERO}
{GROUND}
{BREAKDOWN}
{COLORS}
{TYPE_SEC}
{SHAPE_SEC}
{KIT}
{GALLERY}
{MULTI}
{DOCS}
{FOOTER}
</body>
</html>
"""

OUT.write_text(HTML, encoding="utf-8")
print(f"WROTE {OUT.relative_to(ROOT)} ({OUT.stat().st_size/1024:.1f} KB), sheets={len(SHEETS)}, total_mockups={TOTAL}")