@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.util.AttributeSet

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsGradient
import com.zhishan.uikit.theme.zsPill
import com.zhishan.uikit.theme.zsRoundRect

private fun Context.tv(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        includeFontPadding = false
        if (bold) setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
    }

/** 测评选项：高 46dp pill；选中浅橙 + 橙描边 + 实心点。 */
class ZsTestOptionView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val radio = TextView(context).apply { textSize = 12f; gravity = Gravity.CENTER }
    val labelView: TextView = context.tv("", ZsDimens.FontBody, ZsColors.textPrimary)
    var onSelectedChange: ((Boolean) -> Unit)? = null

    var isChosen: Boolean = false
        set(value) { field = value; applyStyle() }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.zsDp(16f).toInt(), 0, context.zsDp(16f).toInt(), 0)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(ZsDimens.ControlLg).toInt())
        addView(labelView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(radio, LayoutParams(context.zsDp(22f).toInt(), context.zsDp(22f).toInt()))
        setOnClickListener {
            isChosen = !isChosen
            onSelectedChange?.invoke(isChosen)
        }
        applyStyle()
    }

    fun bind(text: String, isSelected: Boolean = false) {
        labelView.text = text
        isChosen = isSelected
    }

    private fun applyStyle() {
        background = context.zsPill(
            if (isChosen) ZsColors.tintBg else Color.WHITE,
            context.zsDp(1f).toInt(),
            if (isChosen) ZsColors.tintBorder else ZsColors.borderCard
        )
        radio.text = if (isChosen) "●" else "○"
        radio.setTextColor(if (isChosen) ZsColors.primary else ZsColors.disabledText)
        isSelected = isChosen
    }
}

/** 交易保障条：品牌浅底 + 顶部 16dp 圆角。 */
class ZsGuaranteeBar @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    init {
        orientation = VERTICAL
        setPadding(context.zsDp(16f).toInt(), context.zsDp(12f).toInt(), context.zsDp(16f).toInt(), context.zsDp(12f).toInt())
        background = context.zsRoundRect(ZsColors.tintBg, context.zsDp(ZsDimens.RadiusLg))
        addView(context.tv("🛡 交易保障", ZsDimens.FontBody, ZsColors.textPrimary, true))
        val row = LinearLayout(context).apply { orientation = HORIZONTAL; weightSum = 4f }
        listOf("官方认证", "隐私保护", "不满意重约", "售后保障").forEach {
            val cell = context.tv(it, ZsDimens.FontSub, ZsColors.primary)
            cell.gravity = Gravity.CENTER
            row.addView(cell, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(8f).toInt() })
    }
}

/** 咨询师推荐横卡：左图 106×126dp，右 5 行，价格红。 */
class ZsCounselorCardView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val photo = FrameLayout(context)
    private val info = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = HORIZONTAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd))
        elevation = context.zsDp(2f)
        addView(photo, LayoutParams(context.zsDp(106f).toInt(), context.zsDp(126f).toInt()))
        addView(info, LayoutParams(0, context.zsDp(126f).toInt(), 1f).apply {
            leftMargin = context.zsDp(8f).toInt()
            rightMargin = context.zsDp(8f).toInt()
            topMargin = context.zsDp(8f).toInt()
            bottomMargin = context.zsDp(8f).toInt()
        })
    }

    fun bind(name: String, credential: String, hours: String, reviews: String,
             tags: List<String>, city: String, price: String) {
        photo.removeAllViews()
        photo.background = context.zsRoundRect(0xFFFFE8D8.toInt(), context.zsDp(ZsDimens.RadiusMd))
        val initial = context.tv(name.take(1), 34f, ZsColors.primary, true)
        initial.gravity = Gravity.CENTER
        photo.addView(initial, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT).apply {
            bottomMargin = context.zsDp(18f).toInt()
        })
        val strip = LinearLayout(context).apply { orientation = HORIZONTAL }
        strip.addView(context.tv("可约", 9f, Color.WHITE).apply { gravity = Gravity.CENTER; setBackgroundColor(ZsColors.primary) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.42f))
        strip.addView(context.tv("今天17点", 9f, Color.WHITE).apply { gravity = Gravity.CENTER; setBackgroundColor(0xB82B2B2B.toInt()) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.58f))
        photo.addView(strip, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, context.zsDp(18f).toInt(), Gravity.BOTTOM))

        info.removeAllViews()
        val nameRow = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        nameRow.addView(context.tv(name, ZsDimens.FontH3, ZsColors.textPrimary, true))
        nameRow.addView(ZsTagView(context).apply { text = "年审"; tagType = ZsTagView.TagType.VERIFIED },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = context.zsDp(6f).toInt() })
        info.addView(nameRow)
        info.addView(context.tv(credential, ZsDimens.FontSub, ZsColors.textSecondary))
        info.addView(context.tv("${hours} 经验  |  ${reviews} 条口碑", 10.5f, ZsColors.textBody))
        val tagRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        tags.take(3).forEach { t ->
            tagRow.addView(ZsTagView(context).apply { text = t }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = context.zsDp(6f).toInt() })
        }
        info.addView(tagRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(4f).toInt() })
        val bottom = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bottom.addView(context.tv(city, 10f, ZsColors.textTertiary), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bottom.addView(ZsPriceView(context).apply { set(price, "起") })
        info.addView(bottom, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(4f).toInt() })
    }
}

/** 倾诉师推荐横卡：左 104×126dp，状态角标，右侧数据行橙色 + 28dp 圆形按钮。 */
class ZsListenerCardView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val photo = FrameLayout(context)
    private val info = LinearLayout(context).apply { orientation = VERTICAL }
    val callButton = ZsButton(context).apply { style = ZsButton.Style.CIRCLE_ONLINE; text = "☎" }
    private val statusTag = context.tv("在线", 9f, ZsColors.primary, true).apply {
        gravity = Gravity.CENTER
        background = context.zsPill(Color.WHITE)
        setPadding(context.zsDp(6f).toInt(), 0, context.zsDp(6f).toInt(), 0)
    }

    init {
        orientation = HORIZONTAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd))
        elevation = context.zsDp(2f)
        addView(photo, LayoutParams(context.zsDp(104f).toInt(), context.zsDp(126f).toInt()))
        addView(info, LayoutParams(0, context.zsDp(126f).toInt(), 1f).apply {
            leftMargin = context.zsDp(8f).toInt(); rightMargin = context.zsDp(12f).toInt()
            topMargin = context.zsDp(8f).toInt(); bottomMargin = context.zsDp(8f).toInt()
        })
        callButton.minimumWidth = context.zsDp(28f).toInt()
        callButton.layoutParams = LayoutParams(context.zsDp(28f).toInt(), context.zsDp(28f).toInt())
    }

    fun bind(name: String, signature: String, responseRate: String, services: String,
             rating: String, intro: String, price: String, duration: String, busy: Boolean = false) {
        photo.removeAllViews()
        photo.background = context.zsRoundRect(0xFFFFE8D8.toInt(), context.zsDp(ZsDimens.RadiusMd))
        val initial = context.tv(name.take(1), 34f, ZsColors.primary, true).apply { gravity = Gravity.CENTER }
        photo.addView(initial, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        statusTag.text = if (busy) "忙碌中" else "在线"
        statusTag.setTextColor(if (busy) ZsColors.priceRed else ZsColors.primary)
        photo.addView(statusTag, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, context.zsDp(16f).toInt(), Gravity.TOP or Gravity.START).apply {
            leftMargin = context.zsDp(6f).toInt(); topMargin = context.zsDp(6f).toInt()
        })

        info.removeAllViews()
        val nameRow = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        nameRow.addView(context.tv(name, ZsDimens.FontH3, ZsColors.textPrimary, true))
        val sig = context.tv(signature, ZsDimens.FontCaption, ZsColors.info)
        sig.background = context.zsPill(ZsColors.infoBg)
        sig.setPadding(context.zsDp(6f).toInt(), context.zsDp(2f).toInt(), context.zsDp(6f).toInt(), context.zsDp(2f).toInt())
        nameRow.addView(sig, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = context.zsDp(6f).toInt() })
        info.addView(nameRow)
        info.addView(context.tv("${responseRate}响应率 | ${services}服务人次 | ${rating}评分", 10.5f, ZsColors.primary, true))
        val introView = context.tv(intro, ZsDimens.FontSub, ZsColors.textSecondary).apply { maxLines = 2 }
        info.addView(introView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(2f).toInt() })
        val bottom = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bottom.addView(context.tv("¥$price/$duration", 15f, ZsColors.priceRed, true), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bottom.addView(callButton)
        info.addView(bottom, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(4f).toInt() })
    }
}