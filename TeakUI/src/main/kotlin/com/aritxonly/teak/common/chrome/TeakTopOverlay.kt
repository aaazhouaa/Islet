package com.aritxonly.teak.common.chrome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakIconButton

/** 顶部按钮共享的“是否已露出平面底”状态。 */
internal val LocalTeakTopOverlayRevealed = compositionLocalOf { true }

/**
 * 页面顶部 overlay 的统一布局。
 *
 * 左边默认是返回键，也可以放别的引导内容；右边放操作按钮；中间可放标题/筛选。
 * 所有内容都在页面内容之外，按钮直接画平面底，不采样页面背景。
 */
@Composable
fun TeakTopOverlay(
    revealed: Boolean,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    light: Boolean = false,
    /** 覆盖返回键箭头颜色；null 时沿用原来的主题色。 */
    glyphColor: Color? = null,
    leading: @Composable RowScope.() -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
    center: @Composable BoxScope.() -> Unit = {},
) {
    CompositionLocalProvider(LocalTeakTopOverlayRevealed provides revealed) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                // 紧凑竖屏的返回键按 Miuix 用 44dp，容器高度同步加 4dp，避免 44×40 的椭圆。
                .height(
                    if (isCompactPortraitTopBar()) {
                        TeakChromeDefaults.TopOverlayHeight + 4.dp
                    } else {
                        TeakChromeDefaults.TopOverlayHeight
                    },
                )
                .padding(
                    horizontal = TeakChromeDefaults.TopOverlayHorizontalPadding,
                    vertical = TeakChromeDefaults.TopOverlayVerticalPadding,
                ),
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.spacedBy(TeakChromeDefaults.TopOverlayItemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    TeakBackButton(
                        onClick = onBack,
                        revealed = revealed,
                        light = light,
                        glyphColor = glyphColor,
                    )
                }
                leading()
            }
            Box(modifier = Modifier.align(Alignment.Center)) {
                center()
            }
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(TeakChromeDefaults.TopOverlayItemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                trailing()
            }
        }
    }
}

/**
 * 顶部通用圆钮：与返回键同一套 300ms 渐显。
 * 必须放在 [TeakTopOverlay] 的 leading/trailing 里使用。
 */
@Composable
fun TeakTopOverlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val revealed = LocalTeakTopOverlayRevealed.current
    val fallbackReveal = rememberManualProgress(if (revealed) 1f else 0f, 300f)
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

    val buttonSize = if (isCompactPortraitTopBar()) TeakChromeDefaults.CompactBackButtonSize else 40.dp
    Box(modifier = modifier.size(buttonSize)) {
        val classic = com.aritxonly.teak.common.theme.TeakUiStyle.isClassic
        if (classic) {
            // 经典顶栏动作只保留图标，不加圆底。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(interactionSource = null, indication = null, onClick = onClick),
            )
        } else if (revealVisible) {
            TeakIconButton(
                onClick = onClick,
                size = buttonSize,
                alphaProvider = hostedAlpha?.let { state -> { state.value } } ?: { fallbackReveal },
            ) {}
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(interactionSource = null, indication = null, onClick = onClick),
            )
        }
        Box(
            modifier = Modifier.align(Alignment.Center),
            content = content,
        )
    }
}
