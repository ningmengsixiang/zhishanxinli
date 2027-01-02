import UIKit

public enum ZSTagType: String {
    case specialty, verified, signature, success, warning, danger, info
}

/// 标签 / 徽标：资质年审、擅长领域、个人签名、业务状态。
public final class ZSTagView: UIView {
    private let label = UILabel()
    public var type: ZSTagType = .specialty { didSet { applyStyle() } }

    public init(text: String, type: ZSTagType = .specialty) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerCurve = .continuous
        label.text = text
        label.font = ZSFont.caption
        label.numberOfLines = 1
        label.translatesAutoresizingMaskIntoConstraints = false
        addSubview(label)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: topAnchor, constant: 3),
            label.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -3),
            label.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 8),
            label.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -8)
        ])
        self.type = type
        applyStyle()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public func setText(_ text: String) { label.text = text }

    private func applyStyle() {
        label.textColor = .zsPrimary
        switch type {
        case .specialty:
            backgroundColor = .zsPageBg
            layer.borderWidth = 0.5
            layer.borderColor = UIColor.zsTintBorder.cgColor
            layer.cornerRadius = ZSRadius.pill
        case .verified:
            backgroundColor = .zsTintBg
            layer.borderWidth = 0.5
            layer.borderColor = UIColor.zsTintBorder.cgColor
            layer.cornerRadius = ZSRadius.xs
        case .signature:
            backgroundColor = .zsInfoBg
            label.textColor = .zsInfo
            layer.borderWidth = 0.5
            layer.borderColor = UIColor.zsInfo.cgColor
            layer.cornerRadius = ZSRadius.pill
        case .success:
            backgroundColor = .zsSuccessBg; label.textColor = .zsSuccess; layer.borderWidth = 0; layer.cornerRadius = ZSRadius.pill
        case .warning:
            backgroundColor = .zsWarningBg; label.textColor = .zsWarning; layer.borderWidth = 0; layer.cornerRadius = ZSRadius.pill
        case .danger:
            backgroundColor = .zsErrorBg; label.textColor = .zsPriceRed; layer.borderWidth = 0; layer.cornerRadius = ZSRadius.pill
        case .info:
            backgroundColor = .zsInfoBg; label.textColor = .zsInfo; layer.borderWidth = 0; layer.cornerRadius = ZSRadius.pill
        }
    }
}

/// 数字红点 / 未读徽标。
public final class ZSBadgeView: UIView {
    private let label = UILabel()
    public var count: Int = 0 { didSet { reload() } }

    public init(count: Int = 0) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsPriceRed
        layer.cornerRadius = 8
        label.font = UIFont.systemFont(ofSize: 10, weight: .semibold)
        label.textColor = .white
        label.textAlignment = .center
        label.translatesAutoresizingMaskIntoConstraints = false
        addSubview(label)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 16),
            widthAnchor.constraint(greaterThanOrEqualToConstant: 16),
            label.topAnchor.constraint(equalTo: topAnchor, constant: 1),
            label.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -1),
            label.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 4),
            label.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -4)
        ])
        self.count = count
        reload()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private func reload() {
        isHidden = count <= 0
        label.text = count > 99 ? "99+" : "\(count)"
    }
}

/// 红点（8×8）。
public final class ZSDotView: UIView {
    public init(color: UIColor = .zsPriceRed, size: CGFloat = 8) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = color
        layer.cornerRadius = size / 2
        NSLayoutConstraint.activate([
            widthAnchor.constraint(equalToConstant: size),
            heightAnchor.constraint(equalToConstant: size)
        ])
    }
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}
