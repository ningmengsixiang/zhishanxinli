@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsGradient

/** Android 原生 View 组件总览（可直接放入 Activity 的 setContentView 做组件验收）。 */
class ZsUIKitGalleryView(context: Context) : ScrollView(context) {
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.zsDp(12f).toInt(), context.zsDp(12f).toInt(), context.zsDp(12f).toInt(), context.zsDp(24f).toInt())
    }

    init {
        setBackgroundColor(ZsColors.pageMutedBg)
        addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        build()
    }

    private fun title(text: String): TextView = TextView(context).apply {
        this.text = text; textSize = ZsDimens.FontH3; setTextColor(ZsColors.textPrimary)
        setTypeface(typeface, Typeface.BOLD); setPadding(0, context.zsDp(8f).toInt(), 0, context.zsDp(4f).toInt())
    }

    private fun add(view: android.view.View, top: Float = 8f) {
        column.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.zsDp(top).toInt()
        })
    }

    private fun build() {
        // Hero
        val hero = TextView(context).apply {
            text = "智善心理在线 · 原生 UIKit 组件库"
            textSize = 20f; setTextColor(ZsColors.textPrimary)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.BOTTOM
            setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(12f).toInt(), context.zsDp(16f).toInt())
            background = context.zsGradient(intArrayOf(ZsColors.gradientStart, ZsColors.gradientMid, Color.WHITE), context.zsDp(12f))
            minimumHeight = context.zsDp(128f).toInt()
        }
        add(hero, 0f)
        hero.layoutParams = hero.layoutParams.apply { height = context.zsDp(128f).toInt() }
        add(ZsNavBar(context).apply { setTitle("组件库"); rightButton.text = "⋯" })
        add(ZsSearchBar(context).apply { input.hint = "搜索咨询师、倾诉师、内容" })
        add(ZsCategoryGridView(context).apply {
            bind(listOf("♡" to "恋爱情感", "⌂" to "婚姻家庭", "☁" to "情绪压力", "☺" to "人际关系", "☘" to "个人成长"))
        })
        add(ZsBentoGridView(context).apply { bind(ZsBentoGridView.defaults(context)) })
        add(ZsGuideBarView(context))

        add(title("按钮 / Button"))
        add(ZsButton(context).apply { text = "立即预约"; style = ZsButton.Style.PRIMARY })
        add(ZsButton(context).apply { text = "上一题"; style = ZsButton.Style.OUTLINE })
        add(ZsButton(context).apply { text = "先聊聊"; style = ZsButton.Style.DARK })
        add(ZsButton(context).apply { text = "提现"; style = ZsButton.Style.GHOST })
        add(ZsButton(context).apply { text = "提交"; style = ZsButton.Style.PRIMARY; loading = true })
        add(ZsSplitActionBar(context))

        add(title("标签 / 价格 / 进度"))
        val tagRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("年审" to ZsTagView.TagType.VERIFIED, "擅长" to ZsTagView.TagType.SPECIALTY,
            "签名" to ZsTagView.TagType.SIGNATURE, "成功" to ZsTagView.TagType.SUCCESS,
            "警告" to ZsTagView.TagType.WARNING, "错误" to ZsTagView.TagType.DANGER).forEachIndexed { i, pair ->
            tagRow.addView(ZsTagView(context).apply { text = pair.first; tagType = pair.second },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = context.zsDp(4f).toInt()
                })
        }
        add(tagRow)
        add(ZsPriceView(context).apply { set("200", "起") })
        add(ZsProgressView(context).apply { progress = 62 })

        add(title("卡片 / 头像"))
        add(ZsCardView(context).apply {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(ZsAvatarView(context).apply { bind("王医生", 44f) })
            row.addView(TextView(context).apply { text = "  王明 · 国家二级心理咨询师"; textSize = ZsDimens.FontH3; setTextColor(ZsColors.textPrimary) })
            addViewToContent(row)
            addViewToContent(TextView(context).apply { text = "擅长：恋爱情感、婚姻家庭、情绪压力"; textSize = ZsDimens.FontBody; setTextColor(ZsColors.textSecondary) })
        })

        add(ZsTestOptionView(context).apply { bind("A. 经常感到焦虑和紧张", false) })
        add(ZsTestOptionView(context).apply { bind("B. 很少感到焦虑", true) })
        add(ZsCounselorCardView(context).apply {
            bind("李静", "国家二级心理咨询师 · 从业 8 年", "3219h", "1183", listOf("恋爱情感", "情绪压力"), "杭州", "200")
        })
        add(ZsListenerCardView(context).apply {
            bind("小暖", "温暖陪伴", "100%", "1183", "4.9", "擅长倾听你的情绪，陪你度过难熬的夜晚。", "50", "25分钟", false)
        })
        add(ZsGuaranteeBar(context))
        add(ZsCounselorDataCardView(context).apply {
            bind("咨询数据", "▤", ZsColors.counselorData, listOf(
                Triple("128", "累计咨询", null), Triple("12", "今日新增", null), Triple("4.9", "评分", null)
            ))
        })
        add(ZsCounselorDataCardView(context).apply {
            bind("今日预计收益", "¥", ZsColors.counselorEarnings, listOf(
                Triple("1280", "预计收益（元）", "较昨日 +12%")
            ))
        })
        add(ZsQuickGridView(context).apply {
            bind(listOf(
                ZsQuickItem("待付款", "¥", ZsColors.primary, ZsColors.tintBg),
                ZsQuickItem("待咨询", "▤", ZsColors.info, ZsColors.infoBg),
                ZsQuickItem("待评价", "★", ZsColors.priceRed, ZsColors.errorBg),
                ZsQuickItem("全部订单", "≡", ZsColors.success, ZsColors.successBg),
                ZsQuickItem("来访管理", "☺", ZsColors.chart5, 0xFFF1EEFF.toInt()),
                ZsQuickItem("派单记录", "↗", ZsColors.warning, ZsColors.warningBg)
            ))
        })
        add(ZsOrderCardView(context).apply {
            bind("ZS202612290001", "待支付", ZsTagView.TagType.WARNING, "心理咨询 · 50 分钟", "咨询师 李静 · 2026-12-30 14:00")
        })
        add(ZsInputView(context).apply { bind("手机号", "请输入手机号", true) })
        add(ZsSwitchRow(context).apply { bind("接受咨询", "开启后用户可预约", true) })
        add(ZsSegmentedTabs(context).apply { bind(listOf("推荐", "新锐", "好评"), 0) })
        add(ZsChatBubbleView(context).apply { bind("你好，最近总是睡不好。", false) })
        add(ZsChatBubbleView(context).apply { bind("我们可以先聊聊你的作息。", true) })
        add(title("七状态 / StatusView"))
        add(ZsStatusView(context).apply { kind = ZsStatusView.Kind.EMPTY })
    }
}