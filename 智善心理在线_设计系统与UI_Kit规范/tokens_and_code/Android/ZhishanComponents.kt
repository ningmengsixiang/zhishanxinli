package com.zhishan.uikit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.zhishan.uikit.theme.LocalZsColors
import com.zhishan.uikit.theme.LocalZsTypography
import com.zhishan.uikit.theme.ZsDimens
import com.zhishan.uikit.theme.ZsOpacity
import com.zhishan.uikit.theme.ZsSizes

/** 主行动胶囊按钮；accessible=true 时使用 AA 对比度底色。 */
@Composable
fun ZsPrimaryButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    accessible: Boolean = false,
) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    val bg = if (accessible) c.primaryAccessible else c.primary
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(ZsSizes.controlLg).alpha(if (enabled) 1f else ZsOpacity.disabled),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = Color.White),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = ZsDimens.SpaceLg),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(Modifier.width(ZsDimens.SpaceSm))
        }
        Text(text = title, style = t.h3, color = Color.White)
    }
}

/** 次级描边按钮。 */
@Composable
fun ZsOutlineButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(ZsSizes.controlLg).alpha(if (enabled) 1f else ZsOpacity.disabled),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, c.primary),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.primary),
    ) {
        Text(title, style = t.h3.copy(fontWeight = FontWeight.Medium), color = c.primary)
    }
}

enum class ZsTagType { Specialty, Verified, Signature, Success, Warning, Danger, Info }

@Composable
fun ZsTag(text: String, type: ZsTagType = ZsTagType.Specialty) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    val fg: Color
    val bg: Color
    val border: Color
    when (type) {
        ZsTagType.Specialty -> { fg = c.primary; bg = c.pageBg; border = c.tintBorder }
        ZsTagType.Verified -> { fg = c.primary; bg = c.tintBg; border = c.tintBorder }
        ZsTagType.Signature, ZsTagType.Info -> { fg = c.info; bg = c.infoBg; border = c.info }
        ZsTagType.Success -> { fg = c.success; bg = c.successBg; border = c.success }
        ZsTagType.Warning -> { fg = c.warning; bg = c.warningBg; border = c.warning }
        ZsTagType.Danger -> { fg = c.priceRed; bg = c.errorBg; border = c.priceRed }
    }
    val shape = if (type == ZsTagType.Verified) RoundedCornerShape(4.dp) else RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(0.5.dp, border, shape)
            .padding(horizontal = ZsDimens.SpaceSm, vertical = 3.dp),
    ) {
        Text(text, style = t.caption, color = fg)
    }
}

@Composable
fun ZsPriceText(amount: String, suffix: String = "起") {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    Row(verticalAlignment = Alignment.Bottom) {
        Text("¥$amount", style = t.price, color = c.priceRed)
        if (suffix.isNotEmpty()) {
            Spacer(Modifier.width(1.dp))
            Text(suffix, style = t.caption, color = c.priceRed)
        }
    }
}

@Composable
fun ZsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = LocalZsColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = ZsDimens.CardShape,
        colors = CardDefaults.cardColors(containerColor = c.cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Box(Modifier.padding(ZsDimens.SpaceLg)) { content() }
    }
}

enum class ZsStatusKind { Loading, Empty, Error, Forbidden, Readonly }

@Composable
fun ZsStatusView(
    kind: ZsStatusKind,
    modifier: Modifier = Modifier,
    message: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    val title = when (kind) {
        ZsStatusKind.Loading -> "正在加载内容…"
        ZsStatusKind.Empty -> "暂无内容"
        ZsStatusKind.Error -> "加载失败"
        ZsStatusKind.Forbidden -> "暂无权限查看该内容"
        ZsStatusKind.Readonly -> "当前为只读状态"
    }
    Column(
        modifier = modifier.fillMaxWidth().padding(ZsDimens.SpaceXxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZsDimens.SpaceMd),
    ) {
        if (kind == ZsStatusKind.Loading) {
            repeat(3) { index ->
                Box(
                    Modifier
                        .width(if (index == 1) 280.dp else 220.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (index == 2) c.skeletonHighlight else c.skeleton),
                )
            }
        } else {
            Text(title, style = t.h3, color = c.textPrimary)
            if (!message.isNullOrBlank()) Text(message, style = t.body, color = c.textSecondary)
            if (!actionText.isNullOrBlank() && onAction != null) {
                Box(
                    Modifier
                        .height(ZsSizes.touchTarget)
                        .clickable { onAction() }
                        .padding(horizontal = ZsDimens.SpaceMd),
                    contentAlignment = Alignment.Center,
                ) { Text(actionText, style = t.body, color = c.primary) }
            }
        }
    }
}

@Composable
fun ZsTestOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (selected) c.tintBg else c.pageBg)
            .border(1.dp, if (selected) c.tintBorder else c.borderCard, RoundedCornerShape(26.dp))
            .clickable { onClick() }
            .padding(horizontal = ZsDimens.SpaceXl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (selected) c.primary else Color.Transparent)
                .border(1.dp, if (selected) c.primary else c.borderCard, CircleShape),
        )
        Spacer(Modifier.width(ZsDimens.SpaceMd))
        Text(title, style = t.body, color = c.textPrimary)
    }
}

@Composable
fun ZsSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索咨询师、倾诉师、内容",
) {
    val c = LocalZsColors.current
    val t = LocalZsTypography.current
    var text by remember { mutableStateOf(value) }
    BasicTextField(
        value = text,
        onValueChange = {
            text = it
            onValueChange(it)
        },
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.inputBg)
            .padding(horizontal = ZsDimens.SpaceMd),
        singleLine = true,
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⌕", style = t.body, color = c.textTertiary)
                Spacer(Modifier.width(ZsDimens.SpaceSm))
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text(placeholder, style = t.body, color = c.textTertiary)
                    inner()
                }
            }
        },
        textStyle = t.body.copy(color = c.textPrimary),
    )
}