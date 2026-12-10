package app.islet.client.feature.video.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.shapes.Capsule
import kotlinx.coroutines.delay

@Composable
fun BoxScope.PlayerStatusOverlays(
    ui: VideoPlayerUiStateHolder,
    fullscreen: Boolean,
    durationMs: Long,
    playIcon: Int,
    buffering: @Composable (Modifier, String) -> Unit,
    seekThumbnail: @Composable (Long, Modifier) -> Boolean,
) {
    val loadState by ui.loadState
    // 覆盖层按播放阶段分开：首帧未出是「正在加载」，出过帧再卡是「正在缓冲」，
    // 播放器报错则是「播放失败 + 重试」；正常暂停/播放时不显示任何东西。
    when (loadState) {
        PlayerLoadState.Loading -> buffering(Modifier.align(Alignment.Center), "正在加载...")
        PlayerLoadState.Buffering -> buffering(Modifier.align(Alignment.Center), "正在缓冲...")
        PlayerLoadState.Failed -> PlayerPlaybackFailureOverlay(ui)
        PlayerLoadState.Idle -> Unit
    }

    // 播放结束后不再压暗画面、也不再显示「播放完成 / 重新播放」：末帧保持原样，
    // 重播由双击、播放键或媒体键触发（Media3PlaybackController.play() 自带回 0 分支）。
    PlayerBoostOverlay(ui, fullscreen, playIcon)
    PlayerGestureTips(ui, fullscreen, durationMs, seekThumbnail)
}

@Composable
private fun BoxScope.PlayerPlaybackFailureOverlay(ui: VideoPlayerUiStateHolder) {
    val retry by ui.retryPlayback
    val reason by ui.playbackFailureReason
    Column(
        modifier = Modifier
            .align(Alignment.Center)
            .widthIn(max = 280.dp)
            .clip(Capsule())
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "播放失败", color = Color.White, fontSize = 13.sp)
        reason?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = it,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "重试",
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(Capsule())
                .background(Color.White.copy(alpha = 0.18f))
                .clickable(enabled = retry != null) { retry?.invoke() }
                .padding(horizontal = 18.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun BoxScope.PlayerBoostOverlay(ui: VideoPlayerUiStateHolder, fullscreen: Boolean, playIcon: Int) {
    val boosting by ui.boosting
    val boostSpeed by ui.boostSpeed
    if (boosting) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(if (fullscreen) Modifier.statusBarsPadding() else Modifier)
                .padding(top = 12.dp)
                .clip(Capsule())
                .background(Color.Black.copy(alpha = 0.50f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoostTriangles(playIcon)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = String.format(
                        java.util.Locale.US,
                        "%.1f× 倍速播放中",
                        boostSpeed,
                    ),
                    color = Color.White,
                    fontSize = 12.sp,
                )
            }
        }
    }

}

@Composable
private fun BoxScope.PlayerGestureTips(
    ui: VideoPlayerUiStateHolder,
    fullscreen: Boolean,
    durationMs: Long,
    seekThumbnail: @Composable (Long, Modifier) -> Boolean,
) {
    val brightnessTip by ui.brightnessTip
    val volumeTip by ui.volumeTip
    val seekPreviewMs by ui.seekPreviewMs
    val seekCancelArmed by ui.seekCancelArmed
    brightnessTip?.let { value ->
        GestureIconTip(
            brightness = true,
            value = value,
            modifier = Modifier.align(Alignment.Center),
        )
    }
    volumeTip?.let { value ->
        GestureIconTip(
            brightness = false,
            value = value,
            modifier = Modifier.align(Alignment.Center),
        )
    }
    PlayerTapSeekTip(ui)
    if (seekPreviewMs >= 0L) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val width = minOf(
                maxWidth * if (fullscreen) 0.23f else 0.35f,
                maxHeight * 0.68f,
                236.dp,
            )
            val height = width * (9f / 16f)
            // 取不到 clips 缩略图时退回原来的文字胶囊，不挡住手势反馈。
            if (seekThumbnail(seekPreviewMs, Modifier.size(width, height))) {
                Text(
                    text = "${formatPlayTime(seekPreviewMs)} / ${formatPlayTime(durationMs)}",
                    modifier = Modifier.offset(y = height / 2 + 10.dp),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(
                        shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 2f), 4f),
                    ),
                )
                if (seekCancelArmed) {
                    Text(
                        text = "松手取消",
                        modifier = Modifier.offset(y = height / 2 + 30.dp),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 10.5.sp,
                    )
                }
            } else {
                GestureTip(
                    label = "${formatPlayTime(seekPreviewMs)} / ${formatPlayTime(durationMs)}",
                    hint = if (seekCancelArmed) "松手取消" else null,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
    }

}

@Composable
private fun BoxScope.PlayerTapSeekTip(ui: VideoPlayerUiStateHolder) {
    val tip = ui.tapSeekTip.value ?: return
    LaunchedEffect(tip.seq) {
        delay(700)
        if (ui.tapSeekTip.value?.seq == tip.seq) ui.tapSeekTip.value = null
    }
    GestureTip(
        label = when {
            tip.reachedEnd -> "已到片尾"
            tip.reachedStart -> "已到片头"
            tip.forward -> "快进 ${tip.seconds} 秒"
            else -> "快退 ${tip.seconds} 秒"
        },
        modifier = Modifier.align(Alignment.Center),
    )
}
