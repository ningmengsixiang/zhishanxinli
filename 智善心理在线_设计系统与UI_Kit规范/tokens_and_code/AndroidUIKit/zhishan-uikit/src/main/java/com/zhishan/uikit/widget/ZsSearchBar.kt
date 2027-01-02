@file:Suppress("unused")

package com.zhishan.uikit.widget

import android.util.AttributeSet

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.zhishan.uikit.theme.ZsColors
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.zsDp
import com.zhishan.uikit.theme.zsPill

/** 搜索栏：36dp 高 pill；白底 / 浅灰底两种表面。 */
class ZsSearchBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    val input = EditText(context).apply {
        hint = "搜索咨询师、倾诉师、内容"
        textSize = ZsDimens.FontBody
        setTextColor(ZsColors.textPrimary)
        setHintTextColor(ZsColors.textTertiary)
        maxLines = 1
        setSingleLine(true)
        background = null
        inputType = InputType.TYPE_CLASS_TEXT
        setPadding(0, 0, 0, 0)
    }
    private val clear = TextView(context).apply {
        text = "×"; textSize = 20f; setTextColor(ZsColors.textTertiary)
        gravity = Gravity.CENTER
    }
    var onTextChange: ((String) -> Unit)? = null
    var onSearch: ((String) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = context.zsPill(ZsColors.inputBg)
        setPadding(context.zsDp(12f).toInt(), 0, context.zsDp(4f).toInt(), 0)
        minimumHeight = context.zsDp(36f).toInt()
        minimumHeight = context.zsDp(36f).toInt()
        val icon = TextView(context).apply { text = "⌕"; textSize = 18f; setTextColor(ZsColors.textTertiary) }
        addView(icon, LayoutParams(context.zsDp(22f).toInt(), LayoutParams.WRAP_CONTENT))
        addView(input, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(clear, LayoutParams(context.zsDp(40f).toInt(), context.zsDp(36f).toInt()).apply { gravity = Gravity.CENTER_VERTICAL })
        clear.visibility = View.GONE
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                clear.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                onTextChange?.invoke(s?.toString() ?: "")
            }
        })
        clear.setOnClickListener {
            input.setText("")
            onTextChange?.invoke("")
        }
    }

    /** 首页渐变上用白底表面。 */
    fun setOnGradientSurface() {
        background = context.zsPill(0xFFFFFFFF.toInt())
        elevation = context.zsDp(2f)
    }
}