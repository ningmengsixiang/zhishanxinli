package com.zhishan.uikit.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class ZsColors(
    val primary: Color = Color(0xFFFF883D),
    val primaryPressed: Color = Color(0xFFE6732B),
    val primaryDeep: Color = Color(0xFFE3782E),
    val primarySoft: Color = Color(0xFFEA9460),
    val gold: Color = Color(0xFFE3B64A),
    val tintBg: Color = Color(0xFFFFF7F1),
    val tintBorder: Color = Color(0xFFFAB484),

    val gradientStart: Color = Color(0xFFFFE1CB),
    val gradientMid: Color = Color(0xFFFFEFE3),
    val pageBg: Color = Color(0xFFFFFFFF),
    val pageMutedBg: Color = Color(0xFFFAFAFA),
    val cardBg: Color = Color(0xFFFFFFFF),
    val inputBg: Color = Color(0xFFF7F7F7),
    val darkAction: Color = Color(0xFF2B2B2B),
    val counselorData: Color = Color(0xFFF1F6FF),
    val counselorEarnings: Color = Color(0xFFFFF8F4),

    val textPrimary: Color = Color(0xFF1E1F23),
    val textBody: Color = Color(0xFF333333),
    val textSecondary: Color = Color(0xFF666666),
    val textTertiary: Color = Color(0xFF999999),
    val divider: Color = Color(0xFFF0F0F0),
    val borderCard: Color = Color(0xFFEEEEEE),

    val priceRed: Color = Color(0xFFFF3444),
    val success: Color = Color(0xFF34C759),
    val info: Color = Color(0xFF4A90E2),
    val warning: Color = Color(0xFFFF9F43),
    val workOnline: Color = Color(0xFF55CD79),

    // stateColor
    val focusRing: Color = Color(0xFFFF883D),
    val primaryAccessible: Color = Color(0xFFBD5514),
    val hoverBg: Color = Color(0xFFFFF7F1),
    val pressedBg: Color = Color(0xFFFFEFE3),
    val selectedBg: Color = Color(0xFFFFF7F1),
    val disabledBg: Color = Color(0xFFF0F0F0),
    val disabledText: Color = Color(0xFFB3B3B3),
    val skeleton: Color = Color(0xFFF0F0F0),
    val skeletonHighlight: Color = Color(0xFFF7F7F7),
    val infoBg: Color = Color(0xFFEBF4FF),
    val successBg: Color = Color(0xFFEAF9EE),
    val warningBg: Color = Color(0xFFFFF5E8),
    val errorBg: Color = Color(0xFFFFECEE),
    val chart1: Color = Color(0xFFFF883D),
    val chart2: Color = Color(0xFF4A90E2),
    val chart3: Color = Color(0xFF34C759),
    val chart4: Color = Color(0xFFE3B64A),
    val chart5: Color = Color(0xFF9387FF),
    val chart6: Color = Color(0xFFFF7DC2),
) {
    val warmHeaderBrush: Brush
        get() = Brush.verticalGradient(listOf(gradientStart, gradientMid, pageBg))
}

@Immutable
data class ZsTypography(
    val display: TextStyle = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    val h1: TextStyle = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    val h2: TextStyle = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
    val h3: TextStyle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    val body: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    val sub: TextStyle = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    val caption: TextStyle = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
    val price: TextStyle = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
)

object ZsDimens {
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 20.dp
    val SpaceXxl = 24.dp

    val XsShape = RoundedCornerShape(4.dp)
    val SmallShape = RoundedCornerShape(8.dp)
    val CardShape = RoundedCornerShape(12.dp)
    val LargeCardShape = RoundedCornerShape(16.dp)
    val TagShape = RoundedCornerShape(4.dp)
    val PillShape = RoundedCornerShape(9999.dp)
}

object ZsSizes {
    val touchTarget = 44.dp
    val controlSm = 32.dp
    val controlMd = 40.dp
    val controlLg = 46.dp
    val navBar = 44.dp
    val tabBar = 50.dp
}

object ZsIconSizes {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 32.dp
}

object ZsShadows {
    const val cardY = 2.dp
    const val cardBlur = 12.dp
    const val cardOpacity = 0.04f
    const val floatingY = -2.dp
    const val floatingBlur = 10.dp
    const val floatingOpacity = 0.05f
    const val modalY = 8.dp
    const val modalBlur = 24.dp
    const val modalOpacity = 0.12f
    const val focusSpread = 3.dp
    const val focusOpacity = 0.35f
}

object ZsMotion {
    const val durationFast = 120
    const val durationBase = 200
    const val durationSlow = 300
    val easingStandard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val easingExit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    fun <T> fast() = tween<T>(durationFast, easing = easingStandard)
    fun <T> base() = tween<T>(durationBase, easing = easingStandard)
    fun <T> slow() = tween<T>(durationSlow, easing = easingExit)
}

object ZsOpacity {
    const val disabled = 0.45f
    const val pressed = 0.12f
    const val backdrop = 0.45f
    const val watermark = 0.08f
}

object ZsZIndex {
    const val base = 0f
    const val sticky = 10f
    const val header = 20f
    const val tabbar = 30f
    const val overlay = 100f
    const val modal = 200f
    const val toast = 300f
}

val LocalZsColors = staticCompositionLocalOf { ZsColors() }
val LocalZsTypography = staticCompositionLocalOf { ZsTypography() }

@Composable
fun ZhishanTheme(content: @Composable () -> Unit) {
    val zsColors = ZsColors()
    val zsTypography = ZsTypography()

    // 禁用 Material You 动态取色：品牌色固定由 ZsColors 提供
    val materialScheme = lightColorScheme(
        primary = zsColors.primary,
        onPrimary = Color.White,
        secondary = zsColors.primaryDeep,
        background = zsColors.pageBg,
        surface = zsColors.cardBg,
        onSurface = zsColors.textPrimary,
        onSurfaceVariant = zsColors.textSecondary,
        outline = zsColors.borderCard,
        error = zsColors.priceRed,
    )

    CompositionLocalProvider(
        LocalZsColors provides zsColors,
        LocalZsTypography provides zsTypography,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = MaterialTheme.typography.copy(
                headlineLarge = zsTypography.display,
                headlineMedium = zsTypography.h1,
                headlineSmall = zsTypography.h2,
                titleMedium = zsTypography.h3,
                bodyMedium = zsTypography.body,
                bodySmall = zsTypography.sub,
                labelSmall = zsTypography.caption,
            ),
            content = content,
        )
    }
}

// bento tokens synced from design-tokens.json
val zsBentoConsultStart = Color(0xFFFF7DC2)
val zsBentoConsultEnd = Color(0xFFFF92D4)
val zsBentoTestStart = Color(0xFF9387FF)
val zsBentoTestEnd = Color(0xFFB19BFF)
val zsBentoHotlineStart = Color(0xFFFFA647)
val zsBentoHotlineEnd = Color(0xFFFFBC4C)
val zsBentoWikiStart = Color(0xFF5395FF)
val zsBentoWikiEnd = Color(0xFF8DB9FF)