import UIKit

/// 原生 UIKit 组件总览页（可直接 push / present 验收全部组件）。
public final class ZSUIKitGalleryViewController: UIViewController {
    private let scrollView = UIScrollView()
    private let stack = UIStackView()

    public override func viewDidLoad() {
        super.viewDidLoad()
        title = "智善 UIKit 组件库"
        view.backgroundColor = .zsPageMutedBg

        scrollView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(scrollView)
        NSLayoutConstraint.activate([
            scrollView.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            scrollView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            scrollView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            scrollView.bottomAnchor.constraint(equalTo: view.bottomAnchor)
        ])
        stack.axis = .vertical
        stack.spacing = 10
        stack.translatesAutoresizingMaskIntoConstraints = false
        scrollView.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: scrollView.contentLayoutGuide.topAnchor, constant: 12),
            stack.leadingAnchor.constraint(equalTo: scrollView.frameLayoutGuide.leadingAnchor, constant: 12),
            stack.trailingAnchor.constraint(equalTo: scrollView.frameLayoutGuide.trailingAnchor, constant: -12),
            stack.bottomAnchor.constraint(equalTo: scrollView.contentLayoutGuide.bottomAnchor, constant: -24)
        ])

        // 品牌头部 + 搜索
        let header = ZSWarmGradientView()
        header.heightAnchor.constraint(equalToConstant: 128).isActive = true
        let brand = UILabel.zs("智善心理在线", font: ZSFont.h1, color: .zsTextPrimary, lines: 1)
        header.addSubview(brand)
        NSLayoutConstraint.activate([
            brand.leadingAnchor.constraint(equalTo: header.leadingAnchor, constant: 12),
            brand.bottomAnchor.constraint(equalTo: header.bottomAnchor, constant: -40)
        ])
        stack.addArrangedSubview(header)
        let search = ZSSearchBar(surface: .onGradient)
        stack.addArrangedSubview(search)

        // 分类 + 金刚区 + 指南
        let categories = ZSCategoryGridView(items: [
            ("恋爱情感", "heart"), ("婚姻家庭", "house"), ("情绪压力", "cloud"), ("人际关系", "person.2"), ("个人成长", "leaf")
        ])
        stack.addArrangedSubview(categories)
        stack.addArrangedSubview(ZSBentoGridView(items: ZSBentoGridView.defaultItems))
        stack.addArrangedSubview(ZSGuideBarView())

        // 按钮
        let primary = ZSButton(title: "立即预约", style: .primary)
        let outline = ZSButton(title: "上一题", style: .outline)
        let dark = ZSButton(title: "先聊聊", style: .dark)
        let ghost = ZSButton(title: "提现", style: .ghost)
        let loading = ZSButton(title: "提交", style: .primary)
        loading.isLoading = true
        stack.addArrangedSubview(primary)
        stack.addArrangedSubview(outline)
        stack.addArrangedSubview(dark)
        stack.addArrangedSubview(ghost)
        stack.addArrangedSubview(loading)
        stack.addArrangedSubview(ZSSplitActionBar(leadingTitle: "先聊聊", trailingTitle: "去预约"))

        // 标签 / 价格 / 进度
        let tagRow = UIStackView(arrangedSubviews: [
            ZSTagView(text: "年审", type: .verified), ZSTagView(text: "擅长", type: .specialty),
            ZSTagView(text: "签名", type: .signature), ZSTagView(text: "成功", type: .success),
            ZSTagView(text: "警告", type: .warning), ZSTagView(text: "错误", type: .danger),
            ZSTagView(text: "信息", type: .info)
        ])
        tagRow.axis = .horizontal
        tagRow.spacing = 6
        tagRow.alignment = .center
        let tagScroll = UIScrollView()
        tagScroll.showsHorizontalScrollIndicator = false
        tagScroll.addSubview(tagRow)
        tagRow.translatesAutoresizingMaskIntoConstraints = false
        NSLayoutConstraint.activate([
            tagRow.topAnchor.constraint(equalTo: tagScroll.contentLayoutGuide.topAnchor),
            tagRow.bottomAnchor.constraint(equalTo: tagScroll.contentLayoutGuide.bottomAnchor),
            tagRow.leadingAnchor.constraint(equalTo: tagScroll.contentLayoutGuide.leadingAnchor),
            tagRow.trailingAnchor.constraint(equalTo: tagScroll.contentLayoutGuide.trailingAnchor),
            tagRow.heightAnchor.constraint(equalTo: tagScroll.frameLayoutGuide.heightAnchor),
            tagScroll.heightAnchor.constraint(equalToConstant: 30)
        ])
        stack.addArrangedSubview(tagScroll)
        stack.addArrangedSubview(ZSPriceLabel(amount: "200", suffix: "起"))
        stack.addArrangedSubview(ZSProgressBar(progress: 0.62))

        // 卡片与头像
        let card = ZSCardView()
        let avatarRow = UIStackView(arrangedSubviews: [
            ZSAvatarView(name: "王医生", size: 44, status: .online),
            UILabel.zs("王明 · 国家二级心理咨询师", font: ZSFont.h3, color: .zsTextPrimary, lines: 1),
            UIView()
        ])
        avatarRow.spacing = 8
        avatarRow.alignment = .center
        card.addArranged(avatarRow)
        card.addArranged(UILabel.zs("擅长：恋爱情感、婚姻家庭、情绪压力", font: ZSFont.body, color: .zsTextSecondary))
        stack.addArrangedSubview(card)

        stack.addArrangedSubview(ZSTestOptionView(text: "A. 经常感到焦虑和紧张", selected: false))
        stack.addArrangedSubview(ZSTestOptionView(text: "B. 很少感到焦虑", selected: true))

        stack.addArrangedSubview(ZSCounselorCardView(
            name: "李静", credential: "国家二级心理咨询师 · 从业 8 年", hours: "3219h", reviews: "1183",
            tags: ["恋爱情感", "情绪压力"], city: "杭州", price: "200"
        ))
        stack.addArrangedSubview(ZSListenerCardView(
            name: "小暖", signature: "温暖陪伴", responseRate: "100%", services: "1183",
            rating: "4.9", intro: "擅长倾听你的情绪，陪你度过难熬的夜晚。",
            price: "50", duration: "25分钟", busy: false
        ))
        stack.addArrangedSubview(ZSGuaranteeBar())
        stack.addArrangedSubview(ZSCounselorDataCardView(
            title: "咨询数据", symbol: "chart.bar.fill", headerColor: .zsCounselorData,
            metrics: [ZSDataMetric(value: "128", title: "累计咨询"), ZSDataMetric(value: "12", title: "今日新增"), ZSDataMetric(value: "4.9", title: "评分")]
        ))
        stack.addArrangedSubview(ZSCounselorDataCardView(
            title: "今日预计收益", symbol: "yensign.circle.fill", headerColor: .zsCounselorEarnings,
            metrics: [ZSDataMetric(value: "1280", title: "预计收益（元）", subtitle: "较昨日 +12%")], accent: .zsPrimary
        ))
        stack.addArrangedSubview(ZSQuickGridView(items: [
            ("待付款", "creditcard", .zsPrimary, .zsTintBg), ("待咨询", "calendar", .zsInfo, .zsInfoBg),
            ("待评价", "star", .zsPriceRed, .zsErrorBg), ("全部订单", "list.bullet", .zsSuccess, .zsSuccessBg),
            ("来访管理", "person.2", .zsChart5, UIColor(zsHex: 0xF1EEFF)), ("派单记录", "arrow.triangle.branch", .zsWarning, .zsWarningBg)
        ]))
        stack.addArrangedSubview(ZSOrderCardView(orderNo: "ZS202612290001", status: "待支付", statusType: .warning,
                                                title: "心理咨询 · 50 分钟", detail: "咨询师 李静 · 2026-12-30 14:00", price: "200"))
        stack.addArrangedSubview(ZSInputField(label: "手机号", placeholder: "请输入手机号", required: true, keyboardType: .phonePad))
        stack.addArrangedSubview(ZSSwitchRow(title: "接受咨询", subtitle: "开启后用户可预约", isOn: true))
        stack.addArrangedSubview(ZSSegmentedTabs(items: ["推荐", "新锐", "好评"], selectedIndex: 0))
        stack.addArrangedSubview(ZSChatBubbleView(text: "你好，最近总是睡不好。", isMine: false, time: "14:00"))
        stack.addArrangedSubview(ZSChatBubbleView(text: "我们可以先聊聊你的作息。", isMine: true))
        stack.addArrangedSubview(ZSStatusView(kind: .empty))
    }
}