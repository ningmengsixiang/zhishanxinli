import UIKit

/// 搜索栏：高 36pt、pill、默认浅灰底；首页渐变区传 style=.onGradient 使用白底。
public final class ZSSearchBar: UIView, UITextFieldDelegate {
    public enum Surface { case standard, onGradient }
    public let textField = UITextField()
    private let iconView = UIImageView()
    private let clearButton = UIButton(type: .system)
    public var onTextChange: ((String) -> Void)?
    public var onSearch: ((String) -> Void)?

    public init(placeholder: String = "搜索咨询师、倾诉师、内容", surface: Surface = .standard) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = surface == .onGradient ? .white : .zsInputBg
        layer.cornerRadius = 18
        layer.cornerCurve = .continuous

        let config = UIImage.SymbolConfiguration(pointSize: 16, weight: .regular)
        iconView.image = UIImage(systemName: "magnifyingglass", withConfiguration: config)
        iconView.tintColor = .zsTextTertiary
        iconView.translatesAutoresizingMaskIntoConstraints = false

        textField.placeholder = placeholder
        textField.font = ZSFont.body
        textField.textColor = .zsTextPrimary
        textField.returnKeyType = .search
        textField.clearButtonMode = .never
        textField.delegate = self
        textField.translatesAutoresizingMaskIntoConstraints = false
        textField.addTarget(self, action: #selector(editingChanged), for: .editingChanged)
        textField.attributedPlaceholder = NSAttributedString(
            string: placeholder,
            attributes: [.foregroundColor: UIColor.zsTextTertiary, .font: ZSFont.body]
        )

        clearButton.setTitle("×", for: .normal)
        clearButton.setTitleColor(.zsTextTertiary, for: .normal)
        clearButton.titleLabel?.font = UIFont.systemFont(ofSize: 20, weight: .regular)
        clearButton.translatesAutoresizingMaskIntoConstraints = false
        clearButton.addTarget(self, action: #selector(clearTapped), for: .touchUpInside)
        clearButton.isHidden = true

        addSubview(iconView)
        addSubview(textField)
        addSubview(clearButton)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 36),
            iconView.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 12),
            iconView.centerYAnchor.constraint(equalTo: centerYAnchor),
            iconView.widthAnchor.constraint(equalToConstant: 16),
            iconView.heightAnchor.constraint(equalToConstant: 16),
            textField.leadingAnchor.constraint(equalTo: iconView.trailingAnchor, constant: 8),
            textField.topAnchor.constraint(equalTo: topAnchor),
            textField.bottomAnchor.constraint(equalTo: bottomAnchor),
            textField.trailingAnchor.constraint(equalTo: clearButton.leadingAnchor, constant: -4),
            clearButton.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -4),
            clearButton.centerYAnchor.constraint(equalTo: centerYAnchor),
            clearButton.widthAnchor.constraint(equalToConstant: 36),
            clearButton.heightAnchor.constraint(equalTo: heightAnchor)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    @objc private func editingChanged() {
        clearButton.isHidden = (textField.text ?? "").isEmpty
        onTextChange?(textField.text ?? "")
    }

    @objc private func clearTapped() {
        textField.text = ""
        clearButton.isHidden = true
        onTextChange?("")
    }

    public func textFieldShouldReturn(_ textField: UITextField) -> Bool {
        textField.resignFirstResponder()
        onSearch?(textField.text ?? "")
        return true
    }
}