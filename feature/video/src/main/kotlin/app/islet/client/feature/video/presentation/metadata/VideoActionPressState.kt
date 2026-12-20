package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal class VideoActionPressStateHolder {
    var isPressing by mutableStateOf(false)
    var press by mutableFloatStateOf(0f)
    var longPressFired by mutableStateOf(false)
    var longPressStarted by mutableStateOf(false)
}

/** 三连蓄力进度（0..1）：点赞 / 投币 / 收藏三个图标同时显示同一个进度。 */
internal class TripleChargeStateHolder {
    var progress by mutableFloatStateOf(0f)
}

@Composable
internal fun VideoActionPressDecay(state: VideoActionPressStateHolder, kind: ActionKind) {
    val pressDecayMs = if (kind == ActionKind.Coin) 230f else 160f
    LaunchedEffect(state.isPressing) {
        if (state.isPressing) {
            state.press = 1f
        } else {
            // 首帧 press 本来就是 0，别把它“回弹”成 1 再落回去
            if (state.press <= 0.01f) return@LaunchedEffect
            val startNanos = System.nanoTime()
            while (true) {
                val t = ((System.nanoTime() - startNanos) / 1_000_000f / pressDecayMs)
                    .coerceIn(0f, 1f)
                state.press = 1f - t
                if (t >= 1f) break
                kotlinx.coroutines.delay(8)
            }
            state.press = 0f
        }
    }
}

/**
 * 长按点赞蓄力三连：先等过点按窗口再开始走进度，走满触发三连；
 * 松手时进度快速回弹，短按仍按普通点赞处理。
 */
@Composable
internal fun VideoActionTripleCharge(
    state: VideoActionPressStateHolder,
    charge: TripleChargeStateHolder,
    onTriple: () -> Unit,
) {
    val triple by rememberUpdatedState(onTriple)
    val haptics = VideoActionHaptics(LocalContext.current, com.aritxonly.teak.common.theme.LocalHapticsEnabled.current)
    LaunchedEffect(state.isPressing) {
        if (!state.isPressing) {
            val from = charge.progress
            if (from <= 0f) return@LaunchedEffect
            val startNanos = System.nanoTime()
            while (true) {
                val t = ((System.nanoTime() - startNanos) / 1_000_000f / TripleReleaseMs)
                    .coerceIn(0f, 1f)
                charge.progress = from * (1f - t)
                if (t >= 1f) break
                delay(8)
            }
            charge.progress = 0f
            return@LaunchedEffect
        }
        // 短按不闪圈：先等过点按窗口，再开始蓄力。
        delay(TripleHoldDelayMs)
        if (!state.isPressing) return@LaunchedEffect
        state.longPressStarted = true
        haptics.pulseVibrate()
        val startNanos = System.nanoTime()
        while (state.isPressing) {
            val elapsed = (System.nanoTime() - startNanos) / 1_000_000f
            val progress = (elapsed / TripleChargeMs).coerceIn(0f, 1f)
            charge.progress = progress
            if (progress >= 1f) {
                state.longPressFired = true
                charge.progress = 0f
                haptics.strongVibrate()
                triple()
                return@LaunchedEffect
            }
            delay(16)
        }
    }
}

private const val TripleHoldDelayMs = 200L
private const val TripleChargeMs = 1000f
private const val TripleReleaseMs = 160f
