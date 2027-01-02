import UIKit

public struct ZSTabItem {
    public let title: String
    public let symbol: String
    public init(title: String, symbol: String) {
        self.title = title
        self.symbol = symbol
    }
}

/// 底部标签栏：用户端 5 项 / 咨询师端 4 项；高 50pt + 安全区，白底，选中橙。
public final class ZSTabBar: UIView {
    public var onSelect: ((Int) -> Void)?
    public private(set) var selectedIndex = 0
    private var items: [ZSTabItem]
    private var buttons: [UIButton] = []
    private var labels: [UILabel] = []
    private var icons: [UIImageView] = []
    private let stack = UIStackView()

    public init(items: [ZSTabItem], selectedIndex: Int = 0) {
        self.items = items
        self.selectedIndex = selectedIndex
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .white
        layer.shadowColor = UIColor.black.withAlphaComponent(0.05).cgColor
        layer.shadowOpacity = 1
        layer.shadowOffset = CGSize(width: 0, height: -2)
        layer.shadowRadius = 8

        stack.axis = .horizontal
        stack.distribution = .fillEqually
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: topAnchor),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.heightAnchor.constraint(equalToConstant: ZSSize.tabBar),
            stack.bottomAnchor.constraint(equalTo: safeAreaLayoutGuide.bottomAnchor)
        ])
        build()
        applySelection()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    private func build() {
        for (index, item) in items.enumerated() {
            let container = UIButton(type: .custom)
            container.tag = index
            container.translatesAutoresizingMaskIntoConstraints = false
            container.addTarget(self, action: #selector(tapped(_:)), for: .touchUpInside)
            container.accessibilityLabel = item.title

            let icon = UIImageView()
            icon.contentMode = .scaleAspectFit
            icon.translatesAutoresizingMaskIntoConstraints = false
            let label = UILabel()
            label.text = item.title
            label.font = UIFont.systemFont(ofSize: 10, weight: .medium)
            label.textAlignment = .center
            label.translatesAutoresizingMaskIntoConstraints = false

            container.addSubview(icon)
            container.addSubview(label)
            NSLayoutConstraint.activate([
                icon.topAnchor.constraint(equalTo: container.topAnchor, constant: 6),
                icon.centerXAnchor.constraint(equalTo: container.centerXAnchor),
                icon.widthAnchor.constraint(equalToConstant: 24),
                icon.heightAnchor.constraint(equalToConstant: 24),
                label.topAnchor.constraint(equalTo: icon.bottomAnchor, constant: 2),
                label.leadingAnchor.constraint(equalTo: container.leadingAnchor),
                label.trailingAnchor.constraint(equalTo: container.trailingAnchor),
                label.heightAnchor.constraint(equalToConstant: 14)
            ])
            stack.addArrangedSubview(container)
            buttons.append(container)
            icons.append(icon)
            labels.append(label)
        }
    }

    @objc private func tapped(_ sender: UIButton) {
        select(index: sender.tag)
        onSelect?(sender.tag)
    }

    public func select(index: Int) {
        guard index >= 0 && index < items.count else { return }
        selectedIndex = index
        applySelection()
    }

    private func applySelection() {
        let config = UIImage.SymbolConfiguration(pointSize: 18, weight: .semibold)
        for (index, item) in items.enumerated() {
            let selected = index == selectedIndex
            icons[index].image = UIImage(systemName: selected ? item.symbol + ".fill" : item.symbol, withConfiguration: config)
            icons[index].tintColor = selected ? .zsPrimary : .zsTextTertiary
            labels[index].textColor = selected ? .zsPrimary : UIColor(zsHex: 0x8A8A8A)
        }
    }
}