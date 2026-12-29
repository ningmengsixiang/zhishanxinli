import { ZsColors, ZsDimens, ZsOpacity, ZsSizes } from './ZhishanTokens';

export enum ZsTagType {
  Specialty,
  Verified,
  Signature,
  Success,
  Warning,
  Danger,
  Info,
}

export enum ZsStatusKind {
  Loading,
  Empty,
  Error,
  Forbidden,
  Readonly,
}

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
      .fontWeight(FontWeight.SemiBold)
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
export struct ZsPriceText {
  @Prop amount: string = '0';
  @Prop suffix: string = '起';

  build() {
    Row() {
      Text(`¥${this.amount}`)
        .fontSize(ZsDimens.FONT_PRICE)
        .fontWeight(FontWeight.Bold)
        .fontColor(ZsColors.PRICE_RED)
      if (this.suffix.length > 0) {
        Text(this.suffix)
          .fontSize(ZsDimens.FONT_CAPTION)
          .fontColor(ZsColors.PRICE_RED)
          .margin({ left: 1 })
      }
    }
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
export struct ZsStatusView {
  @Prop kind: ZsStatusKind = ZsStatusKind.Empty;
  @Prop message: string = '';
  @Prop actionText: string = '';
  onAction: () => void = () => {};

  private title(): string {
    switch (this.kind) {
      case ZsStatusKind.Loading:
        return '正在加载内容…';
      case ZsStatusKind.Empty:
        return '暂无内容';
      case ZsStatusKind.Error:
        return '加载失败';
      case ZsStatusKind.Forbidden:
        return '暂无权限查看该内容';
      default:
        return '当前为只读状态';
    }
  }

  build() {
    Column({ space: ZsDimens.SPACE_MD }) {
      if (this.kind === ZsStatusKind.Loading) {
        Row().width(220).height(16).backgroundColor(ZsColors.SKELETON).borderRadius(8)
        Row().width(280).height(16).backgroundColor(ZsColors.SKELETON).borderRadius(8)
        Row().width(240).height(16).backgroundColor(ZsColors.SKELETON_HIGHLIGHT).borderRadius(8)
      } else {
        Text(this.title())
          .fontSize(ZsDimens.FONT_H3)
          .fontWeight(FontWeight.SemiBold)
          .fontColor(ZsColors.TEXT_PRIMARY)
        if (this.message.length > 0) {
          Text(this.message)
            .fontSize(ZsDimens.FONT_BODY)
            .fontColor(ZsColors.TEXT_SECONDARY)
        }
        if (this.actionText.length > 0) {
          Button(this.actionText)
            .height(ZsSizes.TOUCH_TARGET)
            .fontSize(ZsDimens.FONT_BODY)
            .fontColor(ZsColors.PRIMARY)
            .backgroundColor(Color.Transparent)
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
      Blank()
    }
    .width('100%')
    .height(52)
    .padding({ left: ZsDimens.SPACE_XL, right: ZsDimens.SPACE_XL })
    .backgroundColor(this.selected ? ZsColors.TINT_BG : ZsColors.PAGE_BG)
    .borderRadius(26)
    .border({ width: 1, color: this.selected ? ZsColors.TINT_BORDER : ZsColors.BORDER_CARD, radius: 26 })
    .onClick(() => this.onClick())
  }
}