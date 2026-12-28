import SwiftUI

// MARK: - 1. 颜色系统 (Color Tokens)
public extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }

    // 品牌色
    static let zsPrimary         = Color(hex: 0xFF883D)
    static let zsPrimaryPressed  = Color(hex: 0xE6732B)
    static let zsPrimaryDeep     = Color(hex: 0xE3782E)
    static let zsPrimarySoft     = Color(hex: 0xEA9460)
    static let zsGold            = Color(hex: 0xE3B64A)
    static let zsTintBg          = Color(hex: 0xFFF7F1)
    static let zsTintBorder      = Color(hex: 0xFAB484)

    // 背景色
    static let zsGradientStart   = Color(hex: 0xFFE3CE)
    static let zsGradientMid     = Color(hex: 0xFFEFE4)
    static let zsPageBg          = Color(hex: 0xFFFFFF)
    static let zsPageMutedBg     = Color(hex: 0xFAFAFA)
    static let zsInputBg         = Color(hex: 0xF7F7F7)
    static let zsDarkAction      = Color(hex: 0x2B2B2B)

    // 文字与边框
    static let zsTextPrimary     = Color(hex: 0x1E1F23)
    static let zsTextBody        = Color(hex: 0x333333)
    static let zsTextSecondary   = Color(hex: 0x666666)
    static let zsTextTertiary    = Color(hex: 0x999999)
    static let zsDivider         = Color(hex: 0xF0F0F0)
    static let zsBorderCard      = Color(hex: 0xEEEEEE)

    // 语义色
    static let zsPriceRed        = Color(hex: 0xFF3444)
    static let zsSuccess         = Color(hex: 0x34C759)
    static let zsInfo            = Color(hex: 0x4A90E2)
    static let zsWarning         = Color(hex: 0xFF9F43)
}

// MARK: - 2. 间距与圆角 (Spacing & Radius)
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

// MARK: - 2.1 金刚区渐变 (Bento Tokens)
public extension Color {
    static let zsBentoConsultStart = Color(hex: 0xFF6EB4)
    static let zsBentoConsultEnd   = Color(hex: 0xFF9AD0)
    static let zsBentoTestStart    = Color(hex: 0x7C6DFF)
    static let zsBentoTestEnd      = Color(hex: 0xA79BFF)
    static let zsBentoHotlineStart = Color(hex: 0xFFA238)
    static let zsBentoHotlineEnd   = Color(hex: 0xFFC36B)
    static let zsBentoWikiStart    = Color(hex: 0x52A6FF)
    static let zsBentoWikiEnd      = Color(hex: 0x8AC5FF)
}

// MARK: - 3. 字体系统 (Typography)
public enum ZSFont {
    public static let display = Font.system(size: 26, weight: .bold).monospacedDigit()
    public static let h1      = Font.system(size: 20, weight: .semibold)
    public static let h2      = Font.system(size: 18, weight: .semibold)
    public static let h3      = Font.system(size: 16, weight: .semibold)
    public static let body    = Font.system(size: 14, weight: .regular)
    public static let sub     = Font.system(size: 12, weight: .regular)
    public static let caption = Font.system(size: 11, weight: .medium)
    public static let price   = Font.system(size: 18, weight: .bold).monospacedDigit()
}

// MARK: - 4. 通用视图修饰符 (Modifiers)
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
            .shadow(color: Color.black.opacity(0.04), radius: 6, x: 0, y: 2)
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
}

// MARK: - 5. 核心 UI Kit 组件 (Components)

/// 主行动胶囊按钮 (#FF883D)
public struct ZSPrimaryButton: View {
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
                .font(ZSFont.h3)
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(isEnabled ? Color.zsPrimary : Color.zsPrimary.opacity(0.45))
                .clipShape(Capsule())
        }
        .disabled(!isEnabled)
        .buttonStyle(ZSScaleButtonStyle())
    }
}

/// 次级描边按钮（如「上一题」）
public struct ZSOutlineButton: View {
    let title: String
    let action: () -> Void

    public init(_ title: String, action: @escaping () -> Void) {
        self.title = title
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 16, weight: .medium))
                .foregroundColor(.zsPrimary)
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(Color.zsPageBg)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(Color.zsPrimary, lineWidth: 1))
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
                    .frame(height: 44)
                    .background(Color.zsDarkAction)
            }
            .frame(width: 112)

            Button(action: onRightTap) {
                Text(rightTitle)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(Color.zsPrimary)
            }
        }
        .clipShape(Capsule())
    }
}

/// 擅长领域描边胶囊标签
public struct ZSTagView: View {
    let text: String
    var style: TagStyle = .specialty

    public enum TagStyle {
        case specialty  // 擅长领域：白底橙边橙字
        case verified   // 资质年审：淡橙底圆角4
        case signature  // 倾诉签名：浅蓝底蓝边蓝字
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
    }

    private var fgColor: Color {
        switch style {
        case .specialty, .verified: return .zsPrimary
        case .signature: return .zsInfo
        }
    }

    private var bgColor: Color {
        switch style {
        case .specialty: return .zsPageBg
        case .verified:  return .zsTintBg
        case .signature: return Color.zsInfo.opacity(0.08)
        }
    }

    private var borderColor: Color {
        switch style {
        case .specialty, .verified: return .zsTintBorder
        case .signature: return .zsInfo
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
                    .foregroundColor(isSelected ? .zsPrimary : Color(hex: 0xCCCCCC))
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
    }
}

private struct ZSScaleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
            .animation(.easeOut(duration: 0.15), value: configuration.isPressed)
    }
}

public extension Color {
  static let zsBentoConsultStart = Color(hex: 0xFF6EB4)
  static let zsBentoConsultEnd = Color(hex: 0xFF9AD0)
  static let zsBentoTestStart = Color(hex: 0xFF7C6DFF)
  static let zsBentoTestEnd = Color(hex: 0xFFA79BFF)
  static let zsBentoHotlineStart = Color(hex: 0xFFFFA238)
  static let zsBentoHotlineEnd = Color(hex: 0xFFFFC36B)
  static let zsBentoWikiStart = Color(hex: 0xFF52A6FF)
  static let zsBentoWikiEnd = Color(hex: 0xFF8AC5FF)
}
