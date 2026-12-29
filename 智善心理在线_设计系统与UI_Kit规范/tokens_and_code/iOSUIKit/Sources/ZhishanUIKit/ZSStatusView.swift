import UIKit

public enum ZSStatusKind: String, CaseIterable {
    case loading, empty, error, forbidden, submitting, success, readonly
}

/// 七状态容器：loading / empty / error / forbidden / submitting / success / readonly。
public final class ZSStatusView: UIView {
    public let actionButton = ZSButton(title: "刷新", style: .outline)
    public var onAction: (() -> Void)?
    public var kind: ZSStatusKind = .empty { didSet { reload() } }
    public var customMessage: String?
    private let iconLabel = UILabel()
    private let titleLabel = UILabel()
    private let messageLabel = UILabel()
    private let stack = UIStackView()
    private let skeletonStack = UIStackView()

    public init(kind: ZSStatusKind = .empty, message: String? = nil) {
        self.kind = kind
        self.customMessage = message
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false

        stack.axis = .vertical
        stack.alignment = .center
        stack.spacing = ZSSpacing.md
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)

        iconLabel.font = UIFont.systemFont(ofSize: 34, weight: .regular)
        iconLabel.textAlignment = .center
        titleLabel.font = ZSFont.h3
        titleLabel.textColor = .zsTextPrimary
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 0
        messageLabel.font = ZSFont.body
        messageLabel.textColor = .zsTextSecondary
        messageLabel.textAlignment = .center
        messageLabel.numberOfLines = 0

        skeletonStack.axis = .vertical
        skeletonStack.spacing = ZSSpacing.md
        skeletonStack.alignment = .center
        for (i, width) in [220.0, 280.0, 240.0].enumerated() {
            let bar = ZSSkeletonView(height: 16, width: width)
            skeletonStack.addArrangedSubview(bar)
            _ = i
        }

        [iconLabel, titleLabel, messageLabel, skeletonStack, actionButton].forEach { stack.addArrangedSubview($0) }
        actionButton.addTarget(self, action: #selector(actionTapped), for: .touchUpInside)
        NSLayoutConstraint.activate([
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: ZSSpacing.xxl),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -ZSSpacing.xxl)
        ])
        reload()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private func reload() {
        skeletonStack.isHidden = kind != .loading
        iconLabel.isHidden = kind == .loading || kind == .success
        actionButton.isHidden = true
        titleLabel.isHidden = false
        messageLabel.isHidden = true
        switch kind {
        case .loading:
            titleLabel.text = "正在加载内容…"
            titleLabel.isHidden = true
        case .empty:
            iconLabel.text = "○"
            iconLabel.textColor = .zsTextTertiary
            titleLabel.text = "暂无内容"
            configureAction(visible: true, title: "刷新")
        case .error:
            iconLabel.text = "!"
            iconLabel.textColor = .zsWarning
            titleLabel.text = "加载失败，请检查网络后重试"
            configureAction(visible: true, title: "重新加载")
        case .forbidden:
            iconLabel.text = "🔒"
            titleLabel.text = "暂无权限查看该内容"
            configureAction(visible: true, title: "返回首页")
        case .submitting:
            iconLabel.text = "⋯"
            iconLabel.textColor = .zsPrimary
            titleLabel.text = "提交中…"
        case .success:
            iconLabel.text = "✓"
            iconLabel.textColor = .zsSuccess
            titleLabel.text = "操作成功"
            configureAction(visible: true, title: "完成")
        case .readonly:
            iconLabel.text = "◉"
            iconLabel.textColor = .zsTextTertiary
            titleLabel.text = "当前为只读状态"
        }
        if let customMessage {
            messageLabel.text = customMessage
            messageLabel.isHidden = kind == .loading
            if kind == .error || kind == .forbidden { titleLabel.text = customMessage; messageLabel.isHidden = true }
        }
    }

    private func configureAction(visible: Bool, title: String) {
        actionButton.isHidden = !visible
        actionButton.setTitle(title, for: .normal)
    }

    @objc private func actionTapped() { onAction?() }
}

/// 骨架屏占位条（带微光动画）。
public final class ZSSkeletonView: UIView {
    private let gradient = CAGradientLayer()
    private let shape = CAShapeLayer()

    public init(height: CGFloat = 16, width: CGFloat? = nil) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .zsSkeleton
        layer.cornerRadius = min(height / 2, ZSRadius.sm)
        layer.masksToBounds = true
        heightAnchor.constraint(equalToConstant: height).isActive = true
        if let width { widthAnchor.constraint(equalToConstant: width).isActive = true }
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public override func layoutSubviews() {
        super.layoutSubviews()
        gradient.frame = bounds
        gradient.colors = [UIColor.zsSkeleton.cgColor, UIColor.zsSkeletonHighlight.cgColor, UIColor.zsSkeleton.cgColor]
        gradient.startPoint = CGPoint(x: 0, y: 0.5)
        gradient.endPoint = CGPoint(x: 1, y: 0.5)
        gradient.locations = [-0.3, 0, 1.3]
        if gradient.superlayer == nil { layer.insertSublayer(gradient, at: 0) }
    }

    public override func didMoveToWindow() {
        super.didMoveToWindow()
        guard window != nil else { return }
        let animation = CABasicAnimation(keyPath: "locations")
        animation.fromValue = [-0.3, 0, 1.3]
        animation.toValue = [0.7, 1, 2.3]
        animation.duration = 1.2
        animation.repeatCount = .infinity
        gradient.add(animation, forKey: "zs.shimmer")
    }
}

/// 进度条：默认 6pt 高、pill；用于测评进度 / 任务 / 上传。
public final class ZSProgressBar: UIView {
    private let track = UIView()
    private let fill = UIView()
    private var fillWidthConstraint: NSLayoutConstraint!
    public var progress: Float = 0 { didSet { updateProgress() } }
    public var tintColorOverride: UIColor = .zsPrimary { didSet { fill.backgroundColor = tintColorOverride } }

    public init(progress: Float = 0) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        track.backgroundColor = .zsSkeleton
        track.layer.cornerRadius = 3
        track.translatesAutoresizingMaskIntoConstraints = false
        fill.backgroundColor = .zsPrimary
        fill.layer.cornerRadius = 3
        fill.translatesAutoresizingMaskIntoConstraints = false
        addSubview(track)
        track.addSubview(fill)
        fillWidthConstraint = fill.widthAnchor.constraint(equalTo: track.widthAnchor, multiplier: 0)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 6),
            track.topAnchor.constraint(equalTo: topAnchor),
            track.bottomAnchor.constraint(equalTo: bottomAnchor),
            track.leadingAnchor.constraint(equalTo: leadingAnchor),
            track.trailingAnchor.constraint(equalTo: trailingAnchor),
            fill.topAnchor.constraint(equalTo: track.topAnchor),
            fill.bottomAnchor.constraint(equalTo: track.bottomAnchor),
            fill.leadingAnchor.constraint(equalTo: track.leadingAnchor),
            fillWidthConstraint
        ])
        self.progress = progress
        updateProgress()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private func updateProgress() {
        let value = CGFloat(max(0, min(progress, 1)))
        fillWidthConstraint.isActive = false
        fillWidthConstraint = fill.widthAnchor.constraint(equalTo: track.widthAnchor, multiplier: value)
        fillWidthConstraint.isActive = true
    }
}

/// 头像 + 在线状态角标；无图片时以姓名首字 + 品牌浅底兜底。
public final class ZSAvatarView: UIView {
    public enum Status { case none, online, busy }
    private let imageView = UIImageView()
    private let initialsLabel = UILabel()
    private let badge = UIView()
    public private(set) var status: Status = .none

    public init(name: String = "", image: UIImage? = nil, size: CGFloat = 44, status: Status = .none) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = size / 2
        layer.masksToBounds = true
        backgroundColor = .zsTintBg
        imageView.contentMode = .scaleAspectFill
        imageView.clipsToBounds = true
        imageView.image = image
        imageView.translatesAutoresizingMaskIntoConstraints = false
        initialsLabel.text = String(name.prefix(1))
        initialsLabel.font = UIFont.systemFont(ofSize: size * 0.4, weight: .semibold)
        initialsLabel.textColor = .zsPrimary
        initialsLabel.textAlignment = .center
        initialsLabel.translatesAutoresizingMaskIntoConstraints = false
        addSubview(imageView)
        addSubview(initialsLabel)
        badge.layer.borderWidth = 2
        badge.layer.borderColor = UIColor.white.cgColor
        badge.layer.cornerRadius = size * 0.14
        badge.translatesAutoresizingMaskIntoConstraints = false
        addSubview(badge)
        NSLayoutConstraint.activate([
            widthAnchor.constraint(equalToConstant: size),
            heightAnchor.constraint(equalToConstant: size),
            imageView.topAnchor.constraint(equalTo: topAnchor),
            imageView.leadingAnchor.constraint(equalTo: leadingAnchor),
            imageView.trailingAnchor.constraint(equalTo: trailingAnchor),
            imageView.bottomAnchor.constraint(equalTo: bottomAnchor),
            initialsLabel.centerXAnchor.constraint(equalTo: centerXAnchor),
            initialsLabel.centerYAnchor.constraint(equalTo: centerYAnchor),
            badge.widthAnchor.constraint(equalToConstant: size * 0.28),
            badge.heightAnchor.constraint(equalToConstant: size * 0.28),
            badge.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -1),
            badge.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -1)
        ])
        setStatus(status)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    public func setStatus(_ status: Status) {
        self.status = status
        badge.isHidden = status == .none
        badge.backgroundColor = status == .online ? .zsWorkOnline : (status == .busy ? .zsPriceRed : .clear)
    }
}