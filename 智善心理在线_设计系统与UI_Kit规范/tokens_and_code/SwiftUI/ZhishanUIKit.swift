import SwiftUI

// MARK: - 1. Brand & Semantic Color Tokens (design-tokens.json v2.2.0)
public extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }

    // 品牌色
    static let zsPrimary           = Color(hex: 0xFF883D)
    static let zsPrimaryPressed    = Color(hex: 0xE6732B)
    static let zsPrimaryDeep       = Color(hex: 0xE3782E)
    static let zsPrimarySoft       = Color(hex: 0xEA9460)
    static let zsGold              = Color(hex: 0xE3B64A)
    static let zsTintBg            = Color(hex: 0xFFF7F1)
    static let zsTintBorder        = Color(hex: 0xFAB484)

    // 背景色
    static let zsGradientStart     = Color(hex: 0xFFE1CB)
    static let zsGradientMid       = Color(hex: 0xFFEFE3)
    static let zsPageBg            = Color(hex: 0xFFFFFF)
    static let zsPageMutedBg       = Color(hex: 0xFAFAFA)
    static let zsInputBg           = Color(hex: 0xF7F7F7)
    static let zsDarkAction        = Color(hex: 0x2B2B2B)
    static let zsCounselorData     = Color(hex: 0xF1F6FF)
    static let zsCounselorEarnings = Color(hex: 0xFFF8F4)

    // 文字与边框
    static let zsTextPrimary       = Color(hex: 0x1E1F23)
    static let zsTextBody          = Color(hex: 0x333333)
    static let zsTextSecondary     = Color(hex: 0x666666)
    static let zsTextTertiary      = Color(hex: 0x999999)
    static let zsDivider           = Color(hex: 0xF0F0F0)
    static let zsBorderCard        = Color(hex: 0xEEEEEE)

    // 语义色
    static let zsPriceRed          = Color(hex: 0xFF3444)
    static let zsSuccess           = Color(hex: 0x34C759)
    static let zsInfo              = Color(hex: 0x4A90E2)
    static let zsWarning           = Color(hex: 0xFF9F43)
    static let zsWorkOnline        = Color(hex: 0x55CD79)

    // 状态色 (stateColor)
    static let zsFocusRing         = Color(hex: 0xFF883D)
    static let zsPrimaryAccessible = Color(hex: 0xBD5514)
    static let zsHoverBg           = Color(hex: 0xFFF7F1)
    static let zsPressedBg         = Color(hex: 0xFFEFE3)
    static let zsSelectedBg        = Color(hex: 0xFFF7F1)
    static let zsDisabledBg        = Color(hex: 0xF0F0F0)
    static let zsDisabledText      = Color(hex: 0xB3B3B3)
    static let zsSkeleton          = Color(hex: 0xF0F0F0)
    static let zsSkeletonHighlight = Color(hex: 0xF7F7F7)
    static let zsInfoBg            = Color(hex: 0xEBF4FF)
    static let zsSuccessBg         = Color(hex: 0xEAF9EE)
    static let zsWarningBg         = Color(hex: 0xFFF5E8)
    static let zsErrorBg           = Color(hex: 0xFFECEE)
    static let zsOverlay           = Color(hex: 0x000000).opacity(0.45)

    // 图表与金刚区
    static let zsChart1            = Color(hex: 0xFF883D)
    static let zsChart2            = Color(hex: 0x4A90E2)
    static let zsChart3            = Color(hex: 0x34C759)
    static let zsChart4            = Color(hex: 0xE3B64A)
    static let zsChart5            = Color(hex: 0x9387FF)
    static let zsChart6            = Color(hex: 0xFF7DC2)
    static let zsBentoConsultStart = Color(hex: 0xFF7DC2)
    static let zsBentoConsultEnd   = Color(hex: 0xFF92D4)
    static let zsBentoTestStart    = Color(hex: 0x9387FF)
    static let zsBentoTestEnd      = Color(hex: 0xB19BFF)
    static let zsBentoHotlineStart = Color(hex: 0xFFA647)
    static let zsBentoHotlineEnd   = Color(hex: 0xFFBC4C)
    static let zsBentoWikiStart    = Color(hex: 0x5395FF)
    static let zsBentoWikiEnd      = Color(hex: 0x8DB9FF)
}

// MARK: - 2. Spacing, Radius, Size, Icon (Layout Tokens)
public enum ZSSpacing {
    public static let xs: CGFloat  = 4
    public static let sm: CGFloat  = 8
    public static let md: CGFloat  = 12
    public static let lg: CGFloat  = 16
    public static let xl: CGFloat  = 20
    public static let xxl: CGFloat = 24
}

public enum ZSRadius {
    public static let xs: CGFloat = 4
    public static let sm: CGFloat = 8
    public static let md: CGFloat = 12
    public static let lg: CGFloat = 16
    public static let pill: CGFloat = 9999
}

public enum ZSSize {
    public static let touchTarget: CGFloat = 44
    public static let controlSm: CGFloat = 32
    public static let controlMd: CGFloat = 40
    public static let controlLg: CGFloat = 46
    public static let navBar: CGFloat = 44
    public static let tabBar: CGFloat = 50
}

public enum ZSIcon {
    public static let sizeSm: CGFloat = 16
    public static let sizeMd: CGFloat = 20
    public static let sizeLg: CGFloat = 24
    public static let sizeXl: CGFloat = 32
    public static let strokeWidth: CGFloat = 1.5
}

// MARK: - 3. Typography Tokens
public enum ZSFont {
    public static let display = Font.system(size: 26, weight: .bold).monospacedDigit()
    public static let h1      = Font.system(size: 20, weight: .bold)
    public static let h2      = Font.system(size: 18, weight: .bold)
    public static let h3      = Font.system(size: 16, weight: .bold)
    public static let body    = Font.system(size: 14, weight: .regular)
    public static let sub     = Font.system(size: 12, weight: .regular)
    public static let caption = Font.system(size: 11, weight: .medium)
    public static let price   = Font.system(size: 18, weight: .bold).monospacedDigit()
}

public enum ZSLineHeight {
    public static let display: CGFloat = 34
    public static let h1: CGFloat = 28
    public static let h2: CGFloat = 25
    public static let h3: CGFloat = 22
    public static let body: CGFloat = 20
    public static let sub: CGFloat = 17
    public static let caption: CGFloat = 14
    public static let price: CGFloat = 24
}

public enum ZSFontWeight {
    public static let display: Font.Weight = .bold
    public static let h1: Font.Weight = .bold
    public static let h2: Font.Weight = .bold
    public static let h3: Font.Weight = .bold
    public static let body: Font.Weight = .regular
    public static let sub: Font.Weight = .regular
    public static let caption: Font.Weight = .medium
    public static let price: Font.Weight = .bold
}

// MARK: - 4. Shadow, Motion, Opacity, Z-Index
public enum ZSShadow {
    public static let cardColor = Color.black.opacity(0.04)
    public static let cardRadius: CGFloat = 12
    public static let cardX: CGFloat = 0
    public static let cardY: CGFloat = 2

    public static let floatingColor = Color.black.opacity(0.05)
    public static let floatingRadius: CGFloat = 10
    public static let floatingY: CGFloat = -2

    public static let modalColor = Color.black.opacity(0.12)
    public static let modalRadius: CGFloat = 24
    public static let modalY: CGFloat = 8

    public static let focusColor = Color.zsFocusRing.opacity(0.35)
    public static let focusRadius: CGFloat = 3
}

public enum ZSMotion {
    public static let durationFast: Double = 0.12
    public static let durationBase: Double = 0.20
    public static let durationSlow: Double = 0.30
    public static let standard = Animation.easeOut(duration: 0.20)
    public static let exit = Animation.easeIn(duration: 0.12)
}

public enum ZSOpacity {
    public static let disabled: Double = 0.45
    public static let pressed: Double = 0.12
    public static let backdrop: Double = 0.45
    public static let watermark: Double = 0.08
}

public enum ZSZIndex {
    public static let base = 0.0
    public static let sticky = 10.0
    public static let header = 20.0
    public static let tabbar = 30.0
    public static let overlay = 100.0
    public static let modal = 200.0
    public static let toast = 300.0
}

// MARK: - 5. View Modifiers
public struct ZSCardModifier: ViewModifier {
    var padding: CGFloat = ZSSpacing.lg
    var radius: CGFloat = ZSRadius.md
    var hasBorder: Bool = false

    public func body(content: Content) -> some View {
        content
            .padding(padding)
            .background(Color.zsPageBg)
            .cornerRadius(radius)
            .overlay(
                RoundedRectangle(cornerRadius: radius)
                    .stroke(hasBorder ? Color.zsBorderCard : Color.clear, lineWidth: 1)
            )
            .shadow(color: ZSShadow.cardColor, radius: ZSShadow.cardRadius / 2, x: ZSShadow.cardX, y: ZSShadow.cardY)
    }
}

public struct ZSWarmHeaderBackground: View {
    public init() {}
    public var body: some View {
        LinearGradient(
            colors: [Color.zsGradientStart, Color.zsGradientMid, Color.zsPageBg],
            startPoint: .top,
            endPoint: .bottom
        )
        .frame(height: 260)
        .ignoresSafeArea(edges: .top)
    }
}

public extension View {
    func zsCard(padding: CGFloat = ZSSpacing.lg, radius: CGFloat = ZSRadius.md, hasBorder: Bool = false) -> some View {
        modifier(ZSCardModifier(padding: padding, radius: radius, hasBorder: hasBorder))
    }

    func zsFloatingShadow() -> some View {
        shadow(color: ZSShadow.floatingColor, radius: ZSShadow.floatingRadius / 2, x: 0, y: ZSShadow.floatingY)
    }

    func zsFocusRing(_ focused: Bool) -> some View {
        overlay(
            RoundedRectangle(cornerRadius: ZSRadius.sm)
                .stroke(focused ? Color.zsFocusRing.opacity(0.35) : Color.clear, lineWidth: 3)
        )
    }
}

// MARK: - 6. Core UI Kit Components

/// 主行动胶囊按钮（默认品牌橙；accessible=true 时使用 AA 对比度底色）
public struct ZSPrimaryButton: View {
    let title: String
    var isEnabled: Bool
    var isLoading: Bool
    var accessible: Bool
    let action: () -> Void

    public init(
        _ title: String,
        isEnabled: Bool = true,
        isLoading: Bool = false,
        accessible: Bool = false,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.isEnabled = isEnabled
        self.isLoading = isLoading
        self.accessible = accessible
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: ZSSpacing.sm) {
                if isLoading {
                    ProgressView().tint(.white)
                }
                Text(title)
                    .font(ZSFont.h3)
                    .foregroundColor(.white)
            }
            .frame(maxWidth: .infinity)
            .frame(height: ZSSize.controlLg)
            .background(backgroundColor)
            .clipShape(Capsule())
        }
        .disabled(!isEnabled || isLoading)
        .buttonStyle(ZSScaleButtonStyle())
        .accessibilityLabel(title)
    }

    private var backgroundColor: Color {
        if !isEnabled || isLoading { return Color.zsPrimary.opacity(ZSOpacity.disabled) }
        return accessible ? .zsPrimaryAccessible : .zsPrimary
    }
}

/// 次级描边按钮（如「上一题」）
public struct ZSOutlineButton: View {
    let title: String
    var isEnabled: Bool = true
    let action: () -> Void

    public init(_ title: String, isEnabled: Bool = true, action: @escaping () -> Void) {
        self.title = title
        self.isEnabled = isEnabled
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 16, weight: .medium))
                .foregroundColor(.zsPrimary)
                .frame(maxWidth: .infinity)
                .frame(height: ZSSize.controlLg)
                .background(Color.zsPageBg)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.zsPrimary, lineWidth: 1))
        }
        .disabled(!isEnabled)
        .opacity(isEnabled ? 1 : ZSOpacity.disabled)
        .buttonStyle(ZSScaleButtonStyle())
    }
}

/// 深色小胶囊（「去预约」）
public struct ZSDarkPillButton: View {
    let title: String
    let action: () -> Void

    public init(_ title: String, action: @escaping () -> Void) {
        self.title = title
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13, weight: .medium))
                .foregroundColor(.white)
                .padding(.horizontal, ZSSpacing.lg)
                .frame(height: ZSSize.controlSm)
                .background(Color.zsDarkAction)
                .clipShape(Capsule())
        }
        .buttonStyle(ZSScaleButtonStyle())
    }
}

/// 详情页底部双拼胶囊按钮（「先聊聊 + 立即预约咨询」）
public struct ZSSplitActionBar: View {
    let leftTitle: String
    let rightTitle: String
    let onLeftTap: () -> Void
    let onRightTap: () -> Void

    public init(
        leftTitle: String = "先聊聊",
        rightTitle: String = "立即预约咨询",
        onLeftTap: @escaping () -> Void,
        onRightTap: @escaping () -> Void
    ) {
        self.leftTitle = leftTitle
        self.rightTitle = rightTitle
        self.onLeftTap = onLeftTap
        self.onRightTap = onRightTap
    }

    public var body: some View {
        HStack(spacing: 0) {
            Button(action: onLeftTap) {
                Text(leftTitle)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: ZSSize.touchTarget)
                    .background(Color.zsDarkAction)
            }
            .frame(width: 112)

            Button(action: onRightTap) {
                Text(rightTitle)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: ZSSize.touchTarget)
                    .background(Color.zsPrimary)
            }
        }
        .clipShape(Capsule())
    }
}

/// 标签与状态徽章
public struct ZSTagView: View {
    let text: String
    var style: TagStyle

    public enum TagStyle {
        case specialty  // 擅长领域：白底橙边橙字
        case verified   // 资质年审：淡橙底圆角 4
        case signature  // 倾诉签名：浅蓝底蓝边蓝字
        case success
        case warning
        case danger
        case info
    }

    public init(_ text: String, style: TagStyle = .specialty) {
        self.text = text
        self.style = style
    }

    public var body: some View {
        Text(text)
            .font(ZSFont.caption)
            .foregroundColor(fgColor)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(bgColor)
            .cornerRadius(style == .verified ? ZSRadius.xs : 12)
            .overlay(
                RoundedRectangle(cornerRadius: style == .verified ? ZSRadius.xs : 12)
                    .stroke(borderColor, lineWidth: 0.5)
            )
            .accessibilityLabel(text)
    }

    private var fgColor: Color {
        switch style {
        case .specialty, .verified: return .zsPrimary
        case .signature, .info: return .zsInfo
        case .success: return .zsSuccess
        case .warning: return .zsWarning
        case .danger: return .zsPriceRed
        }
    }

    private var bgColor: Color {
        switch style {
        case .specialty: return .zsPageBg
        case .verified: return .zsTintBg
        case .signature, .info: return .zsInfoBg
        case .success: return .zsSuccessBg
        case .warning: return .zsWarningBg
        case .danger: return .zsErrorBg
        }
    }

    private var borderColor: Color {
        switch style {
        case .specialty, .verified: return .zsTintBorder
        case .signature, .info: return .zsInfo
        case .success: return .zsSuccess
        case .warning: return .zsWarning
        case .danger: return .zsPriceRed
        }
    }
}

/// 价格（等宽数字）
public struct ZSPriceText: View {
    let amount: String
    var suffix: String

    public init(_ amount: String, suffix: String = "起") {
        self.amount = amount
        self.suffix = suffix
    }

    public var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 1) {
            Text("¥\(amount)")
                .font(ZSFont.price)
                .foregroundColor(.zsPriceRed)
            if !suffix.isEmpty {
                Text(suffix)
                    .font(ZSFont.caption)
                    .foregroundColor(.zsPriceRed)
            }
        }
        .accessibilityLabel("\(amount)元\(suffix)")
    }
}

/// 搜索栏
public struct ZSSearchBar: View {
    @Binding var text: String
    var placeholder: String
    var onSearch: (() -> Void)?

    public init(text: Binding<String>, placeholder: String = "搜索咨询师、倾诉师、内容", onSearch: (() -> Void)? = nil) {
        self._text = text
        self.placeholder = placeholder
        self.onSearch = onSearch
    }

    public var body: some View {
        HStack(spacing: ZSSpacing.sm) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: ZSIcon.sizeSm))
                .foregroundColor(.zsTextTertiary)
            TextField(placeholder, text: $text)
                .font(ZSFont.body)
                .foregroundColor(.zsTextPrimary)
                .submitLabel(.search)
                .onSubmit { onSearch?() }
            if !text.isEmpty {
                Button(action: { text = "" }) {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: ZSIcon.sizeSm))
                        .foregroundColor(.zsTextTertiary)
                        .frame(width: ZSSize.touchTarget, height: ZSSize.touchTarget)
                }
                .accessibilityLabel("清空搜索")
            }
        }
        .padding(.horizontal, ZSSpacing.md)
        .frame(height: 36)
        .background(Color.zsInputBg)
        .clipShape(Capsule())
        .accessibilityElement(children: .contain)
    }
}

/// 顶部导航栏
public struct ZSNavBar: View {
    let title: String
    var showBack: Bool
    var trailingText: String?
    let onBack: (() -> Void)?
    let onTrailing: (() -> Void)?

    public init(
        title: String,
        showBack: Bool = true,
        trailingText: String? = nil,
        onBack: (() -> Void)? = nil,
        onTrailing: (() -> Void)? = nil
    ) {
        self.title = title
        self.showBack = showBack
        self.trailingText = trailingText
        self.onBack = onBack
        self.onTrailing = onTrailing
    }

    public var body: some View {
        ZStack {
            Text(title)
                .font(ZSFont.h2)
                .foregroundColor(.zsTextPrimary)
                .lineLimit(1)
            HStack {
                if showBack {
                    Button(action: { onBack?() }) {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 18, weight: .medium))
                            .foregroundColor(.zsTextPrimary)
                            .frame(width: ZSSize.touchTarget, height: ZSSize.touchTarget)
                    }
                    .accessibilityLabel("返回")
                }
                Spacer()
                if let trailingText {
                    Button(trailingText, action: { onTrailing?() })
                        .font(ZSFont.body)
                        .foregroundColor(.zsPrimary)
                        .frame(minWidth: ZSSize.touchTarget, minHeight: ZSSize.touchTarget)
                }
            }
        }
        .frame(height: ZSSize.navBar)
        .padding(.horizontal, ZSSpacing.sm)
    }
}

/// 底部标签栏（示例，业务端请使用原生 TabView/系统导航并套用这套样式）
public struct ZSTabItem: Identifiable {
    public let id = UUID()
    public let title: String
    public let systemImage: String

    public init(title: String, systemImage: String) {
        self.title = title
        self.systemImage = systemImage
    }
}

public struct ZSTabBar: View {
    let items: [ZSTabItem]
    @Binding var selectedIndex: Int
    let onSelect: (Int) -> Void

    public init(items: [ZSTabItem], selectedIndex: Binding<Int>, onSelect: @escaping (Int) -> Void) {
        self.items = items
        self._selectedIndex = selectedIndex
        self.onSelect = onSelect
    }

    public var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                let selected = index == selectedIndex
                Button(action: {
                    selectedIndex = index
                    onSelect(index)
                }) {
                    VStack(spacing: 3) {
                        Image(systemName: item.systemImage)
                            .font(.system(size: ZSIcon.sizeLg))
                            .foregroundColor(selected ? .zsPrimary : .zsTextSecondary)
                        Text(item.title)
                            .font(.system(size: 10, weight: selected ? .medium : .regular))
                            .foregroundColor(selected ? .zsPrimary : .zsTextSecondary)
                    }
                    .frame(maxWidth: .infinity, minHeight: ZSSize.tabBar)
                }
                .accessibilityLabel(item.title)
                .accessibilityAddTraits(selected ? .isSelected : [])
            }
        }
        .background(Color.zsPageBg.ignoresSafeArea(edges: .bottom))
        .overlay(Rectangle().frame(height: 0.5).foregroundColor(.zsBorderCard), alignment: .top)
    }
}

/// 七状态容器
public enum ZSStatusKind {
    case loading, empty, error, forbidden, readonly
}

public struct ZSStatusView: View {
    let kind: ZSStatusKind
    var message: String?
    var actionTitle: String?
    var onAction: (() -> Void)?

    public init(kind: ZSStatusKind, message: String? = nil, actionTitle: String? = nil, onAction: (() -> Void)? = nil) {
        self.kind = kind
        self.message = message
        self.actionTitle = actionTitle
        self.onAction = onAction
    }

    public var body: some View {
        VStack(spacing: ZSSpacing.md) {
            if kind == .loading {
                RoundedRectangle(cornerRadius: ZSRadius.sm).fill(Color.zsSkeleton).frame(width: 220, height: 16)
                RoundedRectangle(cornerRadius: ZSRadius.sm).fill(Color.zsSkeleton).frame(width: 280, height: 16)
                RoundedRectangle(cornerRadius: ZSRadius.sm).fill(Color.zsSkeletonHighlight).frame(width: 240, height: 16)
            } else {
                Image(systemName: iconName)
                    .font(.system(size: 32))
                    .foregroundColor(kind == .error ? .zsPriceRed : .zsTextTertiary)
                Text(title)
                    .font(ZSFont.h3)
                    .foregroundColor(.zsTextPrimary)
                if let message {
                    Text(message)
                        .font(ZSFont.body)
                        .foregroundColor(.zsTextSecondary)
                        .multilineTextAlignment(.center)
                }
                if let actionTitle, let onAction {
                    Button(actionTitle, action: onAction)
                        .font(ZSFont.body)
                        .foregroundColor(.zsPrimary)
                        .frame(minHeight: ZSSize.touchTarget)
                }
            }
        }
        .padding(ZSSpacing.xxl)
        .frame(maxWidth: .infinity)
    }

    private var title: String {
        switch kind {
        case .loading: return "正在加载内容…"
        case .empty: return "暂无内容"
        case .error: return "加载失败"
        case .forbidden: return "暂无权限查看该内容"
        case .readonly: return "当前为只读状态"
        }
    }

    private var iconName: String {
        switch kind {
        case .loading, .empty: return "tray"
        case .error: return "exclamationmark.triangle"
        case .forbidden: return "lock"
        case .readonly: return "eye"
        }
    }
}

/// 心理测评单选选项行
public struct ZSTestOptionRow: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    public init(title: String, isSelected: Bool, action: @escaping () -> Void) {
        self.title = title
        self.isSelected = isSelected
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: ZSSpacing.md) {
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 18))
                    .foregroundColor(isSelected ? .zsPrimary : .zsBorderCard)
                Text(title)
                    .font(ZSFont.body)
                    .foregroundColor(.zsTextPrimary)
                Spacer()
            }
            .padding(.horizontal, ZSSpacing.xl)
            .frame(height: 52)
            .background(isSelected ? Color.zsTintBg : Color.zsPageBg)
            .clipShape(Capsule())
            .overlay(
                Capsule().stroke(isSelected ? Color.zsTintBorder : Color.zsBorderCard, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

/// 咨询师推荐横卡
public struct ZSCounselorCard: View {
    let name: String
    let credential: String
    let metrics: String
    let tags: [String]
    let city: String
    let price: String
    let availability: String

    public init(name: String, credential: String, metrics: String, tags: [String], city: String, price: String, availability: String = "可约") {
        self.name = name
        self.credential = credential
        self.metrics = metrics
        self.tags = tags
        self.city = city
        self.price = price
        self.availability = availability
    }

    public var body: some View {
        HStack(alignment: .top, spacing: ZSSpacing.md) {
            RoundedRectangle(cornerRadius: ZSRadius.sm)
                .fill(Color.zsTintBg)
                .frame(width: 104, height: 132)
                .overlay(alignment: .bottom) {
                    HStack(spacing: 0) {
                        Text(availability).font(.system(size: 10)).foregroundColor(.white)
                            .frame(maxWidth: .infinity).frame(height: 22).background(Color.zsPrimary)
                        Text("可约").font(.system(size: 10)).foregroundColor(.white)
                            .frame(width: 30).frame(height: 22).background(Color.zsDarkAction)
                    }
                    .clipShape(Capsule())
                    .padding(.horizontal, 6)
                    .padding(.bottom, 6)
                }
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: ZSSpacing.xs) {
                    Text(name).font(ZSFont.h3).foregroundColor(.zsTextPrimary)
                    ZSTagView("年审", style: .verified)
                }
                Text(credential).font(ZSFont.sub).foregroundColor(.zsTextSecondary).lineLimit(1)
                Text(metrics).font(ZSFont.sub).foregroundColor(.zsTextBody).lineLimit(1)
                HStack(spacing: ZSSpacing.xs) {
                    ForEach(tags.prefix(3), id: \.self) { tag in
                        ZSTagView(tag, style: .specialty)
                    }
                }
                HStack {
                    Text(city).font(ZSFont.caption).foregroundColor(.zsTextTertiary)
                    Spacer()
                    ZSPriceText(price)
                }
            }
        }
        .zsCard(padding: ZSSpacing.md, radius: ZSRadius.md)
    }
}

/// 倾诉师推荐横卡
public struct ZSListenerCard: View {
    let name: String
    let signature: String
    let metrics: String
    let intro: String
    let price: String
    let isOnline: Bool
    let onAction: () -> Void

    public init(name: String, signature: String, metrics: String, intro: String, price: String, isOnline: Bool = true, onAction: @escaping () -> Void) {
        self.name = name
        self.signature = signature
        self.metrics = metrics
        self.intro = intro
        self.price = price
        self.isOnline = isOnline
        self.onAction = onAction
    }

    public var body: some View {
        HStack(alignment: .top, spacing: ZSSpacing.md) {
            RoundedRectangle(cornerRadius: ZSRadius.sm)
                .fill(Color.zsTintBg)
                .frame(width: 100, height: 124)
                .overlay(alignment: .topLeading) {
                    Text(isOnline ? "在线" : "忙碌中")
                        .font(ZSFont.caption)
                        .foregroundColor(.white)
                        .padding(.horizontal, 6).padding(.vertical, 2)
                        .background(isOnline ? Color.zsPrimary : Color.zsPriceRed)
                        .cornerRadius(ZSRadius.xs)
                        .padding(6)
                }
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: ZSSpacing.xs) {
                    Text(name).font(ZSFont.h3).foregroundColor(.zsTextPrimary)
                    ZSTagView(signature, style: .signature)
                }
                Text(metrics).font(ZSFont.sub).foregroundColor(.zsWarning)
                Text(intro).font(ZSFont.sub).foregroundColor(.zsTextSecondary).lineLimit(2)
                HStack {
                    Text(price).font(ZSFont.h3).foregroundColor(.zsPriceRed)
                    Spacer()
                    Button(action: onAction) {
                        Image(systemName: "phone.fill")
                            .font(.system(size: 14))
                            .foregroundColor(.white)
                            .frame(width: 32, height: 32)
                            .background(isOnline ? Color.zsPrimary : Color.zsPriceRed)
                            .clipShape(Circle())
                    }
                    .accessibilityLabel(isOnline ? "立即倾诉" : "忙碌中")
                }
            }
        }
        .zsCard(padding: ZSSpacing.md, radius: ZSRadius.md)
    }
}

/// 交易保障条
public struct ZSGuaranteeBar: View {
    let items: [String]

    public init(items: [String] = ["隐私保护", "专业审核", "不满意退款", "全程留痕"]) {
        self.items = items
    }

    public var body: some View {
        HStack(spacing: ZSSpacing.sm) {
            Text("交易保障")
                .font(ZSFont.sub.weight(.semibold))
                .foregroundColor(.zsPrimary)
            ForEach(items, id: \.self) { item in
                Text(item).font(ZSFont.caption).foregroundColor(.zsPrimary)
            }
        }
        .padding(ZSSpacing.md)
        .frame(maxWidth: .infinity)
        .background(Color.zsTintBg)
        .cornerRadius(ZSRadius.lg)
    }
}

private struct ZSScaleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
            .opacity(configuration.isPressed ? 1 - ZSOpacity.pressed : 1)
            .animation(ZSMotion.standard, value: configuration.isPressed)
    }
}