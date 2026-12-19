package com.aritxonly.teak.common.chrome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakIconButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 页面级返回键：progress = 0 时只有箭头（无背景），滚出顶部后逐渐露出平面圆底。
 *
 * `revealed` 为 true 时按顶栏滚动进度淡入；[light] = true 用于视频 / 评论页
 * （背后是 SurfaceView，固定白色箭头）。
 */
@Composable
fun TeakBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = if (isCompactPortraitTopBar()) TeakChromeDefaults.CompactBackButtonSize else TeakChromeDefaults.BackButtonSize,
    revealed: Boolean = true,
    light: Boolean = false,
    /** 自定义箭头颜色（个人主页压在头图上时做黑白渐变用）。 */
    glyphColor: Color? = null,
    flatBackgroundAlpha: Float = 0f,
) {
    val glyph = glyphColor ?: if (light) Color.White else teakPageChromeGlyphColor()
    // 固定速率淡入/淡出（300ms），与页面滚动速度无关。
    val fallbackReveal = rememberManualProgress(if (revealed) 1f else 0f, 300f)
    // 顶栏宿主内：alpha 只在绘制阶段读取，避免滚动渐显每帧重组。
    val hostedAlpha = if (LocalProgressiveTopBarMaterialHosted.current) {
        LocalTopBarButtonMaterialProgress.current
    } else {
        null
    }
    val revealVisible = if (hostedAlpha != null) {
        val visible by remember(hostedAlpha) { derivedStateOf { hostedAlpha.value > 0.01f } }
        visible
    } else {
        fallbackReveal > 0.01f
    }

    Box(modifier = modifier.size(size)) {
        val classic = com.aritxonly.teak.common.theme.TeakUiStyle.isClassic
        if (classic) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(interactionSource = null, indication = null, onClick = onClick),
            )
        } else if (revealVisible) {
            TeakIconButton(
                onClick = onClick,
                size = size,
                alphaProvider = hostedAlpha?.let { state -> { state.value } } ?: { fallbackReveal },
            ) {}
        }
        Icon(
            imageVector = MiuixIcons.ChevronBackward,
            contentDescription = "返回",
            tint = glyph,
            modifier = Modifier
                .size(size * 0.552f)
                .align(Alignment.Center),
        )
        // 透明热区：没有背景时也能点。
        if (!revealVisible) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = flatBackgroundAlpha.coerceIn(0f, 1f)),
                        CircleShape,
                    )
                    .clip(CircleShape)
                    .clickable(interactionSource = null, indication = null, onClick = onClick),
            )
        }
    }
}