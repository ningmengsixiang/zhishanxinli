@file:Suppress("unused")

package com.zhishan.uikit.theme

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View

/**
 * 智善心理在线 Android 原生 View Token（design-tokens.json v2.3.0）。
 * 技术栈：Kotlin + Android View 系统（XML / 自定义 View），不使用 Compose。
 */
object ZsColors {
    // 品牌色
    val primary: Int = 0xFFFF883D.toInt()
    val primaryPressed: Int = 0xFFE6732B.toInt()
    val primaryDeep: Int = 0xFFE3782E.toInt()
    val primarySoft: Int = 0xFFEA9460.toInt()
    val gold: Int = 0xFFE3B64A.toInt()
    val tintBg: Int = 0xFFFFF7F1.toInt()
    val tintBorder: Int = 0xFFFAB484.toInt()

    // 背景色
    val gradientStart: Int = 0xFFFFE1CB.toInt()
    val gradientMid: Int = 0xFFFFEFE3.toInt()
    val pageBg: Int = 0xFFFFFFFF.toInt()
    val pageMutedBg: Int = 0xFFFAFAFA.toInt()
    val cardBg: Int = 0xFFFFFFFF.toInt()
    val inputBg: Int = 0xFFF7F7F7.toInt()
    val darkAction: Int = 0xFF2B2B2B.toInt()
    val counselorData: Int = 0xFFF1F6FF.toInt()
    val counselorEarnings: Int = 0xFFFFF8F4.toInt()

    // 文字与边框
    val textPrimary: Int = 0xFF1E1F23.toInt()
    val textBody: Int = 0xFF333333.toInt()
    val textSecondary: Int = 0xFF666666.toInt()
    val textTertiary: Int = 0xFF999999.toInt()
    val divider: Int = 0xFFF0F0F0.toInt()
    val borderCard: Int = 0xFFEEEEEE.toInt()

    // 语义色
    val priceRed: Int = 0xFFFF3444.toInt()
    val success: Int = 0xFF34C759.toInt()
    val info: Int = 0xFF4A90E2.toInt()
    val warning: Int = 0xFFFF9F43.toInt()
    val workOnline: Int = 0xFF55CD79.toInt()

    // 状态色
    val focusRing: Int = 0xFFFF883D.toInt()
    val primaryAccessible: Int = 0xFFBD5514.toInt()
    val hoverBg: Int = 0xFFFFF7F1.toInt()
    val pressedBg: Int = 0xFFFFEFE3.toInt()
    val selectedBg: Int = 0xFFFFF7F1.toInt()
    val disabledBg: Int = 0xFFF0F0F0.toInt()
    val disabledText: Int = 0xFFB3B3B3.toInt()
    val skeleton: Int = 0xFFF0F0F0.toInt()
    val skeletonHighlight: Int = 0xFFF7F7F7.toInt()
    val infoBg: Int = 0xFFEBF4FF.toInt()
    val successBg: Int = 0xFFEAF9EE.toInt()
    val warningBg: Int = 0xFFFFF5E8.toInt()
    val errorBg: Int = 0xFFFFECEE.toInt()
    val overlay: Int = 0x73000000

    // 图表 / 金刚区
    val chart1: Int = 0xFFFF883D.toInt()
    val chart2: Int = 0xFF4A90E2.toInt()
    val chart3: Int = 0xFF34C759.toInt()
    val chart4: Int = 0xFFE3B64A.toInt()
    val chart5: Int = 0xFF9387FF.toInt()
    val chart6: Int = 0xFFFF7DC2.toInt()
    val zsBentoConsultStart: Int = 0xFFFF7DC2.toInt()
    val zsBentoConsultEnd: Int = 0xFFFF92D4.toInt()
    val zsBentoTestStart: Int = 0xFF9387FF.toInt()
    val zsBentoTestEnd: Int = 0xFFB19BFF.toInt()
    val zsBentoHotlineStart: Int = 0xFFFFA647.toInt()
    val zsBentoHotlineEnd: Int = 0xFFFFBC4C.toInt()
    val zsBentoWikiStart: Int = 0xFF5395FF.toInt()
    val zsBentoWikiEnd: Int = 0xFF8DB9FF.toInt()
}

object ZsDimens {
    const val SpaceXs = 4f
    const val SpaceSm = 8f
    const val SpaceMd = 12f
    const val SpaceLg = 16f
    const val SpaceXl = 20f
    const val SpaceXxl = 24f

    const val RadiusXs = 4f
    const val RadiusSm = 8f
    const val RadiusMd = 12f
    const val RadiusLg = 16f
    const val RadiusPill = 9999f

    const val TouchTarget = 44f
    const val ControlSm = 32f
    const val ControlMd = 40f
    const val ControlLg = 46f
    const val NavBar = 44f
    const val TabBar = 50f
    const val PageMargin = 12f
    const val CardGap = 10f

    const val FontDisplay = 26f
    const val FontH1 = 20f
    const val FontH2 = 18f
    const val FontH3 = 16f
    const val FontBody = 14f
    const val FontSub = 12f
    const val FontCaption = 11f
    const val FontPrice = 18f
}

object ZsOpacity {
    const val disabled = 0.45f
    const val pressed = 0.12f
    const val backdrop = 0.45f
}

fun Context.zsDp(value: Float): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics
)

fun Context.zsSp(value: Float): Float = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
)

fun Context.zsRoundRect(color: Int, radiusPx: Float, strokeWidthPx: Int = 0, strokeColor: Int = Color.TRANSPARENT): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color)
        cornerRadius = radiusPx
        if (strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
    }

fun Context.zsPill(color: Int, strokeWidthPx: Int = 0, strokeColor: Int = Color.TRANSPARENT): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color)
        cornerRadius = zsDp(999f)
        if (strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
    }

fun Context.zsGradient(colors: IntArray, radiusPx: Float = zsDp(ZsDimens.RadiusMd), orientation: GradientDrawable.Orientation = GradientDrawable.Orientation.TL_BR): GradientDrawable =
    GradientDrawable(orientation, colors).apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
    }

fun View.zsPadding(left: Float = 0f, top: Float = 0f, right: Float = 0f, bottom: Float = 0f) {
    setPadding(
        context.zsDp(left).toInt(),
        context.zsDp(top).toInt(),
        context.zsDp(right).toInt(),
        context.zsDp(bottom).toInt()
    )
}