package com.zhishan.uikit.theme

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

    val gradientStart: Color = Color(0xFFFFE3CE),
    val gradientMid: Color = Color(0xFFFFEFE4),
    val pageBg: Color = Color(0xFFFFFFFF),
    val pageMutedBg: Color = Color(0xFFFAFAFA),
    val cardBg: Color = Color(0xFFFFFFFF),
    val inputBg: Color = Color(0xFFF7F7F7),
    val darkAction: Color = Color(0xFF2B2B2B),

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
) {
    val warmHeaderBrush: Brush
        get() = Brush.verticalGradient(listOf(gradientStart, gradientMid, pageBg))
}

@Immutable
data class ZsTypography(
    val display: TextStyle = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    val h1: TextStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    val h2: TextStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    val h3: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    val body: TextStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    val sub: TextStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    val caption: TextStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
    val price: TextStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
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

val LocalZsColors = staticCompositionLocalOf { ZsColors() }
val LocalZsTypography = staticCompositionLocalOf { ZsTypography() }

@Composable
fun ZhishanTheme(content: @Composable () -> Unit) {
    val zsColors = ZsColors()
    val zsTypography = ZsTypography()

    val materialScheme = lightColorScheme(
        primary = zsColors.primary,
        onPrimary = Color.White,
        background = zsColors.pageBg,
        surface = zsColors.pageBg,
        onSurface = zsColors.textPrimary
    )

    CompositionLocalProvider(
        LocalZsColors provides zsColors,
        LocalZsTypography provides zsTypography
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}

// bento tokens synced from design-tokens.json
val zsBentoConsultStart = Color(0xFFFF6EB4)
val zsBentoConsultEnd = Color(0xFFFF9AD0)
val zsBentoTestStart = Color(0xFF7C6DFF)
val zsBentoTestEnd = Color(0xFFA79BFF)
val zsBentoHotlineStart = Color(0xFFFFA238)
val zsBentoHotlineEnd = Color(0xFFFFC36B)
val zsBentoWikiStart = Color(0xFF52A6FF)
val zsBentoWikiEnd = Color(0xFF8AC5FF)
