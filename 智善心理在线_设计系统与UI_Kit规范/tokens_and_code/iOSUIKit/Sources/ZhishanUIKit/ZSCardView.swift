import UIKit

/// 标准卡片容器：白底、12pt 连续圆角、卡片阴影、默认 16pt 内边距。
public final class ZSCardView: UIView {
    public let contentStack = UIStackView()
    private let insets: UIEdgeInsets

    public init(insets: UIEdgeInsets = UIEdgeInsets(top: 16, left: 16, bottom: 16, right: 16),
                cornerRadius: CGFloat = ZSRadius.md, shadow: Bool = true) {
        self.insets = insets
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsCardBg
        layer.cornerRadius = cornerRadius
        layer.cornerCurve = .continuous
        if shadow {
            layer.shadowColor = ZSShadow.cardColor.cgColor
            layer.shadowOpacity = 1
            layer.shadowOffset = ZSShadow.cardOffset
            layer.shadowRadius = ZSShadow.cardRadius
        }
        contentStack.axis = .vertical
        contentStack.spacing = ZSSpacing.sm
        contentStack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(contentStack)
        NSLayoutConstraint.activate([
            contentStack.topAnchor.constraint(equalTo: topAnchor, constant: insets.top),
            contentStack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: insets.left),
            contentStack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -insets.right),
            contentStack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -insets.bottom)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public func addArranged(_ view: UIView) { contentStack.addArrangedSubview(view) }
}

/// 价格：¥ + 大数字 + «起» 后缀；0 显示「免费」。
public final class ZSPriceLabel: UIView {
    private let stack = UIStackView()
    private let symbolLabel = UILabel()
    private let amountLabel = UILabel()
    private let suffixLabel = UILabel()

    public init(amount: String = "0", suffix: String = "起", fontSize: CGFloat = 18) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        stack.axis = .horizontal
        stack.alignment = .lastBaseline
        stack.spacing = 1
        stack.translatesAutoresizingMaskIntoConstraints = false

        symbolLabel.text = "¥"
        symbolLabel.font = UIFont.systemFont(ofSize: fontSize * 0.72, weight: .bold)
        amountLabel.font = UIFont.monospacedDigitSystemFont(ofSize: fontSize, weight: .bold)
        suffixLabel.font = ZSFont.caption
        [symbolLabel, amountLabel, suffixLabel].forEach {
            $0.textColor = .zsPriceRed
        }
        [symbolLabel, amountLabel, suffixLabel].forEach { stack.addArrangedSubview($0) }
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: topAnchor),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor)
        ])
        set(amount: amount, suffix: suffix)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public func set(amount: String, suffix: String = "起") {
        let isFree = amount == "0" || amount == "0.00"
        symbolLabel.isHidden = isFree
        suffixLabel.isHidden = isFree || suffix.isEmpty
        amountLabel.text = isFree ? "免费" : amount
        suffixLabel.text = suffix
    }
}
