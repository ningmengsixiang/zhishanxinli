/**
 * 智善心理在线 — HarmonyOS 原生 UI Kit（ArkTS / ArkUI）v2.3.0
 * 技术栈：ArkUI 声明式组件 + ZsTokens（全部颜色 / 字号 / 间距来自 Token）。
 * 组件覆盖：按钮 / 标签 / 卡片 / 价格 / 搜索 / 导航 / TabBar / 七状态 / 测评选项 /
 * 咨询师与倾诉师横卡 / 保障条 / 首页金刚区与分类 / 工作台数据卡与 3×2 快捷入口 /
 * 订单卡 / 输入框 / 开关行 / 分段 Tabs / 聊天气泡。
 */
import { ZsColors, ZsDimens, ZsOpacity, ZsSizes } from './ZhishanTokens';

export enum ZsTagType { Specialty, Verified, Signature, Success, Warning, Danger, Info }
export enum ZsStatusKind { Loading, Empty, Error, Forbidden, Submitting, Success, Readonly }
export enum ZsButtonVariant { Primary, Outline, Dark, Ghost, Link }

export interface ZsTabItem {
  title: string;
  glyph: string;
}

export interface ZsBentoItem {
  title: string;
  subtitle: string;
  startColor: string;
  endColor: string;
  glyph: string;
}

export interface ZsQuickItem {
  title: string;
  glyph: string;
  tint: string;
  bg: string;
}

export interface ZsDataMetric {
  value: string;
  title: string;
  subtitle?: string;
}

const ZS_CARD_GAP: number = 10;

@Component
export struct ZsPrimaryButton {
  @Prop title: string = '';
  @Prop enabled: boolean = true;
  @Prop loading: boolean = false;
  @Prop accessible: boolean = false;
  onClick: () => void = () => {};

  build() {
    Button(this.loading ? `处理中…` : this.title)
      .height(ZsSizes.CONTROL_LG)
      .width('100%')
      .fontSize(ZsDimens.FONT_H3)
      .fontWeight(FontWeight.Bold)
      .fontColor(Color.White)
      .backgroundColor(this.accessible ? ZsColors.PRIMARY_ACCESSIBLE : ZsColors.PRIMARY)
      .borderRadius(ZsDimens.RADIUS_PILL)
      .opacity(this.enabled && !this.loading ? 1 : ZsOpacity.DISABLED)
      .enabled(this.enabled && !this.loading)
      .onClick(() => this.onClick())
  }
}

@Component
export struct ZsOutlineButton {
  @Prop title: string = '';
  @Prop enabled: boolean = true;
  onClick: () => void = () => {};

  build() {
    Button(this.title)
      .height(ZsSizes.CONTROL_LG)
      .width('100%')
      .fontSize(ZsDimens.FONT_H3)
      .fontWeight(FontWeight.Medium)
      .fontColor(ZsColors.PRIMARY)
      .backgroundColor(ZsColors.PAGE_BG)
      .border({ width: 1, color: ZsColors.PRIMARY, radius: ZsDimens.RADIUS_PILL })
      .borderRadius(ZsDimens.RADIUS_PILL)
      .opacity(this.enabled ? 1 : ZsOpacity.DISABLED)
      .enabled(this.enabled)
      .onClick(() => this.onClick())
  }
}

/** 通用按钮：支持 primary / outline / dark / ghost / link 变体。 */
@Component
export struct ZsButton {
  @Prop title: string = '';
  @Prop variant: ZsButtonVariant = ZsButtonVariant.Primary;
  @Prop enabled: boolean = true;
  onClick: () => void = () => {};

  private fg(): string {
    if (this.variant === ZsButtonVariant.Outline) return ZsColors.PRIMARY;
    if (this.variant === ZsButtonVariant.Ghost) return ZsColors.TEXT_PRIMARY;
    if (this.variant === ZsButtonVariant.Link) return ZsColors.INFO;
    return '#FFFFFF';
  }

  private bg(): string {
    if (this.variant === ZsButtonVariant.Dark) return ZsColors.DARK_ACTION;
    if (this.variant === ZsButtonVariant.Ghost || this.variant === ZsButtonVariant.Outline || this.variant === ZsButtonVariant.Link) return ZsColors.PAGE_BG;
    return ZsColors.PRIMARY;
  }

  build() {
    Button(this.title)
      .height(this.variant === ZsButtonVariant.Ghost ? ZsSizes.CONTROL_SM : ZsSizes.CONTROL_LG)
      .width('100%')
      .fontSize(this.variant === ZsButtonVariant.Link ? ZsDimens.FONT_BODY : ZsDimens.FONT_H3)
      .fontWeight(FontWeight.Medium)
      .fontColor(this.fg())
      .backgroundColor(this.bg())
      .border({ width: this.variant === ZsButtonVariant.Ghost || this.variant === ZsButtonVariant.Outline ? 1 : 0,
        color: this.variant === ZsButtonVariant.Ghost ? ZsColors.BORDER_CARD : ZsColors.PRIMARY, radius: ZsDimens.RADIUS_PILL })
      .borderRadius(ZsDimens.RADIUS_PILL)
      .opacity(this.enabled ? 1 : ZsOpacity.DISABLED)
      .enabled(this.enabled)
      .onClick(() => this.onClick())
  }
}

/** 双拼吸底栏：左 42% 深色 + 右 58% 品牌橙。 */
@Component
export struct ZsSplitActionBar {
  @Prop leadingTitle: string = '先聊聊';
  @Prop trailingTitle: string = '去预约';
  onLeading: () => void = () => {};
  onTrailing: () => void = () => {};

  build() {
    Row() {
      Button(this.leadingTitle)
        .layoutWeight(42)
        .height(ZsSizes.CONTROL_LG)
        .fontSize(ZsDimens.FONT_H3)
        .fontColor('#FFFFFF')
        .backgroundColor(ZsColors.DARK_ACTION)
        .borderRadius(0)
        .onClick(() => this.onLeading())
      Button(this.trailingTitle)
        .layoutWeight(58)
        .height(ZsSizes.CONTROL_LG)
        .fontSize(ZsDimens.FONT_H3)
        .fontColor('#FFFFFF')
        .backgroundColor(ZsColors.PRIMARY)
        .borderRadius(0)
        .onClick(() => this.onTrailing())
    }
    .width('100%')
    .height(ZsSizes.CONTROL_LG)
    .borderRadius(ZsDimens.RADIUS_PILL)
    .clip(true)
  }
}

@Component
export struct ZsTag {
  @Prop text: string = '';
  @Prop type: ZsTagType = ZsTagType.Specialty;

  private fgColor(): string {
    switch (this.type) {
      case ZsTagType.Signature:
      case ZsTagType.Info:
        return ZsColors.INFO;
      case ZsTagType.Success:
        return ZsColors.SUCCESS;
      case ZsTagType.Warning:
        return ZsColors.WARNING;
      case ZsTagType.Danger:
        return ZsColors.PRICE_RED;
      default:
        return ZsColors.PRIMARY;
    }
  }

  private bgColor(): string {
    switch (this.type) {
      case ZsTagType.Verified:
        return ZsColors.TINT_BG;
      case ZsTagType.Signature:
      case ZsTagType.Info:
        return ZsColors.INFO_BG;
      case ZsTagType.Success:
        return ZsColors.SUCCESS_BG;
      case ZsTagType.Warning:
        return ZsColors.WARNING_BG;
      case ZsTagType.Danger:
        return ZsColors.ERROR_BG;
      default:
        return ZsColors.PAGE_BG;
    }
  }

  build() {
    Text(this.text)
      .fontSize(ZsDimens.FONT_CAPTION)
      .fontColor(this.fgColor())
      .padding({ left: ZsDimens.SPACE_SM, right: ZsDimens.SPACE_SM, top: 3, bottom: 3 })
      .backgroundColor(this.bgColor())
      .borderRadius(this.type === ZsTagType.Verified ? ZsDimens.RADIUS_XS : ZsDimens.RADIUS_PILL)
      .border({ width: 0.5, color: this.fgColor(), radius: this.type === ZsTagType.Verified ? ZsDimens.RADIUS_XS : ZsDimens.RADIUS_PILL })
  }
}

@Component
export struct ZsBadge {
  @Prop count: number = 0;

  build() {
    if (this.count > 0) {
      Text(this.count > 99 ? '99+' : `${this.count}`)
        .fontSize(10)
        .fontColor('#FFFFFF')
        .padding({ left: 4, right: 4, top: 1, bottom: 1 })
        .constraintSize({ minWidth: 16, minHeight: 16 })
        .textAlign(TextAlign.Center)
        .backgroundColor(ZsColors.PRICE_RED)
        .borderRadius(8)
    }
  }
}

@Component
export struct ZsPriceText {
  @Prop amount: string = '0';
  @Prop suffix: string = '起';

  build() {
    Row() {
      if (this.amount === '0' || this.amount === '0.00') {
        Text('免费').fontSize(ZsDimens.FONT_PRICE).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRICE_RED)
      } else {
        Text(`¥${this.amount}`).fontSize(ZsDimens.FONT_PRICE).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRICE_RED)
        if (this.suffix.length > 0) {
          Text(this.suffix).fontSize(ZsDimens.FONT_CAPTION).fontColor(ZsColors.PRICE_RED).margin({ left: 1 })
        }
      }
    }
    .alignItems(VerticalAlign.Bottom)
  }
}

@Component
export struct ZsCard {
  @BuilderParam content: () => void = this.emptyBuilder;

  @Builder
  emptyBuilder() {}

  build() {
    Column() {
      this.content()
    }
    .width('100%')
    .padding(ZsDimens.SPACE_LG)
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_MD)
    .shadow({ radius: 12, color: 'rgba(0, 0, 0, 0.04)', offsetX: 0, offsetY: 2 })
  }
}

@Component
export struct ZsSearchBar {
  @Prop placeholder: string = '搜索咨询师、倾诉师、内容';
  @Prop onGradient: boolean = false;
  @Link value: string;
  onSearch: (value: string) => void = () => {};

  build() {
    Row({ space: ZsDimens.SPACE_SM }) {
      Text('⌕').fontSize(18).fontColor(ZsColors.TEXT_TERTIARY)
      TextInput({ placeholder: this.placeholder, text: this.value })
        .layoutWeight(1)
        .height(36)
        .fontSize(ZsDimens.FONT_BODY)
        .fontColor(ZsColors.TEXT_PRIMARY)
        .placeholderColor(ZsColors.TEXT_TERTIARY)
        .backgroundColor(Color.Transparent)
        .padding(0)
        .onChange((value: string) => { this.value = value; })
        .onSubmit(() => this.onSearch(this.value))
    }
    .width('100%')
    .height(36)
    .padding({ left: ZsDimens.SPACE_MD, right: ZsDimens.SPACE_MD })
    .backgroundColor(this.onGradient ? ZsColors.PAGE_BG : ZsColors.INPUT_BG)
    .borderRadius(ZsDimens.RADIUS_PILL)
  }
}

@Component
export struct ZsNavBar {
  @Prop title: string = '';
  @Prop showBack: boolean = true;
  onBack: () => void = () => {};

  build() {
    Row() {
      if (this.showBack) {
        Text('‹')
          .width(ZsSizes.TOUCH_TARGET)
          .height(ZsSizes.TOUCH_TARGET)
          .fontSize(30)
          .textAlign(TextAlign.Center)
          .fontColor(ZsColors.TEXT_PRIMARY)
          .onClick(() => this.onBack())
      }
      Text(this.title)
        .layoutWeight(1)
        .textAlign(TextAlign.Center)
        .fontSize(ZsDimens.FONT_H3)
        .fontWeight(FontWeight.Bold)
        .fontColor(ZsColors.TEXT_PRIMARY)
      Blank().width(ZsSizes.TOUCH_TARGET)
    }
    .width('100%')
    .height(ZsSizes.NAV_BAR)
    .alignItems(VerticalAlign.Center)
  }
}

@Component
export struct ZsTabBar {
  items: ZsTabItem[] = [];
  @Prop selectedIndex: number = 0;
  onSelect: (index: number) => void = () => {};

  build() {
    Row() {
      ForEach(this.items, (item: ZsTabItem, index: number) => {
        Column({ space: 2 }) {
          Text(item.glyph)
            .fontSize(18)
            .fontColor(index === this.selectedIndex ? ZsColors.PRIMARY : ZsColors.TEXT_TERTIARY)
          Text(item.title)
            .fontSize(10)
            .fontWeight(index === this.selectedIndex ? FontWeight.Bold : FontWeight.Regular)
            .fontColor(index === this.selectedIndex ? ZsColors.PRIMARY : '#8A8A8A')
        }
        .layoutWeight(1)
        .height(ZsSizes.TAB_BAR)
        .justifyContent(FlexAlign.Center)
        .onClick(() => this.onSelect(index))
      }, (item: ZsTabItem, index: number) => `${item.title}-${index}`)
    }
    .width('100%')
    .height(ZsSizes.TAB_BAR)
    .backgroundColor(ZsColors.PAGE_BG)
    .shadow({ radius: 8, color: 'rgba(0,0,0,0.05)', offsetX: 0, offsetY: -2 })
  }
}

@Component
export struct ZsStatusView {
  @Prop kind: ZsStatusKind = ZsStatusKind.Empty;
  @Prop message: string = '';
  @Prop actionText: string = '';
  onAction: () => void = () => {};

  private title(): string {
    switch (this.kind) {
      case ZsStatusKind.Loading: return '正在加载内容…';
      case ZsStatusKind.Empty: return '暂无内容';
      case ZsStatusKind.Error: return '加载失败，请检查网络后重试';
      case ZsStatusKind.Forbidden: return '暂无权限查看该内容';
      case ZsStatusKind.Submitting: return '提交中…';
      case ZsStatusKind.Success: return '操作成功';
      default: return '当前为只读状态';
    }
  }

  build() {
    Column({ space: ZsDimens.SPACE_MD }) {
      if (this.kind === ZsStatusKind.Loading) {
        Row().width(210).height(14).backgroundColor(ZsColors.SKELETON).borderRadius(8)
        Row().width(260).height(14).backgroundColor(ZsColors.SKELETON_HIGHLIGHT).borderRadius(8)
        Row().width(230).height(14).backgroundColor(ZsColors.SKELETON).borderRadius(8)
      } else {
        Text(this.kind === ZsStatusKind.Success ? '✓' : (this.kind === ZsStatusKind.Error ? '!' : '○'))
          .fontSize(32)
          .fontColor(this.kind === ZsStatusKind.Success ? ZsColors.SUCCESS : ZsColors.TEXT_TERTIARY)
        Text(this.message.length > 0 ? this.message : this.title())
          .fontSize(ZsDimens.FONT_H3)
          .fontWeight(FontWeight.Bold)
          .fontColor(ZsColors.TEXT_PRIMARY)
          .textAlign(TextAlign.Center)
        if (this.actionText.length > 0) {
          Button(this.actionText)
            .height(ZsSizes.CONTROL_MD)
            .fontSize(ZsDimens.FONT_BODY)
            .fontColor(ZsColors.PRIMARY)
            .backgroundColor(ZsColors.PAGE_BG)
            .border({ width: 1, color: ZsColors.PRIMARY, radius: ZsDimens.RADIUS_PILL })
            .onClick(() => this.onAction())
        }
      }
    }
    .width('100%')
    .padding(ZsDimens.SPACE_XXL)
    .alignItems(HorizontalAlign.Center)
  }
}

@Component
export struct ZsSkeletonBar {
  @Prop widthValue: number = 220;
  @Prop heightValue: number = 14;

  build() {
    Row().width(this.widthValue).height(this.heightValue).backgroundColor(ZsColors.SKELETON).borderRadius(this.heightValue / 2)
  }
}

@Component
export struct ZsProgressBar {
  @Prop value: number = 0;

  build() {
    Progress({ value: this.value, total: 100, type: ProgressType.Linear })
      .height(6)
      .width('100%')
      .color(ZsColors.PRIMARY)
      .backgroundColor(ZsColors.SKELETON)
  }
}

@Component
export struct ZsAvatar {
  @Prop name: string = '';
  @Prop size: number = 44;
  @Prop status: string = 'none';

  build() {
    Stack({ alignContent: Alignment.BottomEnd }) {
      Text(this.name.length > 0 ? this.name.substring(0, 1) : '')
        .width(this.size)
        .height(this.size)
        .textAlign(TextAlign.Center)
        .fontSize(this.size * 0.4)
        .fontWeight(FontWeight.Bold)
        .fontColor(ZsColors.PRIMARY)
        .backgroundColor(ZsColors.TINT_BG)
        .borderRadius(this.size / 2)
      if (this.status !== 'none') {
        Circle()
          .width(10)
          .height(10)
          .fill(this.status === 'online' ? ZsColors.WORK_ONLINE : ZsColors.PRICE_RED)
          .stroke('#FFFFFF')
          .strokeWidth(2)
      }
    }
    .width(this.size)
    .height(this.size)
  }
}

@Component
export struct ZsTestOptionRow {
  @Prop title: string = '';
  @Prop selected: boolean = false;
  onClick: () => void = () => {};

  build() {
    Row({ space: ZsDimens.SPACE_MD }) {
      Circle()
        .width(18)
        .height(18)
        .fill(this.selected ? ZsColors.PRIMARY : Color.Transparent)
        .stroke(this.selected ? ZsColors.PRIMARY : ZsColors.BORDER_CARD)
        .strokeWidth(1)
      Text(this.title)
        .fontSize(ZsDimens.FONT_BODY)
        .fontColor(ZsColors.TEXT_PRIMARY)
        .layoutWeight(1)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .width('100%')
    .height(ZsSizes.CONTROL_LG)
    .padding({ left: ZsDimens.SPACE_LG, right: ZsDimens.SPACE_LG })
    .backgroundColor(this.selected ? ZsColors.TINT_BG : ZsColors.PAGE_BG)
    .borderRadius(ZsDimens.RADIUS_PILL)
    .border({ width: 1, color: this.selected ? ZsColors.TINT_BORDER : ZsColors.BORDER_CARD, radius: ZsDimens.RADIUS_PILL })
    .onClick(() => this.onClick())
  }
}

@Component
export struct ZsGuaranteeBar {
  private items: string[] = ['官方认证', '隐私保护', '不满意重约', '售后保障'];

  build() {
    Column({ space: ZsDimens.SPACE_SM }) {
      Text('🛡 交易保障').fontSize(ZsDimens.FONT_BODY).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
      Row() {
        ForEach(this.items, (item: string) => {
          Text(item).layoutWeight(1).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.PRIMARY).textAlign(TextAlign.Center)
        })
      }.width('100%')
    }
    .width('100%')
    .padding(ZsDimens.SPACE_MD)
    .backgroundColor(ZsColors.TINT_BG)
    .borderRadius({ topLeft: ZsDimens.RADIUS_LG, topRight: ZsDimens.RADIUS_LG })
  }
}

@Component
export struct ZsCounselorCard {
  @Prop name: string = '';
  @Prop credential: string = '';
  @Prop hours: string = '';
  @Prop reviews: string = '';
  @Prop city: string = '';
  @Prop price: string = '';
  tags: string[] = ['恋爱情感', '情绪压力'];

  build() {
    Row() {
      Stack({ alignContent: Alignment.Bottom }) {
        Text(this.name.length > 0 ? this.name.substring(0, 1) : '')
          .width('100%').height('100%').textAlign(TextAlign.Center)
          .fontSize(34).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRIMARY)
          .backgroundColor('#FFE8D8')
        Row() {
          Text('可约').layoutWeight(42).textAlign(TextAlign.Center).fontSize(9).fontColor('#FFFFFF').backgroundColor(ZsColors.PRIMARY)
          Text('今天17点').layoutWeight(58).textAlign(TextAlign.Center).fontSize(9).fontColor('#FFFFFF').backgroundColor('rgba(43,43,43,0.72)')
        }.width('100%').height(18)
      }
      .width(106).height(126)

      Column({ space: 5 }) {
        Row({ space: 6 }) {
          Text(this.name).fontSize(ZsDimens.FONT_H3).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
          ZsTag({ text: '年审', type: ZsTagType.Verified })
        }
        Text(this.credential).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_SECONDARY).maxLines(1)
        Text(`${this.hours} 经验  |  ${this.reviews} 条口碑`).fontSize(10.5).fontColor(ZsColors.TEXT_BODY).maxLines(1)
        Row({ space: 6 }) {
          ForEach(this.tags, (tag: string) => {
            ZsTag({ text: tag, type: ZsTagType.Specialty })
          })
        }
        Row() {
          Text(this.city).layoutWeight(1).fontSize(10).fontColor(ZsColors.TEXT_TERTIARY)
          ZsPriceText({ amount: this.price, suffix: '起' })
        }.width('100%')
      }
      .layoutWeight(1)
      .padding({ left: ZsDimens.SPACE_SM, right: ZsDimens.SPACE_SM, top: ZsDimens.SPACE_SM, bottom: ZsDimens.SPACE_SM })
      .alignItems(HorizontalAlign.Start)
    }
    .width('100%')
    .height(126)
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_MD)
    .shadow({ radius: 12, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
    .clip(true)
  }
}

@Component
export struct ZsListenerCard {
  @Prop name: string = '';
  @Prop signature: string = '';
  @Prop responseRate: string = '';
  @Prop services: string = '';
  @Prop rating: string = '';
  @Prop intro: string = '';
  @Prop price: string = '';
  @Prop duration: string = '';
  @Prop busy: boolean = false;

  build() {
    Row() {
      Stack({ alignContent: Alignment.TopStart }) {
        Text(this.name.length > 0 ? this.name.substring(0, 1) : '')
          .width('100%').height('100%').textAlign(TextAlign.Center)
          .fontSize(34).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRIMARY)
          .backgroundColor('#FFE8D8')
        Text(this.busy ? '忙碌中' : '在线')
          .margin({ left: 6, top: 6 }).padding({ left: 6, right: 6 })
          .fontSize(9).fontColor(this.busy ? ZsColors.PRICE_RED : ZsColors.PRIMARY)
          .backgroundColor(ZsColors.PAGE_BG).borderRadius(8)
      }
      .width(104).height(126)

      Column({ space: 5 }) {
        Row({ space: 6 }) {
          Text(this.name).fontSize(ZsDimens.FONT_H3).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
          Text(this.signature).fontSize(ZsDimens.FONT_CAPTION).fontColor(ZsColors.INFO)
            .padding({ left: 6, right: 6, top: 2, bottom: 2 }).backgroundColor(ZsColors.INFO_BG).borderRadius(9)
        }
        Text(`${this.responseRate}响应率 | ${this.services}服务人次 | ${this.rating}评分`)
          .fontSize(10.5).fontWeight(FontWeight.Medium).fontColor(ZsColors.PRIMARY).maxLines(1)
        Text(this.intro).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_SECONDARY).maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Row() {
          Text(`¥${this.price}/${this.duration}`).layoutWeight(1).fontSize(15).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRICE_RED)
          Button('☎').width(28).height(28).fontSize(14).fontColor('#FFFFFF')
            .backgroundColor(this.busy ? ZsColors.PRICE_RED : ZsColors.PRIMARY).borderRadius(14)
        }.width('100%')
      }
      .layoutWeight(1)
      .padding({ left: ZsDimens.SPACE_SM, right: ZsDimens.SPACE_MD, top: ZsDimens.SPACE_SM, bottom: ZsDimens.SPACE_SM })
      .alignItems(HorizontalAlign.Start)
    }
    .width('100%')
    .height(126)
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_MD)
    .shadow({ radius: 12, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
    .clip(true)
  }
}

@Component
export struct ZsBentoGrid {
  private items: ZsBentoItem[] = [
    { title: '心理咨询', subtitle: '专业咨询师 1 对 1', startColor: ZsColors.BENTO_CONSULT_START, endColor: ZsColors.BENTO_CONSULT_END, glyph: '♥' },
    { title: '心理测评', subtitle: '科学量表 了解自己', startColor: ZsColors.BENTO_TEST_START, endColor: ZsColors.BENTO_TEST_END, glyph: '▤' },
    { title: '倾诉热线', subtitle: '24 小时温暖陪伴', startColor: ZsColors.BENTO_HOTLINE_START, endColor: ZsColors.BENTO_HOTLINE_END, glyph: '☎' },
    { title: '心理百科', subtitle: '专业科普 每日更新', startColor: ZsColors.BENTO_WIKI_START, endColor: ZsColors.BENTO_WIKI_END, glyph: '❏' }
  ];
  onTap: (index: number) => void = () => {};

  @Builder
  card(item: ZsBentoItem, index: number) {
    Row() {
      Column({ space: 2 }) {
        Text(item.title).fontSize(17).fontWeight(FontWeight.Bold).fontColor('#FFFFFF').maxLines(1)
        Text(item.subtitle).fontSize(11).fontColor('rgba(255,255,255,0.92)').maxLines(1)
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      Text(item.glyph).fontSize(34).fontColor('rgba(255,255,255,0.86)')
    }
    .height(76)
    .padding({ left: ZsDimens.SPACE_MD, right: ZsDimens.SPACE_SM })
    .linearGradient({ angle: 135, colors: [[item.startColor, 0.0], [item.endColor, 1.0]] })
    .borderRadius(ZsDimens.RADIUS_MD)
    .onClick(() => this.onTap(index))
  }

  build() {
    Column({ space: ZS_CARD_GAP }) {
      Row({ space: ZS_CARD_GAP }) {
        this.card(this.items[0], 0)
        this.card(this.items[1], 1)
      }.width('100%')
      Row({ space: ZS_CARD_GAP }) {
        this.card(this.items[2], 2)
        this.card(this.items[3], 3)
      }.width('100%')
    }.width('100%')
  }
}

@Component
export struct ZsCategoryGrid {
  private items: string[] = ['恋爱情感', '婚姻家庭', '情绪压力', '人际关系', '个人成长'];
  private glyphs: string[] = ['♡', '⌂', '☁', '☺', '☘'];
  onTap: (index: number) => void = () => {};

  build() {
    Row() {
      ForEach(this.items, (title: string, index: number) => {
        Column({ space: 4 }) {
          Text(this.glyphs[index]).fontSize(22).fontColor(ZsColors.TEXT_BODY)
          Text(title).fontSize(ZsDimens.FONT_SUB).fontWeight(FontWeight.Medium).fontColor(ZsColors.TEXT_BODY)
        }
        .layoutWeight(1)
        .padding({ top: 8, bottom: 8 })
        .onClick(() => this.onTap(index))
      }, (title: string, index: number) => `${title}-${index}`)
    }
    .width('100%')
    .padding({ left: 6, right: 6 })
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_MD)
    .shadow({ radius: 12, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
  }
}

@Component
export struct ZsGuideBar {
  @Prop question: string = '第一次做心理咨询，我该准备什么？';
  onTap: () => void = () => {};

  build() {
    Row({ space: 6 }) {
      Text('❏').fontSize(16).fontColor(ZsColors.PRIMARY)
      Text('咨询指南').fontSize(13).fontWeight(FontWeight.Bold).fontColor(ZsColors.PRIMARY)
      Text(this.question).layoutWeight(1).fontSize(13).fontColor(ZsColors.TEXT_PRIMARY).maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text('›').fontSize(18).fontColor(ZsColors.TEXT_TERTIARY)
    }
    .width('100%')
    .height(42)
    .padding({ left: ZsDimens.SPACE_MD, right: ZsDimens.SPACE_MD })
    .backgroundColor(ZsColors.PAGE_BG)
    .border({ width: 1, color: ZsColors.TINT_BORDER, radius: ZsDimens.RADIUS_MD })
    .borderRadius(ZsDimens.RADIUS_MD)
    .onClick(() => this.onTap())
  }
}

@Component
export struct ZsCounselorDataCard {
  @Prop title: string = '';
  @Prop glyph: string = '▤';
  @Prop headerColor: string = ZsColors.COUNSELOR_DATA;
  @Prop accentColor: string = ZsColors.PRIMARY;
  metrics: ZsDataMetric[] = [];

  build() {
    Column() {
      Row({ space: 6 }) {
        Text(this.glyph).fontSize(16).fontColor(this.accentColor)
        Text(this.title).fontSize(ZsDimens.FONT_BODY).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
      }
      .width('100%')
      .height(42)
      .padding({ left: ZsDimens.SPACE_MD, right: ZsDimens.SPACE_MD })
      .backgroundColor(this.headerColor)

      Row() {
        ForEach(this.metrics, (metric: ZsDataMetric) => {
          Column({ space: 4 }) {
            Text(metric.value).fontSize(22).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
            Text(metric.title).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_SECONDARY)
            if (metric.subtitle !== undefined) {
              Text(metric.subtitle).fontSize(11).fontWeight(FontWeight.Medium).fontColor(this.accentColor)
            }
          }.layoutWeight(1)
        }, (metric: ZsDataMetric, index: number) => `${metric.title}-${index}`)
      }
      .width('100%')
      .padding({ top: ZsDimens.SPACE_MD, bottom: ZsDimens.SPACE_MD, left: ZsDimens.SPACE_SM, right: ZsDimens.SPACE_SM })
    }
    .width('100%')
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_LG)
    .shadow({ radius: 12, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
    .clip(true)
  }
}

@Component
export struct ZsQuickGrid {
  private items: ZsQuickItem[] = [
    { title: '待付款', glyph: '¥', tint: ZsColors.PRIMARY, bg: ZsColors.TINT_BG },
    { title: '待咨询', glyph: '▤', tint: ZsColors.INFO, bg: ZsColors.INFO_BG },
    { title: '待评价', glyph: '★', tint: ZsColors.PRICE_RED, bg: ZsColors.ERROR_BG },
    { title: '全部订单', glyph: '≡', tint: ZsColors.SUCCESS, bg: ZsColors.SUCCESS_BG },
    { title: '来访管理', glyph: '☺', tint: ZsColors.CHART_5, bg: '#F1EEFF' },
    { title: '派单记录', glyph: '↗', tint: ZsColors.WARNING, bg: ZsColors.WARNING_BG }
  ];
  onTap: (index: number) => void = () => {};

  @Builder
  cell(item: ZsQuickItem, index: number) {
    Column({ space: 6 }) {
      Text(item.glyph)
        .width(36).height(36).textAlign(TextAlign.Center).fontSize(18)
        .fontColor(item.tint).backgroundColor(item.bg).borderRadius(18)
      Text(item.title).fontSize(12).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
    }
    .width('100%')
    .padding({ top: 10, bottom: 10 })
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(14)
    .shadow({ radius: 10, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
    .onClick(() => this.onTap(index))
  }

  build() {
    Column({ space: ZS_CARD_GAP }) {
      Row({ space: ZS_CARD_GAP }) {
        Column() { this.cell(this.items[0], 0) }.layoutWeight(1)
        Column() { this.cell(this.items[1], 1) }.layoutWeight(1)
        Column() { this.cell(this.items[2], 2) }.layoutWeight(1)
      }.width('100%')
      Row({ space: ZS_CARD_GAP }) {
        Column() { this.cell(this.items[3], 3) }.layoutWeight(1)
        Column() { this.cell(this.items[4], 4) }.layoutWeight(1)
        Column() { this.cell(this.items[5], 5) }.layoutWeight(1)
      }.width('100%')
    }
    .width('100%')
  }
}

@Component
export struct ZsOrderCard {
  @Prop orderNo: string = '';
  @Prop status: string = '';
  @Prop title: string = '';
  @Prop detail: string = '';
  @Prop price: string = '0';
  onPrimary: () => void = () => {};
  onSecondary: () => void = () => {};

  build() {
    Column({ space: ZsDimens.SPACE_SM }) {
      Row() {
        Text(`订单号 ${this.orderNo}`).layoutWeight(1).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_TERTIARY)
        ZsTag({ text: this.status, type: ZsTagType.Warning })
      }.width('100%')
      Text(this.title).fontSize(ZsDimens.FONT_H3).fontWeight(FontWeight.Bold).fontColor(ZsColors.TEXT_PRIMARY)
      Text(this.detail).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_SECONDARY)
      Row({ space: ZsDimens.SPACE_SM }) {
        Blank()
        Button('取消订单').height(ZsSizes.CONTROL_SM).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_PRIMARY)
          .backgroundColor(ZsColors.PAGE_BG).border({ width: 1, color: ZsColors.BORDER_CARD, radius: ZsDimens.RADIUS_PILL })
          .onClick(() => this.onSecondary())
        Button('去支付').height(ZsSizes.CONTROL_SM).fontSize(ZsDimens.FONT_SUB).fontColor('#FFFFFF')
          .backgroundColor(ZsColors.PRIMARY).borderRadius(ZsDimens.RADIUS_PILL)
          .onClick(() => this.onPrimary())
      }.width('100%')
    }
    .width('100%')
    .padding(ZsDimens.SPACE_MD)
    .backgroundColor(ZsColors.CARD_BG)
    .borderRadius(ZsDimens.RADIUS_MD)
    .shadow({ radius: 12, color: 'rgba(0,0,0,0.04)', offsetX: 0, offsetY: 2 })
  }
}

@Component
export struct ZsInputField {
  @Prop label: string = '';
  @Prop placeholder: string = '';
  @Prop required: boolean = false;
  @Prop errorText: string = '';
  @Link value: string;

  build() {
    Column({ space: 6 }) {
      if (this.label.length > 0) {
        Text(this.required ? `${this.label} *` : this.label).fontSize(ZsDimens.FONT_BODY).fontColor(ZsColors.TEXT_BODY)
      }
      TextInput({ placeholder: this.placeholder, text: this.value })
        .height(44)
        .width('100%')
        .fontSize(ZsDimens.FONT_BODY)
        .backgroundColor(ZsColors.INPUT_BG)
        .borderRadius(ZsDimens.RADIUS_SM)
        .border({ width: this.errorText.length > 0 ? 1 : 0, color: ZsColors.PRICE_RED, radius: ZsDimens.RADIUS_SM })
        .onChange((value: string) => { this.value = value; })
      if (this.errorText.length > 0) {
        Text(this.errorText).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.PRICE_RED)
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}

@Component
export struct ZsSwitchRow {
  @Prop title: string = '';
  @Prop subtitle: string = '';
  @Link isOn: boolean;
  onToggle: (value: boolean) => void = () => {};

  build() {
    Row() {
      Column({ space: 2 }) {
        Text(this.title).fontSize(ZsDimens.FONT_BODY).fontWeight(FontWeight.Medium).fontColor(ZsColors.TEXT_PRIMARY)
        if (this.subtitle.length > 0) {
          Text(this.subtitle).fontSize(ZsDimens.FONT_SUB).fontColor(ZsColors.TEXT_TERTIARY)
        }
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      Toggle({ type: ToggleType.Switch, isOn: this.isOn })
        .selectedColor(ZsColors.WORK_ONLINE)
        .onChange((value: boolean) => { this.isOn = value; this.onToggle(value); })
    }
    .width('100%')
    .height(48)
    .alignItems(VerticalAlign.Center)
  }
}

@Component
export struct ZsSegmentedTabs {
  @Prop items: string[] = [];
  @Prop selectedIndex: number = 0;
  onSelect: (index: number) => void = () => {};

  build() {
    Row({ space: ZsDimens.SPACE_SM }) {
      ForEach(this.items, (title: string, index: number) => {
        Text(title)
          .layoutWeight(1)
          .height(36)
          .textAlign(TextAlign.Center)
          .fontSize(ZsDimens.FONT_BODY)
          .fontWeight(FontWeight.Medium)
          .fontColor(index === this.selectedIndex ? '#FFFFFF' : ZsColors.TEXT_BODY)
          .backgroundColor(index === this.selectedIndex ? ZsColors.PRIMARY : '#F7F7F7')
          .borderRadius(ZsDimens.RADIUS_PILL)
          .onClick(() => this.onSelect(index))
      }, (title: string, index: number) => `${title}-${index}`)
    }.width('100%')
  }
}

@Component
export struct ZsChatBubble {
  @Prop text: string = '';
  @Prop isMine: boolean = false;

  build() {
    Row() {
      if (this.isMine) { Blank() }
      Text(this.text)
        .constraintSize({ maxWidth: '72%' })
        .fontSize(ZsDimens.FONT_BODY)
        .fontColor(this.isMine ? '#FFFFFF' : ZsColors.TEXT_PRIMARY)
        .padding({ left: ZsDimens.SPACE_MD, right: ZsDimens.SPACE_MD, top: ZsDimens.SPACE_SM, bottom: ZsDimens.SPACE_SM })
        .backgroundColor(this.isMine ? ZsColors.PRIMARY : ZsColors.CARD_BG)
        .borderRadius(ZsDimens.RADIUS_LG)
      if (!this.isMine) { Blank() }
    }.width('100%')
  }
}

export const ZS_USER_TABS: ZsTabItem[] = [
  { title: '首页', glyph: '⌂' }, { title: '倾诉', glyph: '♡' }, { title: '咨询', glyph: '☺' },
  { title: '消息', glyph: '✉' }, { title: '我的', glyph: '●' }
];

export const ZS_COUNSELOR_TABS: ZsTabItem[] = [
  { title: '工作台', glyph: '▦' }, { title: '消息', glyph: '✉' }, { title: '日程', glyph: '▤' }, { title: '我的', glyph: '●' }
];