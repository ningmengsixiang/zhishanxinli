@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.zhishan.uikit.R
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsPill

/** 七状态容器。 */
class ZsStatusView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    enum class Kind { LOADING, EMPTY, ERROR, FORBIDDEN, SUBMITTING, SUCCESS, READONLY }

    private val iconView = TextView(context).apply { textSize = 32f; gravity = Gravity.CENTER }
    private val titleView = TextView(context).apply { textSize = ZsDimens.FontH3; setTextColor(ZsColors.textPrimary); gravity = Gravity.CENTER }
    private val messageView = TextView(context).apply { textSize = ZsDimens.FontBody; setTextColor(ZsColors.textSecondary); gravity = Gravity.CENTER }
    private val skeleton = LinearLayout(context).apply { orientation = VERTICAL }
    val actionButton = ZsButton(context).apply { style = ZsButton.Style.OUTLINE }

    var kind: Kind = Kind.EMPTY
        set(value) { field = value; reload() }
    var onAction: (() -> Unit)? = null
    var customMessage: String? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(context.zsDp(24f).toInt(), context.zsDp(24f).toInt(), context.zsDp(24f).toInt(), context.zsDp(24f).toInt())
        addView(iconView)
        addView(titleView)
        addView(messageView)
        repeat(3) { i ->
            skeleton.addView(ZsSkeletonView(context).apply {
                layoutParams = LayoutParams(context.zsDp(if (i == 1) 260f else 210f).toInt(), context.zsDp(14f).toInt()).apply { topMargin = context.zsDp(10f).toInt() }
            })
        }
        addView(skeleton)
        addView(actionButton, LayoutParams(context.zsDp(132f).toInt(), context.zsDp(ZsDimens.ControlMd).toInt()).apply { topMargin = context.zsDp(12f).toInt() })
        actionButton.setOnClickListener { onAction?.invoke() }
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, R.styleable.ZsStatusView)
            kind = Kind.values().getOrElse(ta.getInt(R.styleable.ZsStatusView_zsStatusKind, 1)) { Kind.EMPTY }
            ta.recycle()
        }
        reload()
    }

    private fun reload() {
        skeleton.visibility = if (kind == Kind.LOADING) View.VISIBLE else View.GONE
        iconView.visibility = if (kind == Kind.LOADING || kind == Kind.SUCCESS) View.GONE else View.VISIBLE
        messageView.visibility = View.GONE
        actionButton.visibility = View.GONE
        titleView.visibility = View.VISIBLE
        val text = customMessage ?: when (kind) {
            Kind.LOADING -> "正在加载内容…"
            Kind.EMPTY -> "暂无内容"
            Kind.ERROR -> "加载失败，请检查网络后重试"
            Kind.FORBIDDEN -> "暂无权限查看该内容"
            Kind.SUBMITTING -> "提交中…"
            Kind.SUCCESS -> "操作成功"
            Kind.READONLY -> "当前为只读状态"
        }
        titleView.text = text
        when (kind) {
            Kind.EMPTY -> { iconView.text = "○"; iconView.setTextColor(ZsColors.textTertiary); showAction("刷新") }
            Kind.ERROR -> { iconView.text = "!"; iconView.setTextColor(ZsColors.warning); showAction("重新加载") }
            Kind.FORBIDDEN -> { iconView.text = "🔒"; showAction("返回首页") }
            Kind.SUBMITTING -> { iconView.text = "⋯"; iconView.setTextColor(ZsColors.primary) }
            Kind.SUCCESS -> showAction("完成")
            Kind.READONLY -> { iconView.text = "◉"; iconView.setTextColor(ZsColors.textTertiary) }
            Kind.LOADING -> titleView.visibility = View.GONE
        }
    }

    private fun showAction(label: String) {
        actionButton.visibility = View.VISIBLE
        actionButton.text = label
    }
}

/** 骨架屏占位条。 */
class ZsSkeletonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    init {
        background = context.zsPill(ZsColors.skeleton)
        minimumHeight = context.zsDp(12f).toInt()
    }
}

/** 进度条：6dp 高 pill，品牌橙填充。 */
class ZsProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ProgressBar(context, attrs, android.R.attr.progressBarStyleHorizontal) {
    init {
        max = 100
        progressTintList = ColorStateList.valueOf(ZsColors.primary)
        progressBackgroundTintList = ColorStateList.valueOf(ZsColors.skeleton)
        minimumHeight = context.zsDp(6f).toInt()
    }
}

/** 头像：圆形浅底 + 姓名首字，可带在线 / 忙碌角标。 */
class ZsAvatarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : TextView(context, attrs) {
    init {
        gravity = Gravity.CENTER
        setTextColor(ZsColors.primary)
        paint.isFakeBoldText = true
        background = context.zsPill(ZsColors.tintBg)
    }

    fun bind(name: String, sizeDp: Float = 44f) {
        text = name.take(1)
        textSize = sizeDp * 0.4f
        layoutParams = layoutParams?.apply {
            width = context.zsDp(sizeDp).toInt()
            height = context.zsDp(sizeDp).toInt()
        } ?: LinearLayout.LayoutParams(context.zsDp(sizeDp).toInt(), context.zsDp(sizeDp).toInt())
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
    }
}