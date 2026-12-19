package com.aritxonly.teak.common.material

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 平面表面：取代原自研平面材质。
 *
 * 颜色取原「高级材质关闭」时的最终落色：官方样式是接近不透明的白/深灰，
 * 经典样式沿用主题的 surfaceContainer；边缘只保留原来那条细高光描边。
 */
object TeakSurfaceDefaults {
    val Shape: Shape = Capsule()
    val IconButtonSize: Dp = 44.dp

    @Composable
    fun isDark(): Boolean = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f

    @Composable
    fun containerColor(): Color {
        if (com.aritxonly.teak.common.theme.TeakUiStyle.isClassic) {
            return MiuixTheme.colorScheme.surfaceContainer
        }
        return if (isDark()) Color(0.12f, 0.12f, 0.12f) else Color.White
    }

    fun edgeWidth(isDark: Boolean): Dp = if (isDark) 0.375.dp else 0.75.dp

    fun edgeBrush(isDark: Boolean): Brush {
        val light = Color.White
        val alpha = if (isDark) 0.08f else 0.46f
        return if (isDark) {
            Brush.verticalGradient(
                listOf(
                    light.copy(alpha = alpha),
                    light.copy(alpha = alpha * 0.66f),
                    light.copy(alpha = alpha * 0.42f),
                ),
            )
        } else {
            Brush.verticalGradient(
                0f to light.copy(alpha = alpha),
                0.38f to light.copy(alpha = alpha * 0.90f),
                0.78f to light.copy(alpha = alpha * 0.72f),
                1f to light.copy(alpha = alpha * 0.82f),
            )
        }
    }

    @Composable
    fun flatBackgroundAlpha(): Float = if (isDark()) 0.96f else 0.9f
}

/** 平面控件的轻投影：只影响阴影本身，不改变内容透明度。 */
fun Modifier.teakControlShadow(shape: Shape, elevation: Dp = 6.dp): Modifier = shadow(
    elevation = elevation,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = 0.10f),
    spotColor = Color.Black.copy(alpha = 0.14f),
)

/**
 * 通用平面容器。调用方负责尺寸与内边距，这里只画形状、底色和那条细描边。
 *
 * [alphaProvider] 供顶栏宿主在绘制阶段读取渐显进度，避免每帧重组。
 */
@Composable
fun TeakPanel(
    modifier: Modifier = Modifier,
    shape: Shape = TeakSurfaceDefaults.Shape,
    color: Color? = null,
    alphaProvider: (() -> Float)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = TeakSurfaceDefaults.isDark()
    val resolvedColor = color ?: TeakSurfaceDefaults.containerColor()
    Box(
        modifier = modifier
            .graphicsLayer { if (alphaProvider != null) alpha = alphaProvider().coerceIn(0f, 1f) }
            .clip(shape)
            .background(resolvedColor)
            .border(TeakSurfaceDefaults.edgeWidth(isDark), TeakSurfaceDefaults.edgeBrush(isDark), shape),
        contentAlignment = contentAlignment,
    ) {
        content()
    }
}

/** 圆形图标按钮：官方样式有平面圆底，经典样式只保留可点击图标。 */
@Composable
fun TeakIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = TeakSurfaceDefaults.IconButtonSize,
    alphaProvider: (() -> Float)? = null,
    content: @Composable () -> Unit,
) {
    if (com.aritxonly.teak.common.theme.TeakUiStyle.isClassic) {
        Box(
            modifier = modifier
                .size(size)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    TeakPanel(
        modifier = modifier
            .size(size)
            .miuixControlFeedback(enabled = enabled, shape = TeakSurfaceDefaults.Shape),
        shape = TeakSurfaceDefaults.Shape,
        alphaProvider = alphaProvider,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * 带文字的主按钮。布局、可访问性与按压反馈仍交给 Miuix Button，
 * 这里只提供平面底板与颜色。
 */
@Composable
fun TeakPanelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = false,
    capsule: Boolean = false,
    cornerRadius: Dp = 20.dp,
    minHeight: Dp = 48.dp,
    insideMargin: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    colors: ButtonColors? = null,
    textStyle: TextStyle = MiuixTheme.textStyles.button,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = if (capsule) RoundedCornerShape(50) else RoundedCornerShape(cornerRadius)
    val resolvedColors = colors ?: if (prominent) ButtonDefaults.buttonColorsPrimary()
        else ButtonDefaults.buttonColors(contentColor = MiuixTheme.colorScheme.onSurface)
    val contentColor = if (enabled) resolvedColors.contentColor else resolvedColors.disabledContentColor
    val surfaceColor = when {
        !enabled -> resolvedColors.disabledColor
        prominent -> resolvedColors.color
        else -> MiuixTheme.colorScheme.surfaceContainerHigh
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceColor)
            .miuixControlFeedback(enabled = enabled, shape = shape),
        propagateMinConstraints = true,
    ) {
        MiuixButton(
            onClick = onClick,
            enabled = enabled,
            cornerRadius = if (capsule) minHeight / 2 else cornerRadius,
            minWidth = 0.dp,
            minHeight = minHeight,
            insideMargin = insideMargin,
            colors = ButtonDefaults.buttonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                contentColor = contentColor,
                disabledContentColor = contentColor,
            ),
            indication = null,
        ) {
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides contentColor) {
                ProvideTextStyle(textStyle) { content() }
            }
        }
    }
}
