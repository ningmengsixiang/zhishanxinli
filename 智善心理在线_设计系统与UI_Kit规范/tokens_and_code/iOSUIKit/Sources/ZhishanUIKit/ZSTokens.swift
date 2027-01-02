import UIKit

// MARK: - Design Tokens v2.3.0 (design-tokens.json)
// iOS 原生实现栈：Swift + UIKit（禁止在业务层硬编码颜色 / 字号 / 圆角 / 间距）

public extension UIColor {
    convenience init(zsHex hex: UInt32, alpha: CGFloat = 1.0) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255.0,
            green: CGFloat((hex >> 8) & 0xFF) / 255.0,
            blue: CGFloat(hex & 0xFF) / 255.0,
            alpha: alpha
        )
    }

    // 品牌色
    static let zsPrimary           = UIColor(zsHex: 0xFF883D)
    static let zsPrimaryPressed    = UIColor(zsHex: 0xE6732B)
    static let zsPrimaryDeep       = UIColor(zsHex: 0xE3782E)
    static let zsPrimarySoft       = UIColor(zsHex: 0xEA9460)
    static let zsGold              = UIColor(zsHex: 0xE3B64A)
    static let zsTintBg            = UIColor(zsHex: 0xFFF7F1)
    static let zsTintBorder        = UIColor(zsHex: 0xFAB484)

    // 背景色
    static let zsGradientStart     = UIColor(zsHex: 0xFFE1CB)
    static let zsGradientMid       = UIColor(zsHex: 0xFFEFE3)
    static let zsPageBg            = UIColor(zsHex: 0xFFFFFF)
    static let zsPageMutedBg       = UIColor(zsHex: 0xFAFAFA)
    static let zsCardBg            = UIColor(zsHex: 0xFFFFFF)
    static let zsInputBg           = UIColor(zsHex: 0xF7F7F7)
    static let zsDarkAction        = UIColor(zsHex: 0x2B2B2B)
    static let zsCounselorData     = UIColor(zsHex: 0xF1F6FF)
    static let zsCounselorEarnings = UIColor(zsHex: 0xFFF8F4)

    // 文字与边框
    static let zsTextPrimary       = UIColor(zsHex: 0x1E1F23)
    static let zsTextBody          = UIColor(zsHex: 0x333333)
    static let zsTextSecondary     = UIColor(zsHex: 0x666666)
    static let zsTextTertiary      = UIColor(zsHex: 0x999999)
    static let zsDivider           = UIColor(zsHex: 0xF0F0F0)
    static let zsBorderCard        = UIColor(zsHex: 0xEEEEEE)

    // 语义色
    static let zsPriceRed          = UIColor(zsHex: 0xFF3444)
    static let zsSuccess           = UIColor(zsHex: 0x34C759)
    static let zsInfo              = UIColor(zsHex: 0x4A90E2)
    static let zsWarning           = UIColor(zsHex: 0xFF9F43)
    static let zsWorkOnline        = UIColor(zsHex: 0x55CD79)

    // 状态色 stateColor
    static let zsFocusRing         = UIColor(zsHex: 0xFF883D)
    static let zsPrimaryAccessible = UIColor(zsHex: 0xBD5514)
    static let zsHoverBg           = UIColor(zsHex: 0xFFF7F1)
    static let zsPressedBg         = UIColor(zsHex: 0xFFEFE3)
    static let zsSelectedBg        = UIColor(zsHex: 0xFFF7F1)
    static let zsDisabledBg        = UIColor(zsHex: 0xF0F0F0)
    static let zsDisabledText      = UIColor(zsHex: 0xB3B3B3)
    static let zsSkeleton          = UIColor(zsHex: 0xF0F0F0)
    static let zsSkeletonHighlight = UIColor(zsHex: 0xF7F7F7)
    static let zsInfoBg            = UIColor(zsHex: 0xEBF4FF)
    static let zsSuccessBg         = UIColor(zsHex: 0xEAF9EE)
    static let zsWarningBg         = UIColor(zsHex: 0xFFF5E8)
    static let zsErrorBg           = UIColor(zsHex: 0xFFECEE)
    static let zsOverlay           = UIColor(zsHex: 0x000000, alpha: 0.45)

    // 图表与金刚区
    static let zsChart1            = UIColor(zsHex: 0xFF883D)
    static let zsChart2            = UIColor(zsHex: 0x4A90E2)
    static let zsChart3            = UIColor(zsHex: 0x34C759)
    static let zsChart4            = UIColor(zsHex: 0xE3B64A)
    static let zsChart5            = UIColor(zsHex: 0x9387FF)
    static let zsChart6            = UIColor(zsHex: 0xFF7DC2)
    static let zsBentoConsultStart = UIColor(zsHex: 0xFF7DC2)
    static let zsBentoConsultEnd   = UIColor(zsHex: 0xFF92D4)
    static let zsBentoTestStart    = UIColor(zsHex: 0x9387FF)
    static let zsBentoTestEnd      = UIColor(zsHex: 0xB19BFF)
    static let zsBentoHotlineStart = UIColor(zsHex: 0xFFA647)
    static let zsBentoHotlineEnd   = UIColor(zsHex: 0xFFBC4C)
    static let zsBentoWikiStart    = UIColor(zsHex: 0x5395FF)
    static let zsBentoWikiEnd      = UIColor(zsHex: 0x8DB9FF)
}

// MARK: - Layout Tokens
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

// MARK: - Typography (UIFont)
public enum ZSFont {
    public static let display = UIFont.systemFont(ofSize: 26, weight: .bold)
    public static let h1      = UIFont.systemFont(ofSize: 20, weight: .bold)
    public static let h2      = UIFont.systemFont(ofSize: 18, weight: .bold)
    public static let h3      = UIFont.systemFont(ofSize: 16, weight: .bold)
    public static let body    = UIFont.systemFont(ofSize: 14, weight: .regular)
    public static let sub     = UIFont.systemFont(ofSize: 12, weight: .regular)
    public static let caption = UIFont.systemFont(ofSize: 11, weight: .medium)
    public static let price   = UIFont.systemFont(ofSize: 18, weight: .bold)
    public static let bodyMedium = UIFont.systemFont(ofSize: 14, weight: .medium)
    public static let bodySemibold = UIFont.systemFont(ofSize: 14, weight: .semibold)
    public static let h1Heavy = UIFont.systemFont(ofSize: 20, weight: .heavy)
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

// MARK: - Shadow / Motion / Opacity / Z-Index
public enum ZSShadow {
    public static let cardColor = UIColor.black.withAlphaComponent(0.04)
    public static let cardRadius: CGFloat = 12
    public static let cardOffset = CGSize(width: 0, height: 2)

    public static let floatingColor = UIColor.black.withAlphaComponent(0.05)
    public static let floatingRadius: CGFloat = 10
    public static let floatingOffset = CGSize(width: 0, height: -2)

    public static let modalColor = UIColor.black.withAlphaComponent(0.12)
    public static let modalRadius: CGFloat = 24
    public static let modalOffset = CGSize(width: 0, height: 8)

    public static let focusColor = UIColor.zsFocusRing.withAlphaComponent(0.35)
    public static let focusRadius: CGFloat = 3
}

public enum ZSMotion {
    public static let durationFast: TimeInterval = 0.12
    public static let durationBase: TimeInterval = 0.20
    public static let durationSlow: TimeInterval = 0.30
    public static let standardCurve: UIView.AnimationOptions = [.curveEaseOut]
    public static let exitCurve: UIView.AnimationOptions = [.curveEaseIn]
}

public enum ZSOpacity {
    public static let disabled: CGFloat = 0.45
    public static let pressed: CGFloat = 0.12
    public static let backdrop: CGFloat = 0.45
    public static let watermark: CGFloat = 0.08
}

public enum ZSZIndex {
    public static let base = 0
    public static let sticky = 100
    public static let header = 200
    public static let tabbar = 300
    public static let overlay = 400
    public static let modal = 500
    public static let toast = 600
}

public enum ZSScreen {
    public static let pageMargin: CGFloat = 12
    public static let cardGap: CGFloat = 10
}

// MARK: - Shared helpers
public extension UIView {
    func zsPinToEdges(of view: UIView, insets: UIEdgeInsets = .zero) {
        translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            topAnchor.constraint(equalTo: view.topAnchor, constant: insets.top),
            leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: insets.left),
            trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -insets.right),
            bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -insets.bottom)
        ])
    }

    func zsApplyCardShadow(radius: CGFloat = ZSRadius.md) {
        layer.cornerRadius = radius
        layer.cornerCurve = .continuous
        layer.shadowColor = ZSShadow.cardColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = ZSShadow.cardOffset
        layer.shadowRadius = ZSShadow.cardRadius
        backgroundColor = .zsCardBg
    }
}

public extension UILabel {
    static func zs(_ text: String = "", font: UIFont = ZSFont.body,
                   color: UIColor = .zsTextPrimary, lines: Int = 0) -> UILabel {
        let label = UILabel()
        label.text = text
        label.font = font
        label.textColor = color
        label.numberOfLines = lines
        label.translatesAutoresizingMaskIntoConstraints = false
        return label
    }
}

public extension UIButton {
    static func zsSystem(_ symbolName: String, pointSize: CGFloat = 18,
                         weight: UIImage.SymbolWeight = .medium,
                         tint: UIColor = .zsTextPrimary) -> UIButton {
        let button = UIButton(type: .system)
        let config = UIImage.SymbolConfiguration(pointSize: pointSize, weight: weight)
        button.setImage(UIImage(systemName: symbolName, withConfiguration: config), for: .normal)
        button.tintColor = tint
        button.translatesAutoresizingMaskIntoConstraints = false
        return button
    }
}

/// 品牌暖桃渐变（首页 / 登录页头部）；UIKit 背景视图。
public final class ZSWarmGradientView: UIView {
    public override class var layerClass: AnyClass { CAGradientLayer.self }
    public var gradientLayer: CAGradientLayer { layer as! CAGradientLayer }

    public init(loginVariant: Bool = false) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        gradientLayer.colors = loginVariant
            ? [UIColor(zsHex: 0xFFE8D5).cgColor, UIColor(zsHex: 0xFFFDFC).cgColor]
            : [UIColor.zsGradientStart.cgColor, UIColor.zsGradientMid.cgColor, UIColor.white.cgColor]
        gradientLayer.locations = loginVariant ? [0.0, 1.0] : [0.0, 0.55, 1.0]
        gradientLayer.startPoint = CGPoint(x: 0.5, y: 0)
        gradientLayer.endPoint = CGPoint(x: 0.5, y: 1)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

public enum ZSGradient {
    public static func linear(colors: [UIColor], start: CGPoint = CGPoint(x: 0.5, y: 0), end: CGPoint = CGPoint(x: 0.5, y: 1)) -> CAGradientLayer {
        let layer = CAGradientLayer()
        layer.colors = colors.map { $0.cgColor }
        layer.startPoint = start
        layer.endPoint = end
        return layer
    }
}
