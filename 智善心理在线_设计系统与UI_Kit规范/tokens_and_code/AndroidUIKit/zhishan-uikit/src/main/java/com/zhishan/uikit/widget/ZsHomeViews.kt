@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.util.AttributeSet

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsGradient
import com.zhishan.uikit.theme.zsPill
import com.zhishan.uikit.theme.zsRoundRect

private fun Context.label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); includeFontPadding = false
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

data class ZsBentoItem(val title: String, val subtitle: String, val startColor: Int, val endColor: Int, val glyph: String)

/** 首页金刚区 2×2 彩色渐变卡。 */
class ZsBentoGridView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onTap: ((Int) -> Unit)? = null
    private val rows = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        addView(rows, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun bind(items: List<ZsBentoItem>) {
        rows.removeAllViews()
        items.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(context).apply { orientation = HORIZONTAL; weightSum = 2f }
            pair.forEachIndexed { col, item ->
                val index = rowIndex * 2 + col
                val card = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = context.zsGradient(intArrayOf(item.startColor, item.endColor))
                    setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(10f).toInt(), 0)
                    setOnClickListener { onTap?.invoke(index) }
                }
                val texts = LinearLayout(context).apply { orientation = VERTICAL }
                texts.addView(context.label(item.title, 17f, Color.WHITE, true))
                texts.addView(context.label(item.subtitle, 11f, 0xEBFFFFFF.toInt()))
                card.addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
                card.addView(context.label(item.glyph, 34f, 0xDFFFFFFF.toInt()).apply { gravity = Gravity.CENTER })
                row.addView(card, LayoutParams(0, context.zsDp(76f).toInt(), 1f).apply {
                    leftMargin = if (col == 0) 0 else context.zsDp(5f).toInt()
                    rightMargin = if (col == 0) context.zsDp(5f).toInt() else 0
                })
            }
            rows.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = if (rowIndex == 0) 0 else context.zsDp(10f).toInt()
            })
        }
    }

    companion object {
        fun defaults(context: Context) = listOf(
            ZsBentoItem("心理咨询", "专业咨询师 1 对 1", ZsColors.zsBentoConsultStart, ZsColors.zsBentoConsultEnd, "♥"),
            ZsBentoItem("心理测评", "科学量表 了解自己", ZsColors.zsBentoTestStart, ZsColors.zsBentoTestEnd, "▤"),
            ZsBentoItem("倾诉热线", "24 小时温暖陪伴", ZsColors.zsBentoHotlineStart, ZsColors.zsBentoHotlineEnd, "☎"),
            ZsBentoItem("心理百科", "专业科普 每日更新", ZsColors.zsBentoWikiStart, ZsColors.zsBentoWikiEnd, "❏")
        )
    }
}

/** 5 列分类入口（白卡、线性图标 + 12sp 文案）。 */
class ZsCategoryGridView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onTap: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd))
        elevation = context.zsDp(1f)
        setPadding(context.zsDp(6f).toInt(), context.zsDp(6f).toInt(), context.zsDp(6f).toInt(), context.zsDp(6f).toInt())
    }

    fun bind(items: List<Pair<String, String>>) {
        removeAllViews()
        items.take(5).forEachIndexed { index, item ->
            val cell = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener { onTap?.invoke(index) }
                addView(context.label(item.second, 20f, ZsColors.textBody).apply { gravity = Gravity.CENTER },
                    LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(28f).toInt()))
                addView(context.label(item.first, 12f, ZsColors.textBody, true).apply { gravity = Gravity.CENTER })
            }
            addView(cell, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
    }
}

/** 咨询指南条：白底 + 1dp 橙描边 + 12dp 圆角 + 42dp 高。 */
class ZsGuideBarView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onTap: (() -> Unit)? = null
    private val questionView = context.label("", 13f, ZsColors.textPrimary, true).apply { maxLines = 1 }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd), context.zsDp(1f).toInt(), ZsColors.tintBorder)
        setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(12f).toInt(), 0)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(42f).toInt())
        addView(context.label("❏", 16f, ZsColors.primary))
        addView(context.label(" 咨询指南 ", 13f, ZsColors.primary, true))
        addView(questionView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(context.label("›", 18f, ZsColors.textTertiary))
        setOnClickListener { onTap?.invoke() }
        bind("第一次做心理咨询，我该准备什么？")
    }

    fun bind(question: String) { questionView.text = question }
}

/** 咨询师工作台数据卡：浅蓝 / 浅橙标题条 + 等宽指标。 */
class ZsCounselorDataCardView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val header = LinearLayout(context)
    private val metricsRow = LinearLayout(context).apply { orientation = HORIZONTAL; weightSum = 3f }
    private val titleView = context.label("", ZsDimens.FontBody, ZsColors.textPrimary, true)
    private val iconView = context.label("", 16f, ZsColors.primary)

    init {
        orientation = VERTICAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusLg))
        elevation = context.zsDp(2f)
        header.orientation = HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(12f).toInt(), 0)
        header.addView(iconView)
        header.addView(titleView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = context.zsDp(6f).toInt() })
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(42f).toInt()))
        addView(metricsRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.zsDp(12f).toInt(); bottomMargin = context.zsDp(12f).toInt()
            leftMargin = context.zsDp(8f).toInt(); rightMargin = context.zsDp(8f).toInt()
        })
    }

    fun bind(title: String, glyph: String, headerColor: Int, metrics: List<Triple<String, String, String?>>, accent: Int = ZsColors.primary) {
        header.setBackgroundColor(headerColor)
        titleView.text = title
        iconView.text = glyph
        iconView.setTextColor(accent)
        metricsRow.removeAllViews()
        metrics.forEach { (value, label, subtitle) ->
            val column = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER }
            column.addView(context.label(value, 22f, ZsColors.textPrimary, true).apply { gravity = Gravity.CENTER })
            column.addView(context.label(label, ZsDimens.FontSub, ZsColors.textSecondary).apply { gravity = Gravity.CENTER })
            if (subtitle != null) column.addView(context.label(subtitle, 11f, accent, true).apply { gravity = Gravity.CENTER })
            metricsRow.addView(column, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
    }
}

/** 工作台 3×2 快捷入口网格。 */
class ZsQuickGridView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onTap: ((Int) -> Unit)? = null

    init {
        orientation = VERTICAL
    }

    fun bind(items: List<ZsQuickItem>) {
        removeAllViews()
        items.chunked(3).forEachIndexed { rowIndex, rowItems ->
            val row = LinearLayout(context).apply { orientation = HORIZONTAL; weightSum = 3f }
            rowItems.forEachIndexed { col, item ->
                val index = rowIndex * 3 + col
                val card = LinearLayout(context).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = context.zsRoundRect(Color.WHITE, context.zsDp(14f))
                    elevation = context.zsDp(1f)
                    setPadding(0, context.zsDp(10f).toInt(), 0, context.zsDp(10f).toInt())
                    setOnClickListener { onTap?.invoke(index) }
                }
                val circle = TextView(context).apply {
                    text = item.glyph; textSize = 18f; gravity = Gravity.CENTER
                    setTextColor(item.tintColor)
                    background = context.zsPill(item.bgColor)
                }
                card.addView(circle, LayoutParams(context.zsDp(36f).toInt(), context.zsDp(36f).toInt()))
                card.addView(context.label(item.title, 12f, ZsColors.textPrimary, true).apply { gravity = Gravity.CENTER },
                    LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(6f).toInt() })
                row.addView(card, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = if (col == 0) 0 else context.zsDp(5f).toInt()
                    rightMargin = if (col == 2) 0 else context.zsDp(5f).toInt()
                })
            }
            addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = if (rowIndex == 0) 0 else context.zsDp(10f).toInt()
            })
        }
    }
}

data class ZsQuickItem(val title: String, val glyph: String, val tintColor: Int, val bgColor: Int)