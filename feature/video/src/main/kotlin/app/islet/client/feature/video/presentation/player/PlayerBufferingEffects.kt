package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.islet.client.core.application.PlaybackController
import app.islet.client.core.application.PlaybackPhase
import kotlinx.coroutines.delay

@Composable
fun BindPlayerBuffering(playback: PlaybackController, ui: VideoPlayerUiStateHolder) {
    val state = playback.state.collectAsState()
    val phase = state.value.phase
    val preparedKey = ui.preparedMediaKey.value
    val renderedKey = ui.renderedMediaKey.value
    // 首帧是否已经出来：换视频/分 P 后 key 会先于渲染更新，切清晰度则两个 key 都不变。
    val rendered = preparedKey != null && renderedKey == preparedKey
    val target = when {
        ui.playbackFailed.value -> PlayerLoadState.Failed
        // 还没提交播放源：首帧前的封面由页面组装层负责，不叠加载文字。
        preparedKey == null -> PlayerLoadState.Idle
        phase != PlaybackPhase.Buffering && phase != PlaybackPhase.Idle -> PlayerLoadState.Idle
        // 同一媒体已出过帧再缓冲是「正在缓冲」，首帧未出才是「正在加载」。
        rendered -> PlayerLoadState.Buffering
        else -> PlayerLoadState.Loading
    }
    var shown by ui.loadState
    LaunchedEffect(target) {
        if (target == PlayerLoadState.Loading || target == PlayerLoadState.Buffering) {
            // 保留原来的下限：首帧前多等一会儿，播放中缓冲更快出现。
            shown = PlayerLoadState.Idle
            delay(if (rendered) 1500L else 2000L)
            shown = target
        } else {
            shown = target
        }
    }
}
