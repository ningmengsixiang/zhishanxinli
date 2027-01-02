import UIKit

public enum ZSButtonStyle: String {
    case primary, outline, dark, ghost, small, link, circleOnline, circleBusy
}

/// 品牌按钮（UIKit）：主 / 描边 / 深色 / 幽灵 / 小号 / 文字 / 圆形图标。
/// 高度：controlLg 46pt；ghost/small 32pt；min 命中高度通过 hitTestEdgeInsets 扩展至 44pt。
public final class ZSButton: UIButton {
    public var style: ZSButtonStyle = .primary { didSet { applyStyle() } }
    public var accessible: Bool = false { didSet { applyStyle() } }
    public var isLoading: Bool = false { didSet { updateLoading() } }
    public var loadingText: String = "处理中…"

    private let spinner = UIActivityIndicatorView(style: .medium)
    private var originalTitle: String?

    public init(title: String, style: ZSButtonStyle = .primary) {
        super.init(frame: .zero)
        self.style = style
        setTitle(title, for: .normal)
        titleLabel?.font = (style == .small || style == .ghost) ? ZSFont.sub : ZSFont.h3
        titleLabel?.adjustsFontForContentSizeCategory = true
        spinner.hidesWhenStopped = true
        spinner.translatesAutoresizingMaskIntoConstraints = false
        addSubview(spinner)
        NSLayoutConstraint.activate([
            spinner.centerYAnchor.constraint(equalTo: centerYAnchor),
            spinner.trailingAnchor.constraint(equalTo: titleLabel!.leadingAnchor, constant: -ZSSpacing.sm)
        ])
        translatesAutoresizingMaskIntoConstraints = false
        applyStyle()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public override var intrinsicContentSize: CGSize {
        let h: CGFloat = (style == .ghost || style == .small) ? ZSSize.controlSm
            : (style == .circleOnline || style == .circleBusy) ? 28
            : ZSSize.controlLg
        return CGSize(width: super.intrinsicContentSize.width + ZSSpacing.lg * 2, height: h)
    }

    public override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.88 : (isEnabled ? 1 : ZSOpacity.disabled) }
    }

    public override var isEnabled: Bool {
        didSet { alpha = isEnabled ? 1 : ZSOpacity.disabled }
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        if style == .primary || style == .outline || style == .dark || style == .ghost || style == .small {
            layer.cornerRadius = bounds.height / 2
        }
    }

    private func applyStyle() {
        layer.cornerCurve = .continuous
        titleLabel?.font = (style == .small || style == .ghost) ? ZSFont.sub : ZSFont.h3
        setTitleColor(.white, for: .normal)
        switch style {
        case .primary:
            backgroundColor = accessible ? .zsPrimaryAccessible : .zsPrimary
            setTitleColor(.white, for: .normal)
            layer.borderWidth = 0
        case .outline:
            backgroundColor = .zsPageBg
            setTitleColor(.zsPrimary, for: .normal)
            layer.borderWidth = 1
            layer.borderColor = UIColor.zsPrimary.cgColor
        case .dark:
            backgroundColor = .zsDarkAction
            setTitleColor(.white, for: .normal)
            layer.borderWidth = 0
        case .ghost, .small:
            backgroundColor = .zsPageBg
            setTitleColor(.zsTextPrimary, for: .normal)
            layer.borderWidth = 1
            layer.borderColor = UIColor.zsBorderCard.cgColor
        case .link:
            backgroundColor = .clear
            setTitleColor(.zsInfo, for: .normal)
            titleLabel?.font = ZSFont.body
            layer.borderWidth = 0
        case .circleOnline, .circleBusy:
            backgroundColor = style == .circleOnline ? .zsPrimary : .zsPriceRed
            setTitleColor(.white, for: .normal)
            layer.borderWidth = 0
            layer.cornerRadius = 14
        }
    }

    private func updateLoading() {
        if isLoading {
            originalTitle = originalTitle ?? title(for: .normal)
            setTitle(loadingText, for: .normal)
            spinner.color = style == .outline || style == .ghost || style == .link ? .zsPrimary : .white
            spinner.startAnimating()
            isEnabled = false
        } else {
            if let originalTitle { setTitle(originalTitle, for: .normal) }
            spinner.stopAnimating()
            isEnabled = true
        }
    }

    public override func point(inside point: CGPoint, with event: UIEvent?) -> Bool {
        let target = max(ZSSize.touchTarget, bounds.height)
        let dx = min(0, (bounds.width - max(bounds.width, ZSSize.touchTarget)) / 2)
        let dy = min(0, (bounds.height - target) / 2)
        return bounds.insetBy(dx: dx, dy: dy).contains(point)
    }
}

/// 咨询师 / 倾诉详情底部双拼吸底栏：左 42% 深色、右 58% 品牌橙，整条 pill。
public final class ZSSplitActionBar: UIView {
    public let leadingButton = ZSButton(title: "先聊聊", style: .dark)
    public let trailingButton = ZSButton(title: "去预约", style: .primary)
    private let stack = UIStackView()

    public init(leadingTitle: String, trailingTitle: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsDarkAction
        layer.cornerRadius = ZSSize.controlLg / 2
        layer.cornerCurve = .continuous
        clipsToBounds = true

        leadingButton.setTitle(leadingTitle, for: .normal)
        trailingButton.setTitle(trailingTitle, for: .normal)
        [leadingButton, trailingButton].forEach {
            $0.translatesAutoresizingMaskIntoConstraints = false
            $0.layer.cornerRadius = 0
        }
        stack.axis = .horizontal
        stack.distribution = .fill
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.addArrangedSubview(leadingButton)
        stack.addArrangedSubview(trailingButton)
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: ZSSize.controlLg),
            stack.topAnchor.constraint(equalTo: topAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor),
            leadingButton.widthAnchor.constraint(equalTo: widthAnchor, multiplier: 0.42)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}
