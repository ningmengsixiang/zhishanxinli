import UIKit

/// 自定义导航栏：避让安全区，44pt 内容高度，左返回 44×44pt 触控区。
public final class ZSNavBar: UIView {
    public let backButton = UIButton(type: .system)
    public let titleLabel = UILabel()
    public let rightButton = UIButton(type: .system)
    public var onBack: (() -> Void)?
    private let contentView = UIView()

    public init(title: String = "", rightSymbol: String? = nil) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .clear

        contentView.translatesAutoresizingMaskIntoConstraints = false
        addSubview(contentView)
        NSLayoutConstraint.activate([
            contentView.topAnchor.constraint(equalTo: safeAreaLayoutGuide.topAnchor),
            contentView.leadingAnchor.constraint(equalTo: leadingAnchor),
            contentView.trailingAnchor.constraint(equalTo: trailingAnchor),
            contentView.heightAnchor.constraint(equalToConstant: ZSSize.navBar),
            contentView.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])

        let config = UIImage.SymbolConfiguration(pointSize: 18, weight: .semibold)
        backButton.setImage(UIImage(systemName: "chevron.left", withConfiguration: config), for: .normal)
        backButton.tintColor = .zsTextPrimary
        backButton.accessibilityLabel = "返回"
        backButton.translatesAutoresizingMaskIntoConstraints = false
        backButton.addTarget(self, action: #selector(backTapped), for: .touchUpInside)

        titleLabel.text = title
        titleLabel.font = ZSFont.h3
        titleLabel.textColor = .zsTextPrimary
        titleLabel.textAlignment = .center
        titleLabel.translatesAutoresizingMaskIntoConstraints = false

        rightButton.tintColor = .zsTextPrimary
        rightButton.translatesAutoresizingMaskIntoConstraints = false
        if let rightSymbol {
            rightButton.setImage(UIImage(systemName: rightSymbol, withConfiguration: config), for: .normal)
        }
        contentView.addSubview(backButton)
        contentView.addSubview(titleLabel)
        contentView.addSubview(rightButton)
        NSLayoutConstraint.activate([
            backButton.leadingAnchor.constraint(equalTo: contentView.leadingAnchor, constant: 4),
            backButton.centerYAnchor.constraint(equalTo: contentView.centerYAnchor),
            backButton.widthAnchor.constraint(equalToConstant: 44),
            backButton.heightAnchor.constraint(equalToConstant: 44),
            titleLabel.centerXAnchor.constraint(equalTo: contentView.centerXAnchor),
            titleLabel.centerYAnchor.constraint(equalTo: contentView.centerYAnchor),
            titleLabel.leadingAnchor.constraint(greaterThanOrEqualTo: backButton.trailingAnchor, constant: 4),
            titleLabel.trailingAnchor.constraint(lessThanOrEqualTo: rightButton.leadingAnchor, constant: -4),
            rightButton.trailingAnchor.constraint(equalTo: contentView.trailingAnchor, constant: -4),
            rightButton.centerYAnchor.constraint(equalTo: contentView.centerYAnchor),
            rightButton.widthAnchor.constraint(equalToConstant: 44),
            rightButton.heightAnchor.constraint(equalToConstant: 44)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    @objc private func backTapped() { onBack?() }
    public func setTitle(_ text: String) { titleLabel.text = text }
}