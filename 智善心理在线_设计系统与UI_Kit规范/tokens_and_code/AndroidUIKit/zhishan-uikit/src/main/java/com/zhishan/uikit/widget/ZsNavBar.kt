@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.util.AttributeSet

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsRoundRect

/** 自定义导航栏：44dp 内容高度，左右 44dp 触控区。 */
class ZsNavBar @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    val backButton = TextView(context).apply {
        text = "‹"; textSize = 30f; gravity = Gravity.CENTER; setTextColor(ZsColors.textPrimary)
        contentDescription = "返回"
    }
    val titleView = TextView(context).apply {
        textSize = ZsDimens.FontH3; setTextColor(ZsColors.textPrimary); gravity = Gravity.CENTER
        paint.isFakeBoldText = true
    }
    val rightButton = TextView(context).apply {
        gravity = Gravity.CENTER; setTextColor(ZsColors.textPrimary)
    }
    var onBack: (() -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.zsDp(ZsDimens.NavBar + 24f).toInt()
        setPadding(context.zsDp(4f).toInt(), context.zsDp(24f).toInt(), context.zsDp(4f).toInt(), 0)
        addView(backButton, LayoutParams(context.zsDp(44f).toInt(), context.zsDp(44f).toInt()))
        addView(titleView, LayoutParams(0, context.zsDp(44f).toInt(), 1f))
        addView(rightButton, LayoutParams(context.zsDp(44f).toInt(), context.zsDp(44f).toInt()))
        backButton.setOnClickListener { onBack?.invoke() }
    }

    fun setTitle(title: String) { titleView.text = title }
}