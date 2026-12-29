@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp

data class ZsTabItem(val title: String, val glyph: String)

/** 底部标签栏：用户端 5 项 / 咨询师端 4 项；高 50dp，白底，选中橙。 */
class ZsTabBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onSelect: ((Int) -> Unit)? = null
    private var items: List<ZsTabItem> = emptyList()
    private val iconViews = mutableListOf<TextView>()
    private val labelViews = mutableListOf<TextView>()

    var selectedIndex: Int = 0
        set(value) { field = value; applySelection() }

    init {
        orientation = HORIZONTAL
        background = context.drawableOf(Color.WHITE)
        elevation = context.zsDp(6f)
        setPadding(0, context.zsDp(4f).toInt(), 0, context.zsDp(4f).toInt())
    }

    private fun Context.drawableOf(color: Int) = android.graphics.drawable.ColorDrawable(color)

    fun bind(items: List<ZsTabItem>, initial: Int = 0) {
        removeAllViews()
        iconViews.clear(); labelViews.clear()
        this.items = items
        this.selectedIndex = initial
        weightSum = items.size.toFloat()
        items.forEachIndexed { index, item ->
            val column = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener {
                    selectedIndex = index
                    onSelect?.invoke(index)
                }
            }
            val icon = TextView(context).apply {
                text = item.glyph; textSize = 18f; gravity = Gravity.CENTER; includeFontPadding = false
            }
            val label = TextView(context).apply {
                text = item.title; textSize = 10f; gravity = Gravity.CENTER; includeFontPadding = false
            }
            column.addView(icon, LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(26f).toInt()))
            column.addView(label, LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(14f).toInt()))
            addView(column, LayoutParams(0, context.zsDp(ZsDimens.TabBar).toInt(), 1f))
            iconViews.add(icon); labelViews.add(label)
        }
        applySelection()
    }

    private fun applySelection() {
        iconViews.forEachIndexed { index, view ->
            val selected = index == selectedIndex
            view.setTextColor(if (selected) ZsColors.primary else ZsColors.textTertiary)
            labelViews[index].setTextColor(if (selected) ZsColors.primary else 0xFF8A8A8A.toInt())
            labelViews[index].setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    companion object {
        val USER_TABS = listOf(
            ZsTabItem("首页", "⌂"), ZsTabItem("倾诉", "♡"), ZsTabItem("咨询", "☺"),
            ZsTabItem("消息", "✉"), ZsTabItem("我的", "●")
        )
        val COUNSELOR_TABS = listOf(
            ZsTabItem("工作台", "▦"), ZsTabItem("消息", "✉"), ZsTabItem("日程", "▤"), ZsTabItem("我的", "●")
        )
    }
}