package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.islet.client.core.application.PlaybackController
import app.islet.client.core.application.PlaybackPhase
import app.islet.client.core.application.PlaybackFailure
import app.islet.client.core.domain.PlaybackRecoveryAction
import app.islet.client.core.domain.isPlaybackSourceExpiredFailure
import app.islet.client.core.domain.selectPlaybackRecovery

@Composable
fun BindPlayerObserver(
    playback: PlaybackController,
    media: VideoMediaInput,
    actions: VideoPlayerActions,
    ui: VideoPlayerUiStateHolder, page: PlayerPageHost,
    progress: app.islet.client.core.domain.PlaybackProgressRepository,
    exit: PlayerExitHooks, diagnostics: PlayerDiagnostics,
) {
    val bvid = media.bvid
    val info = media.info
    val quality = media.quality
    val latestBvid by rememberUpdatedState(bvid)
    val onPlayStateChanged = actions.transport.onPlayStateChanged
    val onPlaybackEnded = actions.transport.onPlaybackEnded
    var controlsVisible by ui.controlsVisible
    val latestInfo by rememberUpdatedState(info)
    val latestQuality by rememberUpdatedState(quality)
    // 每个 mediaKey 只允许有限次自动重取，避免新地址也被拒时死循环。
    val expiryAttempts = remember { mutableMapOf<String, Int>() }
    val latestRefreshExpired by rememberUpdatedState(actions.transport.onRefreshSourceExpired)
    DisposableEffect(Unit) {
        // 失败态里的「重试」：清空过期重取计数与降级标记，跳过同地址短路重新拉流。
        ui.retryPlayback.value = {
            expiryAttempts.clear()
            ui.playbackFailed.value = false
            ui.playbackFailureReason.value = null
            ui.usingFallback.value = false
            ui.usingOriginal.value = false
            ui.forceReprepare.value = true
            latestRefreshExpired()
        }
        val listener = object : PlaybackController.Listener {
            override fun onRenderedFirstFrame() {
                ui.renderedMediaKey.value = ui.preparedMediaKey.value
                ui.playbackFailed.value = false
                ui.playbackFailureReason.value = null
                diagnostics.log(
                    "PLAYER",
                    "first-frame bvid=$bvid q=${latestQuality?.id}",
                )
            }

            override fun onPlayingChanged(isPlaying: Boolean) {
                onPlayStateChanged(isPlaying)
            }

            override fun onPhaseChanged(state: PlaybackPhase) {
                if (state == PlaybackPhase.Buffering || state == PlaybackPhase.Ready) {
                    ui.playbackFailed.value = false
                    ui.playbackFailureReason.value = null
                }
                if (state == PlaybackPhase.Buffering || state == PlaybackPhase.Ready) {
                    diagnostics.log(
                        "PLAYER",
                        "state=${if (state == PlaybackPhase.Buffering) "buffering" else "ready"} " +
                            "bvid=$bvid q=${latestQuality?.id}",
                    )
                }
                if (state == PlaybackPhase.Ready) {
                    playback.acknowledgeEnd()
                    onPlaybackEnded(false)
                }
                if (state == PlaybackPhase.Ended) {
                    onPlaybackEnded(true)
                    controlsVisible = true
                    page.controlsVisible = true
                }
            }

            override fun onError(error: PlaybackFailure) {
                val key = ui.preparedMediaKey.value ?: latestBvid
                if (isPlaybackSourceExpiredFailure(error.code, error.httpStatus)) {
                    val attempt = expiryAttempts[key] ?: 0
                    if (attempt < 3) {
                        expiryAttempts[key] = attempt + 1
                        // 复位换源标记：让重新拉到的地址按正常 DASH 路径起播。
                        ui.usingOriginal.value = false
                        ui.usingFallback.value = false
                        diagnostics.log(
                            "PLAYER",
                            "source-expired bvid=$bvid key=$key attempt=$attempt " +
                                "code=${error.code} status=${error.httpStatus} -> refetch",
                        )
                        actions.transport.onRefreshSourceExpired()
                        return
                    }
                }
                if (handlePlayerError(diagnostics.toast, error, latestQuality, latestInfo, ui, diagnostics.log)) {
                    ui.playbackFailed.value = true
                    ui.playbackFailureReason.value = playbackFailureReason(error)
                }
            }
        }
        playback.addListener(listener)
        onDispose {
            ui.retryPlayback.value = null
            if (exit.resumePlayback()) {
                runCatching {
                    val tick = playback.refresh()
                    ui.preparedMediaKey.value?.split(":")?.let { key ->
                        progress.save(key[0], key.getOrNull(1)?.toLongOrNull() ?: 0L, tick.positionMs, tick.durationMs)
                    }
                }
            }
            playback.removeListener(listener)
            val handOff = exit.continueAfterVideoExit() &&
                exit.shouldHandOff() &&
                playback.refresh().phase != PlaybackPhase.Idle
            if (handOff) {
                // 页面正常关闭，但播放器继续活着：系统一镜到底退出动画照常播。
                exit.adopt(playback)
            } else {
                exit.cancelHandOff()
                playback.release()
            }
        }
    }

}

private fun handlePlayerError(
    toast: (String) -> Unit,
    error: PlaybackFailure,
    latestQuality: app.islet.client.core.model.video.Quality?,
    latestInfo: app.islet.client.core.model.video.PlayInfo?,
    ui: VideoPlayerUiStateHolder,
    log: (String, String) -> Unit,
): Boolean {
    var usingOriginal by ui.usingOriginal
    var usingFallback by ui.usingFallback
    log(
        "PLAYER",
        "error code=${error.code} q=${latestQuality?.id} " +
            "usingOriginal=$usingOriginal usingFallback=$usingFallback " +
            "message=${error.message?.take(300)}",
    )
    if (app.islet.client.core.domain.isTransientPlaybackNetworkFailure(error.code)) {
        toast("网络连接中断，请检查网络后重试")
        return true
    }
    return when (selectPlaybackRecovery(latestQuality, latestInfo, usingOriginal, usingFallback)) {
        PlaybackRecoveryAction.RetryOriginal -> {
            usingOriginal = true
            false
        }
        PlaybackRecoveryAction.RetryFallback -> {
            usingFallback = true
            toast("当前清晰度播放失败，已切换到兼容画质")
            false
        }
        PlaybackRecoveryAction.Fail -> {
            toast("播放失败，请尝试切换清晰度")
            true
        }
    }
}
