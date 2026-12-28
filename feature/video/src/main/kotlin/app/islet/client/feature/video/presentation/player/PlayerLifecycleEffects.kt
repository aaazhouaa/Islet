package app.islet.client.feature.video.presentation

import android.app.Activity
import app.islet.client.core.application.PlaybackPhase
import app.islet.client.core.domain.playbackIntentIsPlaying
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

@Composable
fun BindPlayerLifecycle(
    playback: VideoPlaybackPlatform,
    page: PlayerPageHost,
    backgroundPlay: () -> Boolean,
    continueAfterVideoExit: () -> Boolean,
) {
    val activity = LocalContext.current as? Activity
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val latestBackgroundPlay by rememberUpdatedState(backgroundPlay)
    val latestContinueAfterExit by rememberUpdatedState(continueAfterVideoExit)
    // 页面不可见时挂起解码：player.stop() 才会 reset 渲染器并 releaseCodec，真正释放硬件解码器。
    val decodingSuspended = remember { mutableStateOf(false) }
    val suspendDecoding: () -> Unit = suspend@{
        if (decodingSuspended.value) return@suspend
        decodingSuspended.value = true
        playback.suspendDecoding()
    }
    val resumeDecoding: () -> Unit = resume@{
        if (!decodingSuspended.value) return@resume
        decodingSuspended.value = false
        playback.resumeDecoding()
    }
    DisposableEffect(playback, page) {
        val pauseHook: (Boolean) -> Unit = { allowResume ->
            // 相关推荐/个人主页跳转前会同步 pauseAll；记住原本正在播，
            // 回到旧页面时再恢复，而不是停在暂停态。
            // 播完时 playWhenReady 仍是 true，但那并不算“在播”，不能登记续播，否则回来会莫名重播。
            val tick = playback.refresh()
            val wasPlaying = playbackIntentIsPlaying(tick.ended, tick.playWhenReady) &&
                tick.phase != PlaybackPhase.Idle
            if (allowResume && wasPlaying) {
                page.setPendingResume {
                    if (!playback.refresh().ended) playback.play()
                }
            } else if (!allowResume) {
                page.setPendingResume(null)
            }
            // 多级推荐跳转时上层页面的 pauseAll 也会打到已挂起的旧页：它已不算在播，
            // 但不能清掉它登记的续播，否则链式返回时更早的页面不会自动续播。
            playback.pause()
            suspendDecoding()
        }
        page.registerPause(activity, pauseHook)
        onDispose {
            page.unregisterPause(pauseHook)
            page.setPendingResume(null)
        }
    }
    // 关闭「后台播放」后，App 退到后台立即暂停；回到前台只恢复自动暂停的那次。
    DisposableEffect(lifecycleOwner, playback) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            handlePlayerLifecycleEvent(
                event, playback, page, activity,
                latestBackgroundPlay, latestContinueAfterExit,
                suspendDecoding, resumeDecoding,
            )
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private fun handlePlayerLifecycleEvent(
    event: androidx.lifecycle.Lifecycle.Event,
    playback: VideoPlaybackPlatform,
    page: PlayerPageHost,
    activity: Activity?,
    backgroundPlay: () -> Boolean,
    continueAfterVideoExit: () -> Boolean,
    suspendDecoding: () -> Unit,
    resumeDecoding: () -> Unit,
) {
    when (event) {
        androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
            val tick = playback.refresh()
            if (playbackIntentIsPlaying(tick.ended, tick.playWhenReady)) {
                page.setPendingResume {
                    val current = playback.refresh()
                    if (!current.ended) playback.play()
                }
            }
            // 已经处于暂停（如进主页前手动 pauseAll 登记过续播）时，不要清空已有的 pendingResume；
            // 否则返回页面时续播意图被抹掉，视频不会自动继续播放。
        }
        androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
            val tick = playback.refresh()
            val leavingPage = activity?.isFinishing == true
            val inPip = activity?.isInPictureInPictureMode == true
            val keepBackground = backgroundPlay() || (leavingPage && continueAfterVideoExit())
            if (!keepBackground && !inPip) {
                if (playbackIntentIsPlaying(tick.ended, tick.playWhenReady)) {
                    page.setPendingResume {
                        val current = playback.refresh()
                        if (!current.ended) playback.play()
                    }
                }
                playback.pause()
            } else {
                if (playbackIntentIsPlaying(tick.ended, tick.playWhenReady)) {
                    page.setPendingResume {
                        val current = playback.refresh()
                        if (!current.ended && current.playWhenReady) playback.play()
                    }
                }
            }
            // 后台播放还在出声时不能停播放器；其余不可见情形都把解码器让出来。
            if (!inPip && !keepBackground) suspendDecoding()
        }
        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
            resumeDecoding()
            page.resumeIfPending()
        }
        else -> Unit
    }
}
