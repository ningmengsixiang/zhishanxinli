@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import com.zhishan.uikit.R
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.ZsOpacity
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsPill
import com.zhishan.uikit.theme.zsSp

/** 品牌按钮（Android 原生 View）：主 / 描边 / 深色 / 幽灵 / 小号 / 文字。 */
class ZsButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : Button(context, attrs, defStyleAttr) {

    enum class Style { PRIMARY, OUTLINE, DARK, GHOST, SMALL, LINK, CIRCLE_ONLINE, CIRCLE_BUSY }

    var style: Style = Style.PRIMARY
        set(value) { field = value; applyStyle() }
    var accessible: Boolean = false
        set(value) { field = value; applyStyle() }
    var loading: Boolean = false
        set(value) { field = value; applyLoading() }

    private var originalText: CharSequence? = null

    init {
        isAllCaps = false
        gravity = Gravity.CENTER
        includeFontPadding = false
        minimumHeight = context.zsDp(ZsDimens.TouchTarget).toInt()
        minimumHeight = context.zsDp(ZsDimens.TouchTarget).toInt()
        setPadding(
            context.zsDp(ZsDimens.SpaceLg).toInt(), 0,
            context.zsDp(ZsDimens.SpaceLg).toInt(), 0
        )
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, R.styleable.ZsButton)
            val styleIndex = ta.getInt(R.styleable.ZsButton_zsStyle, 0)
            style = Style.values().getOrElse(styleIndex) { Style.PRIMARY }
            accessible = ta.getBoolean(R.styleable.ZsButton_zsAccessible, false)
            ta.recycle()
        }
        applyStyle()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val desired = context.zsDp(
            when (style) {
                Style.GHOST, Style.SMALL -> ZsDimens.ControlSm
                Style.CIRCLE_ONLINE, Style.CIRCLE_BUSY -> 28f
                else -> ZsDimens.ControlLg
            }
        ).toInt()
        if (measuredHeight < desired) setMeasuredDimension(measuredWidth, desired)
    }

    private fun applyStyle() {
        textSize = when (style) {
            Style.SMALL, Style.GHOST -> ZsDimens.FontSub
            Style.LINK -> ZsDimens.FontBody
            else -> ZsDimens.FontH3
        }
        setTextColor(Color.WHITE)
        val radius = context.zsDp(ZsDimens.RadiusPill)
        when (style) {
            Style.PRIMARY -> background = context.zsPill(if (accessible) ZsColors.primaryAccessible else ZsColors.primary)
            Style.OUTLINE -> {
                background = context.zsPill(Color.WHITE, context.zsDp(1f).toInt(), ZsColors.primary)
                setTextColor(ZsColors.primary)
            }
            Style.DARK -> background = context.zsPill(ZsColors.darkAction)
            Style.GHOST, Style.SMALL -> {
                background = context.zsPill(Color.WHITE, context.zsDp(1f).toInt(), ZsColors.borderCard)
                setTextColor(ZsColors.textPrimary)
            }
            Style.LINK -> {
                background = null
                setTextColor(ZsColors.info)
            }
            Style.CIRCLE_ONLINE, Style.CIRCLE_BUSY -> {
                background = context.zsPill(if (style == Style.CIRCLE_ONLINE) ZsColors.primary else ZsColors.priceRed)
                minimumWidth = context.zsDp(28f).toInt()
                minimumWidth = context.zsDp(28f).toInt()
            }
        }
        if (style != Style.CIRCLE_ONLINE && style != Style.CIRCLE_BUSY) minimumWidth = 0
        alpha = if (isEnabled) 1f else ZsOpacity.disabled
        // ensure radius variable used (reserved for future non-pill variants)
        @Suppress("UNUSED_VARIABLE") val unused = radius
    }

    private fun applyLoading() {
        if (loading) {
            if (originalText == null) originalText = text
            text = "处理中…"
            isEnabled = false
        } else {
            originalText?.let { text = it }
            isEnabled = true
        }
        alpha = if (isEnabled) 1f else ZsOpacity.disabled
    }
}

/** 双拼吸底栏：左 42% 深色 + 右 58% 品牌橙，外轮廓 pill。 */
class ZsSplitActionBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    val leadingButton = ZsButton(context).apply { style = ZsButton.Style.DARK; text = "先聊聊" }
    val trailingButton = ZsButton(context).apply { style = ZsButton.Style.PRIMARY; text = "去预约" }

    init {
        orientation = HORIZONTAL
        background = context.zsPill(ZsColors.darkAction)
        clipToOutline = true
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(ZsDimens.ControlLg).toInt())
        addView(leadingButton, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.42f))
        addView(trailingButton, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.58f))
        leadingButton.minimumHeight = 0
        trailingButton.minimumHeight = 0
        leadingButton.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
        trailingButton.layoutParams.height = ViewGroup.LayoutParams.MATCH_PARENT
    }
}