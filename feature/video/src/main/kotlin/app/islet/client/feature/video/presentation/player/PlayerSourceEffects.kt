package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import app.islet.client.core.application.PlaybackController
import app.islet.client.core.application.PlaybackSource
import app.islet.client.core.application.PlaybackVideoOutputMode
import app.islet.client.core.application.PlaybackVideoTarget
import app.islet.client.core.application.buildPlaybackDashSource
import app.islet.client.core.domain.isDolbyVisionQuality
import app.islet.client.core.domain.resolvePlaybackSourceUrls
import app.islet.client.core.model.video.Quality
import app.islet.client.feature.video.presentation.VideoPlaybackPlatform
import androidx.compose.ui.platform.LocalContext

@Composable
fun BindPlayerSource(
    playback: VideoPlaybackPlatform,
    media: VideoMediaInput,
    presentation: VideoPlayerPresentation,
    ui: VideoPlayerUiStateHolder, diagnostics: PlayerDiagnostics, autoPlay: () -> Boolean,
    progress: app.islet.client.core.domain.PlaybackProgressRepository, resumePlayback: () -> Boolean,
) {
    val log = diagnostics.log
    val bvid = media.bvid
    val info = media.info
    val quality = media.quality
    val autoQuality = media.autoQuality
    val resumePositionMs = presentation.resumePositionMs
    val usingFallback by ui.usingFallback
    val usingOriginal by ui.usingOriginal
    val forceReprepare by ui.forceReprepare
    val audioOnly by ui.fsAudioOnly
    val speed by ui.speed
    val mediaKey = "$bvid:${presentation.fullscreenInfo.currentCid}"
    // audioOnly 进 key：退出听视频时要按当时的档位重新起播（听视频期间被跳过的档位切换会在这里补上）。
    LaunchedEffect(mediaKey, info, quality, usingFallback, usingOriginal, audioOnly, forceReprepare) {
        val source = resolvePlaybackSourceUrls(quality, info, usingOriginal, usingFallback) ?: run {
            log(
                "PLAYER",
                "no-source bvid=$bvid q=${quality?.id} hasInfo=${info != null} " +
                    "qualities=${info?.qualities?.size ?: 0} " +
                    "usingOriginal=$usingOriginal usingFallback=$usingFallback",
            )
            if (info != null && info.qualities.isEmpty() && info.fallbackUrl.isNullOrBlank()) {
                diagnostics.toast("播放地址为空，已记录日志")
            }
            // 曾经起播过又拿不到可播地址（重拉失败 / 过期后仍无源）：直接进入失败态，等用户重试。
            if (ui.preparedMediaKey.value != null) {
                ui.playbackFailed.value = true
                ui.playbackFailureReason.value = "没有获取到可播放的视频地址"
            }
            return@LaunchedEffect
        }
        val url = source.videoUrl
        val audioUrl = source.audioUrl
        log(
            "PLAYER",
            "source bvid=$bvid q=${quality?.id} auto=$autoQuality " +
                "usingOriginal=$usingOriginal usingFallback=$usingFallback " +
                "video=${describeMediaUrl(url)} audio=${describeMediaUrl(audioUrl)}",
        )
        val previousKey = ui.preparedMediaKey.value
        // 听视频没有画面，只有声音：DASH 的音轨与档位无关，而半屏压 720P、全屏回用户档位会让档位
        // 每一转都变一次。音轨没变就不该重新起播，否则每切一次横竖屏都要黑一下、缓冲一下。
        // 退出听视频要看画面了，这时才按当前档位重新起播。
        val unchanged = !forceReprepare && previousKey == mediaKey && if (audioOnly) {
            ui.preparedAudioUrl.value == audioUrl &&
                (audioUrl != null || ui.preparedVideoUrl.value == url)
        } else {
            ui.preparedVideoUrl.value == url && ui.preparedAudioUrl.value == audioUrl
        }
        if (unchanged) {
            log("PLAYER", "source-keep bvid=$bvid q=${quality?.id} audioOnly=$audioOnly")
            return@LaunchedEffect
        }
        // 重试强制重建一次后清掉标记，后续换档仍可走同地址短路。
        if (forceReprepare) ui.forceReprepare.value = false
        // 具备完整 segment_base 时拼本地 MPD：之后同一视频换档只改轨道选择，
        // 不重建 MediaSource，音频解码器不会被释放（全屏升画质不断音）。
        val dash = if (usingOriginal || usingFallback) null else {
            info?.let { buildPlaybackDashSource(it, quality?.id ?: 0) }
        }
        if (resumePlayback() && previousKey != null && previousKey != mediaKey) {
            val previous = previousKey.split(":")
            val tick = playback.refresh()
            progress.save(previous[0], previous.getOrNull(1)?.toLongOrNull() ?: 0L, tick.positionMs, tick.durationMs)
        }
        val localResume = if (resumePlayback() && previousKey != mediaKey && resumePositionMs <= 0L) {
            progress.resumeFor(bvid, presentation.fullscreenInfo.currentCid)
        } else 0L
        val target = quality?.videoTarget()
        // 记下「这个稿件看到哪一集」：历史/搜索等只有 bvid 的入口靠它回得到这一集。
        // 关掉续播时不写，否则下次开启会跳到很久以前那一集。
        if (resumePlayback()) progress.saveLastCid(bvid, presentation.fullscreenInfo.currentCid)
        ui.preparedMediaKey.value = mediaKey
        ui.preparedVideoUrl.value = url
        ui.preparedAudioUrl.value = audioUrl
        playback.prepare(PlaybackSource(
            videoUrl = url, audioUrl = audioUrl, mediaKey = mediaKey,
            headers = mapOf("Referer" to "https://www.bilibili.com/video/$bvid/"), userAgent = playback.userAgent,
            resumePositionMs = if (resumePositionMs > 0L) resumePositionMs else localResume, autoPlay = autoPlay(), speed = speed,
            // DASH 的音视频是分开的；投屏给电视一个文件地址，优先用能带声音的 durl。
            castUrl = info?.fallbackUrl?.takeIf { it.isNotBlank() },
            dash = dash,
            videoTarget = target,
            // 播放元数据给出的宽高：解码器出第一帧前给画中画定比例用。
            sourceVideoWidth = quality?.width ?: 0,
            sourceVideoHeight = quality?.height ?: 0,
        ))
    }

}

internal fun Quality.videoTarget() = PlaybackVideoTarget(
    qualityId = id,
    mode = when {
        isDolbyVisionQuality(this) -> PlaybackVideoOutputMode.DolbyVision
        id == 125 || codec.contains("hdr", ignoreCase = true) ||
            codec.contains("dovi", ignoreCase = true) -> PlaybackVideoOutputMode.Hdr
        else -> PlaybackVideoOutputMode.Standard
    },
)
