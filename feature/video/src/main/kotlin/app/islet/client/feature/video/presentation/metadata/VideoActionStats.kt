package app.islet.client.feature.video.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.getValue

@Composable
internal fun ActionStat(
    modifier: Modifier = Modifier,
    label: String,
    value: Long,
    kind: ActionKind,
    iconRes: Int, accentColor: Color,
    active: Boolean = false,
    /** 传入即在这项图标上显示三连蓄力进度；传 null 的项不参与三连。 */
    charge: TripleChargeStateHolder? = null,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val state = remember { VideoActionPressStateHolder() }
    VideoActionPressDecay(state, kind)
    val colorTarget = if (active || state.isPressing || state.press > 0.01f) accentColor else colors.onBackgroundVariant
    // 深色模式下选中/按压态降为 69% 不透明度，浅色保持原样。
    val darkTheme = colors.background.luminance() < 0.5f
    val effectiveTarget = if (darkTheme && (active || state.isPressing || state.press > 0.01f)) {
        colorTarget.copy(alpha = colorTarget.alpha * 0.69f)
    } else colorTarget
    val animatedTint by androidx.compose.animation.animateColorAsState(
        targetValue = effectiveTarget,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 240,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
        label = "action-tint",
    )
    if (onLongPress != null && charge != null) {
        VideoActionTripleCharge(state, charge, onLongPress)
    }
    VideoActionVisual(modifier, label, value, iconRes, onClick, state, animatedTint, accentColor, charge)
}

internal enum class ActionKind { ThumbUp, ThumbDown, Coin, Star, Download, WatchLater, Share }
