@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.R
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsPill
import com.zhishan.uikit.theme.zsRoundRect

/** 标签：specialty / verified / signature / success / warning / danger / info。 */
class ZsTagView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextView(context, attrs) {

    enum class TagType { SPECIALTY, VERIFIED, SIGNATURE, SUCCESS, WARNING, DANGER, INFO }

    var tagType: TagType = TagType.SPECIALTY
        set(value) { field = value; applyStyle() }

    init {
        gravity = Gravity.CENTER
        includeFontPadding = false
        textSize = ZsDimens.FontCaption
        setPadding(
            context.zsDp(8f).toInt(), context.zsDp(3f).toInt(),
            context.zsDp(8f).toInt(), context.zsDp(3f).toInt()
        )
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, R.styleable.ZsTagView)
            tagType = TagType.values().getOrElse(ta.getInt(R.styleable.ZsTagView_zsTagType, 0)) { TagType.SPECIALTY }
            ta.recycle()
        }
        applyStyle()
    }

    private fun applyStyle() {
        setTextColor(ZsColors.primary)
        when (tagType) {
            TagType.SPECIALTY -> background = context.zsPill(Color.WHITE, context.zsDp(0.5f).toInt(), ZsColors.tintBorder)
            TagType.VERIFIED -> background = context.zsRoundRect(ZsColors.tintBg, context.zsDp(ZsDimens.RadiusXs), context.zsDp(0.5f).toInt(), ZsColors.tintBorder)
            TagType.SIGNATURE -> {
                background = context.zsPill(ZsColors.infoBg, context.zsDp(0.5f).toInt(), ZsColors.info)
                setTextColor(ZsColors.info)
            }
            TagType.SUCCESS -> { background = context.zsPill(ZsColors.successBg); setTextColor(ZsColors.success) }
            TagType.WARNING -> { background = context.zsPill(ZsColors.warningBg); setTextColor(ZsColors.warning) }
            TagType.DANGER -> { background = context.zsPill(ZsColors.errorBg); setTextColor(ZsColors.priceRed) }
            TagType.INFO -> { background = context.zsPill(ZsColors.infoBg); setTextColor(ZsColors.info) }
        }
    }
}

/** 未读数徽标（红点 / 数字，>99 显示 99+）。 */
class ZsBadgeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextView(context, attrs) {
    var count: Int = 0
        set(value) { field = value; reload() }

    init {
        gravity = Gravity.CENTER
        textSize = 10f
        setTextColor(Color.WHITE)
        includeFontPadding = false
        minimumWidth = context.zsDp(16f).toInt()
        minimumHeight = context.zsDp(16f).toInt()
        setPadding(context.zsDp(4f).toInt(), 0, context.zsDp(4f).toInt(), 0)
        background = context.zsPill(ZsColors.priceRed)
        reload()
    }

    private fun reload() {
        visibility = if (count <= 0) View.GONE else View.VISIBLE
        text = if (count > 99) "99+" else count.toString()
    }
}

/** 标准卡片容器：白底、12pt 圆角、阴影。 */
class ZsCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    val content: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            context.zsDp(ZsDimens.SpaceLg).toInt(), context.zsDp(ZsDimens.SpaceLg).toInt(),
            context.zsDp(ZsDimens.SpaceLg).toInt(), context.zsDp(ZsDimens.SpaceLg).toInt()
        )
    }

    init {
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd))
        elevation = context.zsDp(2f)
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun addViewToContent(view: View, params: LayoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)) {
        content.addView(view, params)
    }
}

/** 价格：¥ + 金额 + 后缀；0 显示「免费」。 */
class ZsPriceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val symbol = TextView(context).apply { text = "¥"; textSize = ZsDimens.FontPrice * 0.72f; setTextColor(ZsColors.priceRed) }
    private val amount = TextView(context).apply { textSize = ZsDimens.FontPrice; setTextColor(ZsColors.priceRed); paint.isFakeBoldText = true }
    private val suffix = TextView(context).apply { textSize = ZsDimens.FontCaption; setTextColor(ZsColors.priceRed) }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.BOTTOM
        addView(symbol)
        addView(amount)
        addView(suffix)
    }

    fun set(amountText: String, suffixText: String = "起") {
        val free = amountText == "0" || amountText == "0.00"
        symbol.visibility = if (free) View.GONE else View.VISIBLE
        suffix.visibility = if (free || suffixText.isEmpty()) View.GONE else View.VISIBLE
        amount.text = if (free) "免费" else amountText
        suffix.text = suffixText
    }
}