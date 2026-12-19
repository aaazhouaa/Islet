package com.aritxonly.teak.common.modal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.aritxonly.teak.common.material.teakControlShadow
import com.aritxonly.teak.common.settings.hostActivity
import com.aritxonly.teak.common.settings.matchSystemBars
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Check
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import androidx.compose.material3.LocalContentColor as MaterialContentColor
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixContentColor
import kotlin.math.roundToInt

object TeakPopupDefaults {
    val MinWidth: Dp = 200.dp
    val MaxWidth: Dp = 288.dp
    val MaxHeight: Dp = 416.dp
    val SafeMargin: Dp = 12.dp
    val ContentPaddingVertical: Dp = 8.dp
    val CornerRadius: Dp = 24.dp
    val ItemMinHeight: Dp = 44.dp
    val ItemPaddingHorizontal: Dp = 20.dp
    val ItemPaddingVertical: Dp = 10.dp
    val ItemPressRadius: Dp = 12.dp
}

/** 触发按钮在窗口中的矩形与圆角，供弹层从锚点位置展开。 */
@Stable
class TeakPopupAnchor {
    var boundsInWindow: Rect? by mutableStateOf(null)
    internal var cornerRadiusPx: Float = 0f
}

@Composable
fun Modifier.teakPopupAnchor(anchor: TeakPopupAnchor, cornerRadius: Dp): Modifier {
    val density = LocalDensity.current
    return onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            anchor.boundsInWindow = coordinates.boundsInWindow()
            anchor.cornerRadiusPx = with(density) { cornerRadius.toPx() }
        }
    }
}

/** 平色菜单行：替换 Miuix 的弹层项。 */
@Composable
fun TeakPopupItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    contentColor: Color = MiuixTheme.colorScheme.onSurfaceContainer,
    summaryColor: Color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
    selectedContentColor: Color = MiuixTheme.colorScheme.primary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(TeakPopupDefaults.ItemPressRadius) }
    val indicationColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val indication = remember(indicationColor) { MiuixIndication(color = indicationColor) }
    val color = when {
        !enabled -> contentColor.copy(alpha = 0.4f)
        selected -> selectedContentColor
        else -> contentColor
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = TeakPopupDefaults.ItemMinHeight)
            .padding(horizontal = 4.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interactionSource,
                indication = indication,
                onClick = onClick,
            )
            .padding(
                horizontal = TeakPopupDefaults.ItemPaddingHorizontal - 4.dp,
                vertical = TeakPopupDefaults.ItemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = MiuixIcons.Basic.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (selected) selectedContentColor else Color.Transparent,
        )
    }
}

/**
 * 平色弹层宿主：从锚点位置展开，退场回落。
 *
 * 保留调用方需要的三件事：锚点坐标、退场完成回调、触发内容副本。
 */
@Composable
fun TeakPopupHost(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchor: Rect?,
    anchorCornerRadiusPx: Float = 0f,
    onExitFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    minWidth: Dp = TeakPopupDefaults.MinWidth,
    maxWidth: Dp = TeakPopupDefaults.MaxWidth,
    maxHeight: Dp = TeakPopupDefaults.MaxHeight,
    anchorContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(false) }
    if (show) mounted = true
    if (!mounted) return
    val progress = remember { Animatable(if (show) 0f else 1f) }
    LaunchedEffect(show) {
        if (show) {
            progress.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            )
        } else {
            progress.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            )
            mounted = false
            onExitFinished()
        }
    }
    if (show) BackHandler { onDismissRequest() }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val view = LocalView.current
        val hostActivity = LocalContext.current.hostActivity()
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setDimAmount(0f)
            dialogWindow?.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT),
            )
            val releaseInput = android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            if (show) dialogWindow?.clearFlags(releaseInput) else dialogWindow?.addFlags(releaseInput)
            matchSystemBars(dialogWindow, hostActivity?.window)
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val rootWidthPx = with(density) { maxWidth.toPx() }
            val rootHeightPx = with(density) { maxHeight.toPx() }
            val marginPx = with(density) { TeakPopupDefaults.SafeMargin.toPx() }
            val gapPx = with(density) { 6.dp.toPx() }
            var origin by remember { mutableStateOf(Offset.Zero) }
            SideEffect {
                val location = IntArray(2).also { view.getLocationOnScreen(it) }
                origin = Offset(location[0].toFloat(), location[1].toFloat())
            }
            Box(
                Modifier.fillMaxSize().onGloballyPositioned {
                    if (origin == Offset.Zero) origin = it.positionInWindow()
                },
            ) {
                val bounds = anchor ?: Rect.Zero
                val localAnchor = Rect(
                    left = bounds.left - origin.x,
                    top = bounds.top - origin.y,
                    right = bounds.right - origin.x,
                    bottom = bounds.bottom - origin.y,
                )
                val p = progress.value.coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = null, indication = null, onClick = onDismissRequest),
                )
                if (anchorContent != null && localAnchor.width > 0f) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(localAnchor.left.roundToInt(), localAnchor.top.roundToInt())
                            }
                            .size(
                                width = with(density) { localAnchor.width.toDp() },
                                height = with(density) { localAnchor.height.toDp() },
                            )
                            .graphicsLayer { alpha = 1f - p },
                        contentAlignment = Alignment.Center,
                    ) { anchorContent() }
                }
                var panelSize by remember { mutableStateOf(IntSize.Zero) }
                val panelWidth = panelSize.width
                val panelHeight = panelSize.height
                val x = if (panelWidth > 0) {
                    localAnchor.left.coerceIn(
                        marginPx,
                        (rootWidthPx - panelWidth - marginPx).coerceAtLeast(marginPx),
                    )
                } else {
                    localAnchor.left
                }
                val below = localAnchor.bottom + gapPx
                val above = localAnchor.top - panelHeight - gapPx
                val y = when {
                    panelHeight <= 0 -> below
                    below + panelHeight <= rootHeightPx - marginPx -> below
                    else -> above.coerceAtLeast(marginPx)
                }
                Box(
                    modifier = modifier
                        .offset { IntOffset(x.roundToInt(), (y + (1f - p) * 8f).roundToInt()) }
                        .widthIn(min = minWidth, max = maxWidth)
                        .heightIn(max = maxHeight)
                        .graphicsLayer {
                            alpha = p
                            scaleX = 0.94f + 0.06f * p
                            scaleY = 0.94f + 0.06f * p
                        }
                        .teakControlShadow(RoundedCornerShape(TeakPopupDefaults.CornerRadius), 10.dp)
                        .clip(RoundedCornerShape(TeakPopupDefaults.CornerRadius))
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                        .onGloballyPositioned { panelSize = it.size },
                ) {
                    CompositionLocalProvider(
                        MaterialContentColor provides MiuixTheme.colorScheme.onSurfaceContainer,
                        MiuixContentColor provides MiuixTheme.colorScheme.onSurfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = TeakPopupDefaults.ContentPaddingVertical),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}