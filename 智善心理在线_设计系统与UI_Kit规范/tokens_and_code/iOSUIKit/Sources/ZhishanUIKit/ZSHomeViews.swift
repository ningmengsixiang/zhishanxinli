import UIKit

// MARK: - 首页金刚区 2×2
public struct ZSBentoItem {
    public let title: String
    public let subtitle: String
    public let gradient: [UIColor]
    public let symbol: String
    public init(title: String, subtitle: String, gradient: [UIColor], symbol: String) {
        self.title = title
        self.subtitle = subtitle
        self.gradient = gradient
        self.symbol = symbol
    }
}

public final class ZSBentoCardView: UIControl {
    private let gradient = CAGradientLayer()
    private let onTap: (() -> Void)?

    public init(item: ZSBentoItem, onTap: (() -> Void)? = nil) {
        self.onTap = onTap
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = ZSRadius.md
        layer.cornerCurve = .continuous
        clipsToBounds = true
        gradient.colors = item.gradient.map { $0.cgColor }
        gradient.startPoint = CGPoint(x: 0, y: 0)
        gradient.endPoint = CGPoint(x: 1, y: 1)
        layer.insertSublayer(gradient, at: 0)

        let title = UILabel.zs(item.title, font: UIFont.systemFont(ofSize: 17, weight: .heavy), color: .white, lines: 1)
        let subtitle = UILabel.zs(item.subtitle, font: UIFont.systemFont(ofSize: 11, weight: .semibold), color: .white.withAlphaComponent(0.92), lines: 1)
        let textStack = UIStackView(arrangedSubviews: [title, subtitle])
        textStack.axis = .vertical
        textStack.spacing = 2
        textStack.translatesAutoresizingMaskIntoConstraints = false

        let config = UIImage.SymbolConfiguration(pointSize: 40, weight: .regular)
        let icon = UIImageView(image: UIImage(systemName: item.symbol, withConfiguration: config))
        icon.tintColor = UIColor.white.withAlphaComponent(0.86)
        icon.contentMode = .scaleAspectFit
        icon.translatesAutoresizingMaskIntoConstraints = false

        addSubview(textStack)
        addSubview(icon)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 76),
            textStack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.md),
            textStack.centerYAnchor.constraint(equalTo: centerYAnchor),
            textStack.trailingAnchor.constraint(lessThanOrEqualTo: icon.leadingAnchor, constant: -4),
            icon.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -8),
            icon.centerYAnchor.constraint(equalTo: centerYAnchor),
            icon.widthAnchor.constraint(equalToConstant: 46),
            icon.heightAnchor.constraint(equalToConstant: 46)
        ])
        addTarget(self, action: #selector(tapped), for: .touchUpInside)
        isAccessibilityElement = true
        accessibilityLabel = "\(item.title)，\(item.subtitle)"
        accessibilityTraits = .button
        addTarget(self, action: #selector(pressDown), for: .touchDown)
        addTarget(self, action: #selector(pressUp), for: [.touchUpInside, .touchUpOutside, .touchCancel])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public override func layoutSubviews() {
        super.layoutSubviews()
        gradient.frame = bounds
    }
    @objc private func tapped() { onTap?() }
    @objc private func pressDown() { alpha = 0.9 }
    @objc private func pressUp() { alpha = 1 }
}

public final class ZSBentoGridView: UIView {
    public init(items: [ZSBentoItem], onTap: ((Int) -> Void)? = nil) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        let rows = UIStackView()
        rows.axis = .vertical
        rows.spacing = 10
        rows.translatesAutoresizingMaskIntoConstraints = false
        for rowIndex in 0..<2 {
            let row = UIStackView()
            row.axis = .horizontal
            row.spacing = 10
            row.distribution = .fillEqually
            for col in 0..<2 {
                let index = rowIndex * 2 + col
                if index < items.count {
                    row.addArrangedSubview(ZSBentoCardView(item: items[index]) { onTap?(index) })
                } else {
                    row.addArrangedSubview(UIView())
                }
            }
            rows.addArrangedSubview(row)
        }
        addSubview(rows)
        NSLayoutConstraint.activate([
            rows.topAnchor.constraint(equalTo: topAnchor),
            rows.leadingAnchor.constraint(equalTo: leadingAnchor),
            rows.trailingAnchor.constraint(equalTo: trailingAnchor),
            rows.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
    }

    public static var defaultItems: [ZSBentoItem] {
        [
            ZSBentoItem(title: "心理咨询", subtitle: "专业咨询师 1 对 1", gradient: [.zsBentoConsultStart, .zsBentoConsultEnd], symbol: "heart.fill"),
            ZSBentoItem(title: "心理测评", subtitle: "科学量表 了解自己", gradient: [.zsBentoTestStart, .zsBentoTestEnd], symbol: "list.clipboard.fill"),
            ZSBentoItem(title: "倾诉热线", subtitle: "24 小时温暖陪伴", gradient: [.zsBentoHotlineStart, .zsBentoHotlineEnd], symbol: "phone.fill"),
            ZSBentoItem(title: "心理百科", subtitle: "专业科普 每日更新", gradient: [.zsBentoWikiStart, .zsBentoWikiEnd], symbol: "book.fill")
        ]
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

// MARK: - 5 列分类入口
public final class ZSCategoryGridView: UIView {
    private var onTap: ((Int) -> Void)?
    public init(items: [(title: String, symbol: String)], onTap: ((Int) -> Void)? = nil) {
        self.onTap = onTap
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsCardBg
        layer.cornerRadius = ZSRadius.md
        layer.cornerCurve = .continuous
        layer.shadowColor = ZSShadow.cardColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = ZSShadow.cardOffset
        layer.shadowRadius = ZSShadow.cardRadius

        let stack = UIStackView()
        stack.axis = .horizontal
        stack.distribution = .fillEqually
        stack.translatesAutoresizingMaskIntoConstraints = false
        for (index, item) in items.prefix(5).enumerated() {
            let button = UIControl()
            button.tag = index
            button.addTarget(self, action: #selector(tapped(_:)), for: .touchUpInside)
            let config = UIImage.SymbolConfiguration(pointSize: 22, weight: .regular)
            let icon = UIImageView(image: UIImage(systemName: item.symbol, withConfiguration: config))
            icon.tintColor = .zsTextBody
            icon.contentMode = .scaleAspectFit
            icon.translatesAutoresizingMaskIntoConstraints = false
            let label = UILabel.zs(item.title, font: UIFont.systemFont(ofSize: 12, weight: .semibold), color: .zsTextBody, lines: 1)
            label.textAlignment = .center
            button.addSubview(icon)
            button.addSubview(label)
            NSLayoutConstraint.activate([
                icon.topAnchor.constraint(equalTo: button.topAnchor, constant: 8),
                icon.centerXAnchor.constraint(equalTo: button.centerXAnchor),
                icon.widthAnchor.constraint(equalToConstant: 26),
                icon.heightAnchor.constraint(equalToConstant: 26),
                label.topAnchor.constraint(equalTo: icon.bottomAnchor, constant: 4),
                label.leadingAnchor.constraint(equalTo: button.leadingAnchor),
                label.trailingAnchor.constraint(equalTo: button.trailingAnchor),
                label.bottomAnchor.constraint(equalTo: button.bottomAnchor, constant: -6)
            ])
            stack.addArrangedSubview(button)
        }
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 6),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 6),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -6),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -6)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    @objc private func tapped(_ sender: UIControl) { onTap?(sender.tag) }
}

// MARK: - 咨询指南条
public final class ZSGuideBarView: UIControl {
    public init(question: String = "第一次做心理咨询，我该准备什么？", onTap: (() -> Void)? = nil) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .white
        layer.cornerRadius = ZSRadius.md
        layer.borderWidth = 1
        layer.borderColor = UIColor.zsTintBorder.cgColor
        self.onTap = onTap

        let icon = UIImageView(image: UIImage(systemName: "book.closed.fill"))
        icon.tintColor = .zsPrimary
        icon.translatesAutoresizingMaskIntoConstraints = false
        let guide = UILabel.zs("咨询指南", font: UIFont.systemFont(ofSize: 13, weight: .heavy), color: .zsPrimary, lines: 1)
        let questionLabel = UILabel.zs(question, font: UIFont.systemFont(ofSize: 13.5, weight: .medium), color: .zsTextPrimary, lines: 1)
        questionLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        let arrow = UIImageView(image: UIImage(systemName: "chevron.right"))
        arrow.tintColor = .zsTextTertiary
        arrow.translatesAutoresizingMaskIntoConstraints = false
        let stack = UIStackView(arrangedSubviews: [icon, guide, questionLabel, arrow])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 6
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 42),
            icon.widthAnchor.constraint(equalToConstant: 22),
            icon.heightAnchor.constraint(equalToConstant: 22),
            arrow.widthAnchor.constraint(equalToConstant: 12),
            arrow.heightAnchor.constraint(equalToConstant: 14),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.md),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.md),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor)
        ])
        addTarget(self, action: #selector(tapped), for: .touchUpInside)
    }

    private var onTap: (() -> Void)?
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    @objc private func tapped() { onTap?() }
}

// MARK: - 咨询师工作台数据卡（浅蓝 / 浅橙标题条）
public struct ZSDataMetric {
    public let value: String
    public let title: String
    public let subtitle: String?
    public init(value: String, title: String, subtitle: String? = nil) {
        self.value = value
        self.title = title
        self.subtitle = subtitle
    }
}

public final class ZSCounselorDataCardView: UIView {
    public init(title: String, symbol: String, headerColor: UIColor, metrics: [ZSDataMetric],
                accent: UIColor = .zsPrimary) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsCardBg
        layer.cornerRadius = ZSRadius.lg
        layer.cornerCurve = .continuous
        layer.shadowColor = ZSShadow.cardColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = ZSShadow.cardOffset
        layer.shadowRadius = ZSShadow.cardRadius

        let header = UIView()
        header.backgroundColor = headerColor
        header.layer.cornerRadius = ZSRadius.lg
        header.layer.maskedCorners = [.layerMinXMinYCorner, .layerMaxXMinYCorner]
        header.translatesAutoresizingMaskIntoConstraints = false
        let icon = UIImageView(image: UIImage(systemName: symbol))
        icon.tintColor = accent
        icon.translatesAutoresizingMaskIntoConstraints = false
        let titleLabel = UILabel.zs(title, font: ZSFont.bodySemibold, color: .zsTextPrimary, lines: 1)
        header.addSubview(icon)
        header.addSubview(titleLabel)
        NSLayoutConstraint.activate([
            header.heightAnchor.constraint(equalToConstant: 42),
            icon.leadingAnchor.constraint(equalTo: header.leadingAnchor, constant: ZSSpacing.md),
            icon.centerYAnchor.constraint(equalTo: header.centerYAnchor),
            icon.widthAnchor.constraint(equalToConstant: 18),
            icon.heightAnchor.constraint(equalToConstant: 18),
            titleLabel.leadingAnchor.constraint(equalTo: icon.trailingAnchor, constant: 6),
            titleLabel.centerYAnchor.constraint(equalTo: header.centerYAnchor),
            titleLabel.trailingAnchor.constraint(lessThanOrEqualTo: header.trailingAnchor, constant: -ZSSpacing.md)
        ])

        let metricsRow = UIStackView()
        metricsRow.axis = .horizontal
        metricsRow.distribution = .fillEqually
        metricsRow.translatesAutoresizingMaskIntoConstraints = false
        metrics.forEach { metric in
            let value = UILabel.zs(metric.value, font: UIFont.monospacedDigitSystemFont(ofSize: 22, weight: .heavy), color: .zsTextPrimary, lines: 1)
            value.textAlignment = .center
            let name = UILabel.zs(metric.title, font: ZSFont.sub, color: .zsTextSecondary, lines: 1)
            name.textAlignment = .center
            let column = UIStackView(arrangedSubviews: [value, name])
            column.axis = .vertical
            column.spacing = 4
            if let subtitle = metric.subtitle {
                let sub = UILabel.zs(subtitle, font: UIFont.systemFont(ofSize: 11, weight: .medium), color: accent, lines: 1)
                sub.textAlignment = .center
                column.addArrangedSubview(sub)
            }
            metricsRow.addArrangedSubview(column)
        }

        let cardStack = UIStackView(arrangedSubviews: [header, metricsRow])
        cardStack.axis = .vertical
        cardStack.spacing = 0
        cardStack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(cardStack)
        NSLayoutConstraint.activate([
            cardStack.topAnchor.constraint(equalTo: topAnchor),
            cardStack.leadingAnchor.constraint(equalTo: leadingAnchor),
            cardStack.trailingAnchor.constraint(equalTo: trailingAnchor),
            cardStack.bottomAnchor.constraint(equalTo: bottomAnchor),
            metricsRow.topAnchor.constraint(equalTo: header.bottomAnchor, constant: ZSSpacing.md),
            metricsRow.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.sm),
            metricsRow.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.sm),
            metricsRow.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -ZSSpacing.md)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

// MARK: - 工作台 3×2 快捷入口
public final class ZSQuickGridView: UIView {
    private var onTap: ((Int) -> Void)?
    public init(items: [(title: String, symbol: String, tint: UIColor, bg: UIColor)], onTap: ((Int) -> Void)? = nil) {
        self.onTap = onTap
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        let rows = UIStackView()
        rows.axis = .vertical
        rows.spacing = 10
        rows.translatesAutoresizingMaskIntoConstraints = false
        let rowsCount = Int(ceil(Double(items.count) / 3.0))
        for row in 0..<rowsCount {
            let rowStack = UIStackView()
            rowStack.axis = .horizontal
            rowStack.distribution = .fillEqually
            rowStack.spacing = 10
            for col in 0..<3 {
                let index = row * 3 + col
                if index < items.count {
                    rowStack.addArrangedSubview(makeItem(index: index, item: items[index]))
                } else {
                    rowStack.addArrangedSubview(UIView())
                }
            }
            rows.addArrangedSubview(rowStack)
        }
        addSubview(rows)
        NSLayoutConstraint.activate([
            rows.topAnchor.constraint(equalTo: topAnchor),
            rows.leadingAnchor.constraint(equalTo: leadingAnchor),
            rows.trailingAnchor.constraint(equalTo: trailingAnchor),
            rows.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
    }

    private func makeItem(index: Int, item: (title: String, symbol: String, tint: UIColor, bg: UIColor)) -> UIView {
        let card = UIControl()
        card.tag = index
        card.backgroundColor = .zsCardBg
        card.layer.cornerRadius = 14
        card.layer.cornerCurve = .continuous
        card.layer.shadowColor = ZSShadow.cardColor.cgColor
        card.layer.shadowOpacity = 1
        card.layer.shadowOffset = ZSShadow.cardOffset
        card.layer.shadowRadius = ZSShadow.cardRadius
        card.addTarget(self, action: #selector(tapped(_:)), for: .touchUpInside)
        let circle = UIView()
        circle.backgroundColor = item.bg
        circle.layer.cornerRadius = 18
        circle.translatesAutoresizingMaskIntoConstraints = false
        let icon = UIImageView(image: UIImage(systemName: item.symbol))
        icon.tintColor = item.tint
        icon.contentMode = .scaleAspectFit
        icon.translatesAutoresizingMaskIntoConstraints = false
        circle.addSubview(icon)
        let label = UILabel.zs(item.title, font: UIFont.systemFont(ofSize: 12, weight: .bold), color: .zsTextPrimary, lines: 1)
        label.textAlignment = .center
        card.addSubview(circle)
        card.addSubview(label)
        NSLayoutConstraint.activate([
            circle.topAnchor.constraint(equalTo: card.topAnchor, constant: 10),
            circle.centerXAnchor.constraint(equalTo: card.centerXAnchor),
            circle.widthAnchor.constraint(equalToConstant: 36),
            circle.heightAnchor.constraint(equalToConstant: 36),
            icon.centerXAnchor.constraint(equalTo: circle.centerXAnchor),
            icon.centerYAnchor.constraint(equalTo: circle.centerYAnchor),
            icon.widthAnchor.constraint(equalToConstant: 18),
            icon.heightAnchor.constraint(equalToConstant: 18),
            label.topAnchor.constraint(equalTo: circle.bottomAnchor, constant: 6),
            label.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 4),
            label.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -4),
            label.bottomAnchor.constraint(equalTo: card.bottomAnchor, constant: -10)
        ])
        return card
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    @objc private func tapped(_ sender: UIControl) { onTap?(sender.tag) }
}