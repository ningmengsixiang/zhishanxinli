/**
 * 智善心理在线 — HarmonyOS (ArkTS / ArkUI) Design Tokens v2.3.0
 * 与 tokens_and_code/design-tokens.json 逐项一致。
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
  static readonly GRADIENT_START: string = '#FFE1CB';
  static readonly GRADIENT_MID: string = '#FFEFE3';
  static readonly PAGE_BG: string = '#FFFFFF';
  static readonly PAGE_MUTED_BG: string = '#FAFAFA';
  static readonly CARD_BG: string = '#FFFFFF';
  static readonly INPUT_BG: string = '#F7F7F7';
  static readonly DARK_ACTION: string = '#2B2B2B';
  static readonly COUNSELOR_DATA: string = '#F1F6FF';
  static readonly COUNSELOR_EARNINGS: string = '#FFF8F4';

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
  static readonly WORK_ONLINE: string = '#55CD79';

  // 状态色
  static readonly FOCUS_RING: string = '#FF883D';
  static readonly PRIMARY_ACCESSIBLE: string = '#BD5514';
  static readonly HOVER_BG: string = '#FFF7F1';
  static readonly PRESSED_BG: string = '#FFEFE3';
  static readonly SELECTED_BG: string = '#FFF7F1';
  static readonly DISABLED_BG: string = '#F0F0F0';
  static readonly DISABLED_TEXT: string = '#B3B3B3';
  static readonly SKELETON: string = '#F0F0F0';
  static readonly SKELETON_HIGHLIGHT: string = '#F7F7F7';
  static readonly INFO_BG: string = '#EBF4FF';
  static readonly SUCCESS_BG: string = '#EAF9EE';
  static readonly WARNING_BG: string = '#FFF5E8';
  static readonly ERROR_BG: string = '#FFECEE';
  static readonly CHART_1: string = '#FF883D';
  static readonly CHART_2: string = '#4A90E2';
  static readonly CHART_3: string = '#34C759';
  static readonly CHART_4: string = '#E3B64A';
  static readonly CHART_5: string = '#9387FF';
  static readonly CHART_6: string = '#FF7DC2';

  // 金刚区渐变（Bento，仅用户端首页）
  static readonly BENTO_CONSULT_START: string = '#FF7DC2';
  static readonly BENTO_CONSULT_END: string = '#FF92D4';
  static readonly BENTO_TEST_START: string = '#9387FF';
  static readonly BENTO_TEST_END: string = '#B19BFF';
  static readonly BENTO_HOTLINE_START: string = '#FFA647';
  static readonly BENTO_HOTLINE_END: string = '#FFBC4C';
  static readonly BENTO_WIKI_START: string = '#5395FF';
  static readonly BENTO_WIKI_END: string = '#8DB9FF';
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
  static readonly FONT_PRICE: number = 18;
}

export class ZsSizes {
  static readonly TOUCH_TARGET: number = 44;
  static readonly CONTROL_SM: number = 32;
  static readonly CONTROL_MD: number = 40;
  static readonly CONTROL_LG: number = 46;
  static readonly NAV_BAR: number = 44;
  static readonly TAB_BAR: number = 50;
  static readonly ADMIN_SIDEBAR: number = 224;
  static readonly CONTENT_MAX_WIDTH: number = 1440;
}

export class ZsIcon {
  static readonly SIZE_SM: number = 16;
  static readonly SIZE_MD: number = 20;
  static readonly SIZE_LG: number = 24;
  static readonly SIZE_XL: number = 32;
  static readonly STROKE_WIDTH: number = 1.5;
}

export class ZsShadow {
  static readonly CARD_X: number = 0;
  static readonly CARD_Y: number = 2;
  static readonly CARD_BLUR: number = 12;
  static readonly CARD_OPACITY: number = 0.04;
  static readonly FLOATING_Y: number = -2;
  static readonly FLOATING_BLUR: number = 10;
  static readonly FLOATING_OPACITY: number = 0.05;
  static readonly MODAL_Y: number = 8;
  static readonly MODAL_BLUR: number = 24;
  static readonly MODAL_OPACITY: number = 0.12;
  static readonly FOCUS_SPREAD: number = 3;
  static readonly FOCUS_OPACITY: number = 0.35;
}

export class ZsMotion {
  static readonly DURATION_FAST: number = 120;
  static readonly DURATION_BASE: number = 200;
  static readonly DURATION_SLOW: number = 300;
  static readonly EASING_STANDARD: string = 'cubic-bezier(0.2, 0, 0, 1)';
  static readonly EASING_EXIT: string = 'cubic-bezier(0.4, 0, 1, 1)';
}

export class ZsOpacity {
  static readonly DISABLED: number = 0.45;
  static readonly PRESSED: number = 0.12;
  static readonly BACKDROP: number = 0.45;
  static readonly WATERMARK: number = 0.08;
}

export class ZsZIndex {
  static readonly BASE: number = 0;
  static readonly STICKY: number = 10;
  static readonly HEADER: number = 20;
  static readonly TABBAR: number = 30;
  static readonly OVERLAY: number = 100;
  static readonly MODAL: number = 200;
  static readonly TOAST: number = 300;
}

export class ZsBreakpoints {
  static readonly SM: number = 640;
  static readonly MD: number = 768;
  static readonly LG: number = 1024;
  static readonly XL: number = 1280;
}

export function zsCardShadow(): object {
  return {
    radius: ZsShadow.CARD_BLUR,
    color: 'rgba(0, 0, 0, 0.04)',
    offsetX: ZsShadow.CARD_X,
    offsetY: ZsShadow.CARD_Y,
  };
}

export function zsPrimaryButtonStyle(): object {
  return {
    height: ZsSizes.CONTROL_LG,
    borderRadius: ZsDimens.RADIUS_PILL,
    fontSize: ZsDimens.FONT_H3,
    fontWeight: 600,
    fontColor: '#FFFFFF',
    backgroundColor: ZsColors.PRIMARY,
  };
}

export function zsAccessibleButtonStyle(): object {
  return {
    height: ZsSizes.CONTROL_LG,
    borderRadius: ZsDimens.RADIUS_PILL,
    fontSize: ZsDimens.FONT_H3,
    fontWeight: 600,
    fontColor: '#FFFFFF',
    backgroundColor: ZsColors.PRIMARY_ACCESSIBLE,
  };
}