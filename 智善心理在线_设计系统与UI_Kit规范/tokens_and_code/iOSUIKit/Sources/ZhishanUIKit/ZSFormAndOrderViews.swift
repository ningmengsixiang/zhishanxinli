import UIKit

// MARK: - 输入框 / 表单项
public final class ZSInputField: UIView, UITextFieldDelegate {
    public let textField = UITextField()
    public let errorLabel = UILabel()
    public var onTextChange: ((String) -> Void)?
    private let box = UIView()

    public init(label: String? = nil, placeholder: String = "", required: Bool = false,
                keyboardType: UIKeyboardType = .default) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false

        let stack = UIStackView()
        stack.axis = .vertical
        stack.spacing = 6
        stack.translatesAutoresizingMaskIntoConstraints = false
        if let label {
            let labelText = required ? "\(label) *" : label
            let labelView = UILabel.zs(labelText, font: ZSFont.body, color: .zsTextBody, lines: 1)
            if required, let attributed = labelView.attributedText?.mutableCopy() as? NSMutableAttributedString {
                labelView.attributedText = attributed
            }
            stack.addArrangedSubview(labelView)
        }

        box.backgroundColor = .zsInputBg
        box.layer.cornerRadius = ZSRadius.sm
        box.layer.borderWidth = 1
        box.layer.borderColor = UIColor.clear.cgColor
        box.translatesAutoresizingMaskIntoConstraints = false
        textField.placeholder = placeholder
        textField.font = ZSFont.body
        textField.textColor = .zsTextPrimary
        textField.keyboardType = keyboardType
        textField.delegate = self
        textField.translatesAutoresizingMaskIntoConstraints = false
        textField.addTarget(self, action: #selector(editingChanged), for: .editingChanged)
        textField.addTarget(self, action: #selector(beginEditing), for: .editingDidBegin)
        textField.addTarget(self, action: #selector(editingEnded), for: .editingDidEnd)
        box.addSubview(textField)
        NSLayoutConstraint.activate([
            box.heightAnchor.constraint(equalToConstant: 44),
            textField.leadingAnchor.constraint(equalTo: box.leadingAnchor, constant: ZSSpacing.md),
            textField.trailingAnchor.constraint(equalTo: box.trailingAnchor, constant: -ZSSpacing.md),
            textField.topAnchor.constraint(equalTo: box.topAnchor),
            textField.bottomAnchor.constraint(equalTo: box.bottomAnchor)
        ])
        stack.addArrangedSubview(box)

        errorLabel.font = ZSFont.sub
        errorLabel.textColor = .zsPriceRed
        errorLabel.numberOfLines = 0
        errorLabel.isHidden = true
        stack.addArrangedSubview(errorLabel)
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: topAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public func setError(_ message: String?) {
        let hasError = !(message ?? "").isEmpty
        errorLabel.text = message
        errorLabel.isHidden = !hasError
        box.layer.borderColor = (hasError ? UIColor.zsPriceRed : UIColor.clear).cgColor
        accessibilityValue = hasError ? message : textField.text
    }

    @objc private func editingChanged() { onTextChange?(textField.text ?? "") }
    @objc private func beginEditing() {
        box.layer.borderColor = UIColor.zsTintBorder.cgColor
        layer.shadowColor = ZSShadow.focusColor.cgColor
        layer.shadowOpacity = 1
        layer.shadowRadius = ZSShadow.focusRadius
    }
    @objc private func editingEnded() {
        box.layer.borderColor = UIColor.clear.cgColor
        layer.shadowOpacity = 0
    }
}

// MARK: - 开关行（咨询师工作状态）
public final class ZSSwitchRow: UIView {
    public let toggle = UISwitch()
    public var onToggle: ((Bool) -> Void)?
    public init(title: String, subtitle: String? = nil, isOn: Bool = false) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        let titleLabel = UILabel.zs(title, font: ZSFont.bodyMedium, color: .zsTextPrimary, lines: 1)
        var textStack = [titleLabel]
        if let subtitle {
            textStack.append(UILabel.zs(subtitle, font: ZSFont.sub, color: .zsTextTertiary, lines: 1))
        }
        let stack = UIStackView(arrangedSubviews: textStack)
        stack.axis = .vertical
        stack.spacing = 2
        stack.translatesAutoresizingMaskIntoConstraints = false
        toggle.onTintColor = .zsWorkOnline
        toggle.isOn = isOn
        toggle.translatesAutoresizingMaskIntoConstraints = false
        toggle.addTarget(self, action: #selector(changed), for: .valueChanged)
        toggle.accessibilityLabel = title
        addSubview(stack)
        addSubview(toggle)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 48),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            stack.trailingAnchor.constraint(lessThanOrEqualTo: toggle.leadingAnchor, constant: -ZSSpacing.sm),
            toggle.trailingAnchor.constraint(equalTo: trailingAnchor),
            toggle.centerYAnchor.constraint(equalTo: centerYAnchor)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
    @objc private func changed() { onToggle?(toggle.isOn) }
}

// MARK: - 分段 Tabs
public final class ZSSegmentedTabs: UIView {
    public var onSelect: ((Int) -> Void)?
    public private(set) var selectedIndex: Int = 0
    private var buttons: [UIButton] = []
    private let stack = UIStackView()

    public init(items: [String], selectedIndex: Int = 0) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        self.selectedIndex = selectedIndex
        stack.axis = .horizontal
        stack.distribution = .fillEqually
        stack.spacing = ZSSpacing.sm
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 36),
            stack.topAnchor.constraint(equalTo: topAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
        for (index, title) in items.enumerated() {
            let button = UIButton(type: .system)
            button.tag = index
            button.setTitle(title, for: .normal)
            button.titleLabel?.font = ZSFont.bodyMedium
            button.layer.cornerRadius = 18
            button.layer.cornerCurve = .continuous
            button.addTarget(self, action: #selector(tapped(_:)), for: .touchUpInside)
            stack.addArrangedSubview(button)
            buttons.append(button)
        }
        applyStyle()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    @objc private func tapped(_ sender: UIButton) {
        select(index: sender.tag)
        onSelect?(sender.tag)
    }

    public func select(index: Int) {
        guard index >= 0 && index < buttons.count else { return }
        selectedIndex = index
        applyStyle()
    }

    private func applyStyle() {
        for (index, button) in buttons.enumerated() {
            let selected = index == selectedIndex
            button.backgroundColor = selected ? .zsPrimary : UIColor(zsHex: 0xF7F7F7)
            button.setTitleColor(selected ? .white : .zsTextBody, for: .normal)
            button.accessibilityTraits = selected ? [.button, .selected] : .button
        }
    }
}

// MARK: - 订单卡片
public final class ZSOrderCardView: UIView {
    public let primaryButton = ZSButton(title: "去支付", style: .primary)
    public let secondaryButton = ZSButton(title: "取消订单", style: .outline)
    public init(orderNo: String, status: String, statusType: ZSTagType = .warning,
                title: String, detail: String, price: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        zsApplyCardShadow()
        backgroundColor = .zsCardBg

        let noLabel = UILabel.zs("订单号 \(orderNo)", font: UIFont.monospacedDigitSystemFont(ofSize: 12, weight: .regular), color: .zsTextTertiary, lines: 1)
        let statusTag = ZSTagView(text: status, type: statusType)
        let header = UIStackView(arrangedSubviews: [noLabel, UIView(), statusTag])
        header.axis = .horizontal
        header.alignment = .center

        let titleLabel = UILabel.zs(title, font: ZSFont.h3, color: .zsTextPrimary, lines: 1)
        let detailLabel = UILabel.zs(detail, font: ZSFont.sub, color: .zsTextSecondary, lines: 2)
        let priceLabel = ZSPriceLabel(amount: price, suffix: "", fontSize: 18)
        priceLabel.set(amount: price, suffix: "")
        let bodyRow = UIStackView(arrangedSubviews: [detailLabel, UIView(), priceLabel])
        bodyRow.axis = .horizontal
        bodyRow.alignment = .center
        bodyRow.spacing = ZSSpacing.sm

        secondaryButton.translatesAutoresizingMaskIntoConstraints = false
        primaryButton.translatesAutoresizingMaskIntoConstraints = false
        secondaryButton.widthAnchor.constraint(equalToConstant: 96).isActive = true
        primaryButton.widthAnchor.constraint(equalToConstant: 96).isActive = true
        let actions = UIStackView(arrangedSubviews: [UIView(), secondaryButton, primaryButton])
        actions.axis = .horizontal
        actions.spacing = ZSSpacing.sm
        actions.alignment = .center

        let stack = UIStackView(arrangedSubviews: [header, titleLabel, detailLabel, bodyRow, actions])
        stack.axis = .vertical
        stack.spacing = ZSSpacing.sm
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: topAnchor, constant: ZSSpacing.md),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.md),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.md),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -ZSSpacing.md),
            secondaryButton.heightAnchor.constraint(equalToConstant: ZSSize.controlSm),
            primaryButton.heightAnchor.constraint(equalToConstant: ZSSize.controlSm)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

// MARK: - 聊天气泡
public final class ZSChatBubbleView: UIView {
    public init(text: String, isMine: Bool, time: String? = nil) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        let bubble = UILabel.zs(text, font: ZSFont.body, color: isMine ? .white : .zsTextPrimary, lines: 0)
        bubble.backgroundColor = isMine ? .zsPrimary : .white
        bubble.layer.cornerRadius = ZSRadius.lg
        bubble.layer.cornerCurve = .continuous
        bubble.layer.masksToBounds = true
        bubble.setContentHuggingPriority(.defaultHigh, for: .horizontal)
        bubble.translatesAutoresizingMaskIntoConstraints = false

        let wrapper = UIStackView()
        wrapper.axis = .vertical
        wrapper.alignment = isMine ? .trailing : .leading
        wrapper.spacing = 4
        if let time {
            let timeLabel = UILabel.zs(time, font: ZSFont.caption, color: .zsTextTertiary, lines: 1)
            wrapper.addArrangedSubview(timeLabel)
        }
        wrapper.addArrangedSubview(bubble)
        wrapper.translatesAutoresizingMaskIntoConstraints = false
        addSubview(wrapper)
        NSLayoutConstraint.activate([
            bubble.widthAnchor.constraint(lessThanOrEqualTo: widthAnchor, multiplier: 0.72),
            wrapper.topAnchor.constraint(equalTo: topAnchor),
            wrapper.bottomAnchor.constraint(equalTo: bottomAnchor),
            wrapper.leadingAnchor.constraint(equalTo: leadingAnchor),
            wrapper.trailingAnchor.constraint(equalTo: trailingAnchor)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}

// MARK: - Toast
public enum ZSToast {
    public enum Kind { case normal, success, error }

    public static func show(_ message: String, kind: Kind = .normal, in view: UIView, duration: TimeInterval = 2.0) {
        let label = UILabel()
        label.text = message
        label.font = ZSFont.body
        label.textColor = .white
        label.textAlignment = .center
        label.numberOfLines = 0
        label.backgroundColor = kind == .error ? .zsPriceRed : (kind == .success ? .zsSuccess : UIColor(zsHex: 0x000000, alpha: 0.78))
        label.layer.cornerRadius = ZSRadius.sm
        label.layer.masksToBounds = true
        label.translatesAutoresizingMaskIntoConstraints = false
        let container = UIView()
        container.backgroundColor = .clear
        container.isUserInteractionEnabled = false
        container.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(label)
        view.addSubview(container)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: container.topAnchor, constant: 10),
            label.bottomAnchor.constraint(equalTo: container.bottomAnchor, constant: -10),
            label.leadingAnchor.constraint(equalTo: container.leadingAnchor, constant: 16),
            label.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: -16),
            container.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            container.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            container.leadingAnchor.constraint(greaterThanOrEqualTo: view.leadingAnchor, constant: 32),
            container.trailingAnchor.constraint(lessThanOrEqualTo: view.trailingAnchor, constant: -32)
        ])
        container.alpha = 0
        UIView.animate(withDuration: ZSMotion.durationFast) { container.alpha = 1 }
        DispatchQueue.main.asyncAfter(deadline: .now() + duration) {
            UIView.animate(withDuration: ZSMotion.durationBase, animations: { container.alpha = 0 }, completion: { _ in container.removeFromSuperview() })
        }
    }
}