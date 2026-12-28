/**
 * 智善心理在线 — HarmonyOS (ArkTS / ArkUI) Design Tokens
 */

export class ZsColors {
  // 品牌色
  static readonly PRIMARY: string = '#FF883D';
  static readonly PRIMARY_PRESSED: string = '#E6732B';
  static readonly PRIMARY_DEEP: string = '#E3782E';
  static readonly PRIMARY_SOFT: string = '#EA9460';
  static readonly GOLD: string = '#E3B64A';
  static readonly TINT_BG: string = '#FFF7F1';
  static readonly TINT_BORDER: string = '#FAB484';

  // 背景色
  static readonly GRADIENT_START: string = '#FFE3CE';
  static readonly GRADIENT_MID: string = '#FFEFE4';
  static readonly PAGE_BG: string = '#FFFFFF';
  static readonly PAGE_MUTED_BG: string = '#FAFAFA';
  static readonly CARD_BG: string = '#FFFFFF';
  static readonly INPUT_BG: string = '#F7F7F7';
  static readonly DARK_ACTION: string = '#2B2B2B';

  // 文字与边框
  static readonly TEXT_PRIMARY: string = '#1E1F23';
  static readonly TEXT_BODY: string = '#333333';
  static readonly TEXT_SECONDARY: string = '#666666';
  static readonly TEXT_TERTIARY: string = '#999999';
  static readonly DIVIDER: string = '#F0F0F0';
  static readonly BORDER_CARD: string = '#EEEEEE';

  // 语义色
  static readonly PRICE_RED: string = '#FF3444';
  static readonly SUCCESS: string = '#34C759';
  static readonly INFO: string = '#4A90E2';
  static readonly WARNING: string = '#FF9F43';

  // 金刚区渐变（Bento，仅用户端首页）
  static readonly BENTO_CONSULT_START: string = '#FF6EB4';
  static readonly BENTO_CONSULT_END: string = '#FF9AD0';
  static readonly BENTO_TEST_START: string = '#7C6DFF';
  static readonly BENTO_TEST_END: string = '#A79BFF';
  static readonly BENTO_HOTLINE_START: string = '#FFA238';
  static readonly BENTO_HOTLINE_END: string = '#FFC36B';
  static readonly BENTO_WIKI_START: string = '#52A6FF';
  static readonly BENTO_WIKI_END: string = '#8AC5FF';
}

export class ZsDimens {
  // 间距 (vp)
  static readonly SPACE_XS: number = 4;
  static readonly SPACE_SM: number = 8;
  static readonly SPACE_MD: number = 12;
  static readonly SPACE_LG: number = 16;
  static readonly SPACE_XL: number = 20;
  static readonly SPACE_XXL: number = 24;

  // 圆角 (vp)
  static readonly RADIUS_XS: number = 4;
  static readonly RADIUS_SM: number = 8;
  static readonly RADIUS_MD: number = 12;
  static readonly RADIUS_LG: number = 16;
  static readonly RADIUS_PILL: number = 9999;

  // 字号 (fp)
  static readonly FONT_DISPLAY: number = 26;
  static readonly FONT_H1: number = 20;
  static readonly FONT_H2: number = 18;
  static readonly FONT_H3: number = 16;
  static readonly FONT_BODY: number = 14;
  static readonly FONT_SUB: number = 12;
  static readonly FONT_CAPTION: number = 11;
}

@Styles
export function zsCardStyle() {
  .backgroundColor(ZsColors.PAGE_BG)
  .borderRadius(ZsDimens.RADIUS_MD)
  .padding(ZsDimens.SPACE_LG)
  .shadow({
    radius: 12,
    color: 'rgba(0, 0, 0, 0.04)',
    offsetX: 0,
    offsetY: 2
  })
}

@Extend(Button)
export function zsPrimaryButtonStyle() {
  .type(ButtonType.Capsule)
  .backgroundColor(ZsColors.PRIMARY)
  .fontColor(Color.White)
  .fontSize(ZsDimens.FONT_H3)
  .fontWeight(FontWeight.Medium)
  .height(46)
}

// bento tokens 已同步为 ZsColors.BENTO_* 常量（与 design-tokens.json 一致）
