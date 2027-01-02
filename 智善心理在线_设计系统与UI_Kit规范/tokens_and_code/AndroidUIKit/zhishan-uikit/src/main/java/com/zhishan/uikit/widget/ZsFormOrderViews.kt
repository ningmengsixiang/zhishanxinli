@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.util.AttributeSet

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsPill
import com.zhishan.uikit.theme.zsRoundRect

private fun Context.label2(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); includeFontPadding = false
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

/** 订单卡片：订单号 + 状态标签 + 标题 + 时间金额 + 操作按钮。 */
class ZsOrderCardView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val header = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val noView = context.label2("", 12f, ZsColors.textTertiary)
    private val statusView = ZsTagView(context)
    private val titleView = context.label2("", ZsDimens.FontH3, ZsColors.textPrimary, true)
    private val detailView = context.label2("", ZsDimens.FontSub, ZsColors.textSecondary)
    val secondaryButton = ZsButton(context).apply { style = ZsButton.Style.OUTLINE; text = "取消订单" }
    val primaryButton = ZsButton(context).apply { style = ZsButton.Style.PRIMARY; text = "去支付" }

    init {
        orientation = VERTICAL
        background = context.zsRoundRect(Color.WHITE, context.zsDp(ZsDimens.RadiusMd))
        elevation = context.zsDp(2f)
        setPadding(context.zsDp(12f).toInt(), context.zsDp(12f).toInt(), context.zsDp(12f).toInt(), context.zsDp(12f).toInt())
        header.addView(noView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        header.addView(statusView)
        addView(header)
        addView(titleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(8f).toInt() })
        addView(detailView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(4f).toInt() })
        val actions = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.END }
        actions.addView(secondaryButton, LayoutParams(context.zsDp(92f).toInt(), context.zsDp(ZsDimens.ControlSm).toInt()).apply { rightMargin = context.zsDp(8f).toInt() })
        actions.addView(primaryButton, LayoutParams(context.zsDp(92f).toInt(), context.zsDp(ZsDimens.ControlSm).toInt()))
        addView(actions, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(10f).toInt() })
    }

    fun bind(orderNo: String, status: String, statusType: ZsTagView.TagType, title: String, detail: String) {
        noView.text = "订单号 $orderNo"
        statusView.text = status
        statusView.tagType = statusType
        titleView.text = title
        detailView.text = detail
    }
}

/** 输入框 / 表单字段：44dp 高，聚焦橙描边，错误红字。 */
class ZsInputView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val box = LinearLayout(context)
    val input = EditText(context)
    private val errorView = context.label2("", ZsDimens.FontSub, ZsColors.priceRed)
    private val labelView = context.label2("", ZsDimens.FontBody, ZsColors.textBody)
    var onTextChange: ((String) -> Unit)? = null

    init {
        orientation = VERTICAL
        labelView.visibility = View.GONE
        addView(labelView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = context.zsDp(6f).toInt() })
        box.orientation = HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.background = context.zsRoundRect(ZsColors.inputBg, context.zsDp(ZsDimens.RadiusSm))
        box.setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(12f).toInt(), 0)
        input.background = null
        input.textSize = ZsDimens.FontBody
        input.setTextColor(ZsColors.textPrimary)
        input.setHintTextColor(ZsColors.textTertiary)
        input.includeFontPadding = false
        box.addView(input, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        addView(box, LayoutParams(LayoutParams.MATCH_PARENT, context.zsDp(44f).toInt()))
        errorView.visibility = View.GONE
        addView(errorView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.zsDp(4f).toInt() })
        input.setOnFocusChangeListener { _, hasFocus ->
            box.background = context.zsRoundRect(ZsColors.inputBg, context.zsDp(ZsDimens.RadiusSm), if (hasFocus) context.zsDp(1f).toInt() else 0, ZsColors.tintBorder)
        }
    }

    fun bind(label: String, placeholder: String, required: Boolean = false, inputType: Int = InputType.TYPE_CLASS_TEXT) {
        labelView.visibility = View.VISIBLE
        labelView.text = if (required) "$label *" else label
        input.hint = placeholder
        input.inputType = inputType
    }

    fun setError(message: String?) {
        errorView.visibility = if (message.isNullOrEmpty()) View.GONE else View.VISIBLE
        errorView.text = message
        input.contentDescription = message ?: input.text
    }
}

/** 开关行（咨询师工作状态），品牌绿开关。 */
class ZsSwitchRow @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val titleView = context.label2("", ZsDimens.FontBody, ZsColors.textPrimary, true)
    private val subtitleView = context.label2("", ZsDimens.FontSub, ZsColors.textTertiary)
    val toggle = Switch(context)
    var onToggle: ((Boolean) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.zsDp(48f).toInt()
        val texts = LinearLayout(context).apply { orientation = VERTICAL }
        texts.addView(titleView)
        texts.addView(subtitleView)
        addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        toggle.thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        toggle.trackTintList = android.content.res.ColorStateList.valueOf(ZsColors.workOnline)
        toggle.setOnCheckedChangeListener { _, checked -> onToggle?.invoke(checked) }
        addView(toggle)
    }

    fun bind(title: String, subtitle: String? = null, isOn: Boolean = false) {
        titleView.text = title
        subtitleView.text = subtitle ?: ""
        subtitleView.visibility = if (subtitle.isNullOrEmpty()) View.GONE else View.VISIBLE
        toggle.isChecked = isOn
    }
}

/** 分段 Tabs。 */
class ZsSegmentedTabs @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    var onSelect: ((Int) -> Unit)? = null
    private val buttons = mutableListOf<TextView>()
    var selectedIndex: Int = 0
        set(value) { field = value; applyStyle() }

    init {
        orientation = HORIZONTAL
        weightSum = 1f
    }

    fun bind(items: List<String>, initial: Int = 0) {
        removeAllViews(); buttons.clear()
        weightSum = items.size.toFloat()
        items.forEachIndexed { index, title ->
            val button = context.label2(title, ZsDimens.FontBody, ZsColors.textBody, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener {
                    selectedIndex = index
                    onSelect?.invoke(index)
                }
            }
            addView(button, LayoutParams(0, context.zsDp(36f).toInt(), 1f).apply {
                leftMargin = if (index == 0) 0 else context.zsDp(4f).toInt()
                rightMargin = if (index == items.lastIndex) 0 else context.zsDp(4f).toInt()
            })
            buttons.add(button)
        }
        selectedIndex = initial
        applyStyle()
    }

    private fun applyStyle() {
        buttons.forEachIndexed { index, button ->
            val selected = index == selectedIndex
            button.background = context.zsPill(if (selected) ZsColors.primary else 0xFFF7F7F7.toInt())
            button.setTextColor(if (selected) Color.WHITE else ZsColors.textBody)
            button.isSelected = selected
        }
    }
}

/** 聊天气泡：己方品牌橙白字，对方白底黑字，最大宽 72%。 */
class ZsChatBubbleView @JvmOverloads constructor(
    context: Context,
    attrs: android.util.AttributeSet? = null
) : LinearLayout(context, attrs) {
    private val bubble = context.label2("", ZsDimens.FontBody, ZsColors.textPrimary).apply {
        maxLines = 8
        setPadding(context.zsDp(12f).toInt(), context.zsDp(8f).toInt(), context.zsDp(12f).toInt(), context.zsDp(8f).toInt())
    }

    init {
        orientation = HORIZONTAL
        addView(bubble)
    }

    fun bind(text: String, isMine: Boolean) {
        bubble.text = text
        bubble.setBackgroundColor(if (isMine) ZsColors.primary else Color.WHITE)
        bubble.setTextColor(if (isMine) Color.WHITE else ZsColors.textPrimary)
        gravity = if (isMine) Gravity.END else Gravity.START
    }
}