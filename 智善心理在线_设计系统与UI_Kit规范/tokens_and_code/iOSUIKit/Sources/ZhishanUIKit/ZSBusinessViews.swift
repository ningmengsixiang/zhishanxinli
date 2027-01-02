import UIKit

/// 测评选项：高 46pt、pill；未选中白底 + 浅边框 + 空心圈；选中浅橙底 + 橙边框 + 实心橙点。
public final class ZSTestOptionView: UIControl {
    private let label = UILabel()
    private let radio = UIView()
    private let radioDot = UIView()
    public var isChosen: Bool = false { didSet { applyStyle() } }

    public init(text: String, selected: Bool = false) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = ZSSize.controlLg / 2
        layer.cornerCurve = .continuous
        label.text = text
        label.font = ZSFont.body
        label.textColor = .zsTextPrimary
        label.numberOfLines = 1
        label.translatesAutoresizingMaskIntoConstraints = false
        radio.layer.cornerRadius = 9
        radio.layer.borderWidth = 1.5
        radio.translatesAutoresizingMaskIntoConstraints = false
        radioDot.layer.cornerRadius = 4.5
        radioDot.translatesAutoresizingMaskIntoConstraints = false
        radio.addSubview(radioDot)
        addSubview(label)
        addSubview(radio)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: ZSSize.controlLg),
            label.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.lg),
            label.centerYAnchor.constraint(equalTo: centerYAnchor),
            label.trailingAnchor.constraint(lessThanOrEqualTo: radio.leadingAnchor, constant: -ZSSpacing.sm),
            radio.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.lg),
            radio.centerYAnchor.constraint(equalTo: centerYAnchor),
            radio.widthAnchor.constraint(equalToConstant: 18),
            radio.heightAnchor.constraint(equalToConstant: 18),
            radioDot.centerXAnchor.constraint(equalTo: radio.centerXAnchor),
            radioDot.centerYAnchor.constraint(equalTo: radio.centerYAnchor),
            radioDot.widthAnchor.constraint(equalToConstant: 9),
            radioDot.heightAnchor.constraint(equalToConstant: 9)
        ])
        addTarget(self, action: #selector(toggle), for: .touchUpInside)
        self.isChosen = selected
        applyStyle()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    @objc private func toggle() {
        isChosen.toggle()
        sendActions(for: .valueChanged)
    }

    private func applyStyle() {
        backgroundColor = isChosen ? .zsTintBg : .white
        layer.borderWidth = 1
        layer.borderColor = (isChosen ? UIColor.zsTintBorder : UIColor.zsBorderCard).cgColor
        radio.layer.borderColor = (isChosen ? UIColor.zsPrimary : UIColor.zsDisabledText).cgColor
        radioDot.backgroundColor = isChosen ? .zsPrimary : .clear
        accessibilityTraits = isChosen ? [.button, .selected] : .button
    }
}

/// 交易保障条：品牌浅底、顶部 16pt 圆角、4 项权益词。
public final class ZSGuaranteeBar: UIView {
    public init(items: [String] = ["官方认证", "隐私保护", "不满意重约", "售后保障"]) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsTintBg
        layer.cornerRadius = ZSRadius.lg
        layer.maskedCorners = [.layerMinXMinYCorner, .layerMaxXMinYCorner]
        layer.cornerCurve = .continuous

        let title = UILabel.zs("交易保障", font: ZSFont.bodySemibold, color: .zsTextPrimary, lines: 1)
        let shield = UIImageView(image: UIImage(systemName: "checkmark.shield.fill"))
        shield.tintColor = .zsPrimary
        shield.translatesAutoresizingMaskIntoConstraints = false
        let row = UIStackView(arrangedSubviews: [shield, title])
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = 6
        row.translatesAutoresizingMaskIntoConstraints = false

        let itemRow = UIStackView()
        itemRow.axis = .horizontal
        itemRow.distribution = .fillEqually
        itemRow.spacing = ZSSpacing.xs
        itemRow.translatesAutoresizingMaskIntoConstraints = false
        items.forEach { text in
            let label = UILabel.zs(text, font: ZSFont.sub, color: .zsPrimary, lines: 1)
            label.textAlignment = .center
            itemRow.addArrangedSubview(label)
        }

        addSubview(row)
        addSubview(itemRow)
        NSLayoutConstraint.activate([
            shield.widthAnchor.constraint(equalToConstant: 18),
            shield.heightAnchor.constraint(equalToConstant: 18),
            row.topAnchor.constraint(equalTo: topAnchor, constant: ZSSpacing.md),
            row.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.lg),
            itemRow.topAnchor.constraint(equalTo: row.bottomAnchor, constant: ZSSpacing.sm),
            itemRow.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.sm),
            itemRow.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.sm),
            itemRow.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -ZSSpacing.md)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

/// 咨询师推荐横卡：左图 106×126pt、右 5 行信息、底部价格红。
public final class ZSCounselorCardView: UIView {
    private let photoView = UIImageView()
    private let photoPlaceholder = UIView()
    public let actionButton = UIButton(type: .system)

    public init(name: String, credential: String, hours: String, reviews: String,
                tags: [String], city: String, price: String, availableText: String = "今天17点 | 可约") {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsCardBg
        layer.cornerRadius = ZSRadius.md
        layer.cornerCurve = .continuous
        layer.shadowColor = ZSShadow.cardColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = ZSShadow.cardOffset
        layer.shadowRadius = ZSShadow.cardRadius
        clipsToBounds = false

        let photoContainer = UIView()
        photoContainer.translatesAutoresizingMaskIntoConstraints = false
        photoContainer.backgroundColor = .zsTintBg
        photoContainer.layer.cornerRadius = ZSRadius.md
        photoContainer.layer.maskedCorners = [.layerMinXMinYCorner, .layerMinXMaxYCorner]
        photoContainer.clipsToBounds = true

        photoPlaceholder.backgroundColor = UIColor(zsHex: 0xFFE8D8)
        photoPlaceholder.translatesAutoresizingMaskIntoConstraints = false
        let initial = UILabel.zs(String(name.prefix(1)), font: UIFont.systemFont(ofSize: 36, weight: .bold), color: .zsPrimary, lines: 1)
        initial.textAlignment = .center
        photoContainer.addSubview(photoPlaceholder)
        photoContainer.addSubview(initial)

        let strip = UIStackView()
        strip.axis = .horizontal
        strip.distribution = .fillEqually
        strip.translatesAutoresizingMaskIntoConstraints = false
        let left = UILabel.zs("可约", font: UIFont.systemFont(ofSize: 9, weight: .semibold), color: .white, lines: 1)
        left.textAlignment = .center
        left.backgroundColor = .zsPrimary
        let right = UILabel.zs(availableText, font: UIFont.systemFont(ofSize: 9, weight: .semibold), color: .white, lines: 1)
        right.textAlignment = .center
        right.backgroundColor = UIColor(zsHex: 0x2B2B2B, alpha: 0.72)
        strip.addArrangedSubview(left)
        strip.addArrangedSubview(right)
        photoContainer.addSubview(strip)
        addSubview(photoContainer)

        let nameLabel = UILabel.zs(name, font: ZSFont.h3, color: .zsTextPrimary, lines: 1)
        let verified = ZSTagView(text: "年审", type: .verified)
        let nameRow = UIStackView(arrangedSubviews: [nameLabel, verified, UIView()])
        nameRow.axis = .horizontal
        nameRow.alignment = .center
        nameRow.spacing = 6

        let credentialLabel = UILabel.zs(credential, font: ZSFont.sub, color: .zsTextSecondary, lines: 1)
        let metricLabel = UILabel.zs("\(hours) 经验  |  \(reviews) 条口碑", font: UIFont.systemFont(ofSize: 10.5, weight: .regular), color: .zsTextBody, lines: 1)

        let tagRow = UIStackView()
        tagRow.axis = .horizontal
        tagRow.spacing = 6
        tagRow.alignment = .center
        tags.prefix(3).forEach { tagRow.addArrangedSubview(ZSTagView(text: $0, type: .specialty)) }
        tagRow.addArrangedSubview(UIView())

        let cityLabel = UILabel.zs(city, font: UIFont.systemFont(ofSize: 10, weight: .regular), color: .zsTextTertiary, lines: 1)
        let priceLabel = ZSPriceLabel(amount: price, suffix: "起", fontSize: 16)
        let bottomRow = UIStackView(arrangedSubviews: [cityLabel, UIView(), priceLabel])
        bottomRow.axis = .horizontal
        bottomRow.alignment = .lastBaseline
        bottomRow.spacing = 6

        let infoStack = UIStackView(arrangedSubviews: [nameRow, credentialLabel, metricLabel, tagRow, bottomRow])
        infoStack.axis = .vertical
        infoStack.spacing = 5
        infoStack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(infoStack)

        NSLayoutConstraint.activate([
            photoContainer.topAnchor.constraint(equalTo: topAnchor),
            photoContainer.leadingAnchor.constraint(equalTo: leadingAnchor),
            photoContainer.widthAnchor.constraint(equalToConstant: 106),
            photoContainer.heightAnchor.constraint(equalToConstant: 126),
            photoContainer.bottomAnchor.constraint(equalTo: bottomAnchor),
            photoPlaceholder.topAnchor.constraint(equalTo: photoContainer.topAnchor),
            photoPlaceholder.leadingAnchor.constraint(equalTo: photoContainer.leadingAnchor),
            photoPlaceholder.trailingAnchor.constraint(equalTo: photoContainer.trailingAnchor),
            photoPlaceholder.bottomAnchor.constraint(equalTo: photoContainer.bottomAnchor),
            initial.centerXAnchor.constraint(equalTo: photoContainer.centerXAnchor),
            initial.centerYAnchor.constraint(equalTo: photoContainer.centerYAnchor, constant: -8),
            strip.leadingAnchor.constraint(equalTo: photoContainer.leadingAnchor),
            strip.trailingAnchor.constraint(equalTo: photoContainer.trailingAnchor),
            strip.bottomAnchor.constraint(equalTo: photoContainer.bottomAnchor),
            strip.heightAnchor.constraint(equalToConstant: 18),
            infoStack.topAnchor.constraint(equalTo: topAnchor, constant: ZSSpacing.sm),
            infoStack.leadingAnchor.constraint(equalTo: photoContainer.trailingAnchor, constant: ZSSpacing.sm),
            infoStack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.sm),
            infoStack.bottomAnchor.constraint(lessThanOrEqualTo: bottomAnchor, constant: -ZSSpacing.sm)
        ])
        isAccessibilityElement = false
        accessibilityLabel = "\(name)，\(credential)，¥\(price)起"
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

/// 倾诉师推荐横卡：左头像 104×126pt、状态角标；右侧数据行橙色、底部价格 + 28pt 圆形行动钮。
public final class ZSListenerCardView: UIView {
    public let callButton = ZSButton(title: "☎", style: .circleOnline)
    private let photoContainer = UIView()
    private let statusLabel = UILabel()
    public var isBusy: Bool = false { didSet { applyStatus() } }

    public init(name: String, signature: String, responseRate: String, services: String,
                rating: String, intro: String, price: String, duration: String, busy: Bool = false) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsCardBg
        layer.cornerRadius = ZSRadius.md
        layer.cornerCurve = .continuous
        layer.shadowColor = ZSShadow.cardColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = ZSShadow.cardOffset
        layer.shadowRadius = ZSShadow.cardRadius

        photoContainer.translatesAutoresizingMaskIntoConstraints = false
        photoContainer.backgroundColor = UIColor(zsHex: 0xFFE8D8)
        photoContainer.layer.cornerRadius = ZSRadius.md
        photoContainer.layer.maskedCorners = [.layerMinXMinYCorner, .layerMinXMaxYCorner]
        photoContainer.clipsToBounds = true
        let initial = UILabel.zs(String(name.prefix(1)), font: UIFont.systemFont(ofSize: 36, weight: .bold), color: .zsPrimary, lines: 1)
        initial.textAlignment = .center
        photoContainer.addSubview(initial)

        statusLabel.font = UIFont.systemFont(ofSize: 9, weight: .semibold)
        statusLabel.textAlignment = .center
        statusLabel.layer.cornerRadius = 8
        statusLabel.layer.masksToBounds = true
        statusLabel.backgroundColor = .white
        statusLabel.translatesAutoresizingMaskIntoConstraints = false
        photoContainer.addSubview(statusLabel)
        addSubview(photoContainer)

        let nameLabel = UILabel.zs(name, font: ZSFont.h3, color: .zsTextPrimary, lines: 1)
        let signatureTag = UILabel.zs(signature, font: ZSFont.caption, color: .zsInfo, lines: 1)
        signatureTag.backgroundColor = .zsInfoBg
        signatureTag.layer.cornerRadius = 9
        signatureTag.layer.masksToBounds = true
        signatureTag.textAlignment = .center
        let nameRow = UIStackView(arrangedSubviews: [nameLabel, signatureTag, UIView()])
        nameRow.axis = .horizontal
        nameRow.alignment = .center
        nameRow.spacing = 6

        let metricLabel = UILabel.zs("\(responseRate)响应率 | \(services)服务人次 | \(rating)评分",
                                     font: UIFont.systemFont(ofSize: 11, weight: .medium), color: .zsPrimary, lines: 1)
        let introLabel = UILabel.zs(intro, font: ZSFont.sub, color: .zsTextSecondary, lines: 2)

        let priceLabel = UILabel.zs("¥\(price)/\(duration)", font: UIFont.systemFont(ofSize: 15, weight: .bold), color: .zsPriceRed, lines: 1)
        callButton.layer.cornerRadius = 14
        callButton.translatesAutoresizingMaskIntoConstraints = false
        let bottomRow = UIStackView(arrangedSubviews: [priceLabel, UIView(), callButton])
        bottomRow.axis = .horizontal
        bottomRow.alignment = .center
        bottomRow.spacing = 6

        let stack = UIStackView(arrangedSubviews: [nameRow, metricLabel, introLabel, bottomRow])
        stack.axis = .vertical
        stack.spacing = 5
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)

        NSLayoutConstraint.activate([
            photoContainer.topAnchor.constraint(equalTo: topAnchor),
            photoContainer.leadingAnchor.constraint(equalTo: leadingAnchor),
            photoContainer.widthAnchor.constraint(equalToConstant: 104),
            photoContainer.heightAnchor.constraint(equalToConstant: 126),
            photoContainer.bottomAnchor.constraint(equalTo: bottomAnchor),
            initial.centerXAnchor.constraint(equalTo: photoContainer.centerXAnchor),
            initial.centerYAnchor.constraint(equalTo: photoContainer.centerYAnchor),
            statusLabel.topAnchor.constraint(equalTo: photoContainer.topAnchor, constant: 6),
            statusLabel.leadingAnchor.constraint(equalTo: photoContainer.leadingAnchor, constant: 6),
            statusLabel.heightAnchor.constraint(equalToConstant: 16),
            statusLabel.widthAnchor.constraint(greaterThanOrEqualToConstant: 44),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: ZSSpacing.sm),
            stack.leadingAnchor.constraint(equalTo: photoContainer.trailingAnchor, constant: ZSSpacing.sm),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.md),
            stack.bottomAnchor.constraint(lessThanOrEqualTo: bottomAnchor, constant: -ZSSpacing.sm),
            callButton.widthAnchor.constraint(equalToConstant: 28),
            callButton.heightAnchor.constraint(equalToConstant: 28)
        ])
        isBusy = busy
        applyStatus()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private func applyStatus() {
        statusLabel.text = isBusy ? "忙碌中" : "在线"
        statusLabel.textColor = isBusy ? .zsPriceRed : .zsPrimary
        callButton.style = isBusy ? .circleBusy : .circleOnline
    }
}