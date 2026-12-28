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
    videoWanted: () -> Boolean,
) {
    val activity = LocalContext.current as? Activity
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val latestVideoWanted by rememberUpdatedState(videoWanted)
    val latestBackgroundPlay by rememberUpdatedState(backgroundPlay)
    val latestContinueAfterExit by rememberUpdatedState(continueAfterVideoExit)
    // 页面不可见时只停用视频轨：MediaCodec 随之释放，后台/被推荐页盖住的播放器不再占硬件解码器。
    val videoYielded = remember { mutableStateOf(false) }
    val releaseVideo: () -> Unit = release@{
        if (videoYielded.value) return@release
        videoYielded.value = true
        playback.setVideoEnabled(false)
    }
    val restoreVideo: () -> Unit = restore@{
        if (!videoYielded.value) return@restore
        videoYielded.value = false
        playback.setVideoEnabled(latestVideoWanted())
    }
    DisposableEffect(playback, page) {
        val pauseHook: (Boolean) -> Unit = { allowResume ->
            // 相关推荐/个人主页跳转前会同步 pauseAll；记住原本正在播，
            // 回到旧页面时再恢复，而不是停在暂停态。
            // 播完时 playWhenReady 仍是 true，但那并不算“在播”，不能登记续播，否则回来会莫名重播。
            val tick = playback.refresh()
            val wasPlaying = playbackIntentIsPlaying(tick.ended, tick.playWhenReady) &&
                tick.phase != PlaybackPhase.Idle
            page.setPendingResume(if (allowResume && wasPlaying) ({
                if (!playback.refresh().ended) playback.play()
            }) else null)
            playback.pause()
            releaseVideo()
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
                releaseVideo, restoreVideo,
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
    releaseVideo: () -> Unit,
    restoreVideo: () -> Unit,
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
            if (!inPip) releaseVideo()
        }
        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
            restoreVideo()
            page.resumeIfPending()
        }
        else -> Unit
    }
}
