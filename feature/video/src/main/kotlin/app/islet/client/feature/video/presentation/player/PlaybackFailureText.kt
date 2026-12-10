package app.islet.client.feature.video.presentation

import app.islet.client.core.application.PlaybackFailure
import app.islet.client.core.domain.PlaybackFailureKind
import app.islet.client.core.domain.classifyPlaybackFailure

/** 失败面板上给用户看的一句话原因。 */
internal fun playbackFailureReason(error: PlaybackFailure): String =
    when (classifyPlaybackFailure(error.code, error.httpStatus)) {
        PlaybackFailureKind.ExpiredSource -> "播放地址已过期，重新获取后仍无法播放"
        PlaybackFailureKind.Network -> "网络连接失败，请检查网络"
        PlaybackFailureKind.HttpStatus ->
            error.httpStatus?.let { "视频源返回错误（HTTP $it）" } ?: "视频源请求失败"
        PlaybackFailureKind.Decoding -> "视频解码失败，设备可能不支持该格式"
        PlaybackFailureKind.Parsing -> "视频格式无法解析"
        PlaybackFailureKind.SourceMissing -> "视频地址不存在或已失效"
        PlaybackFailureKind.Io -> "视频地址读取失败"
        PlaybackFailureKind.Unknown -> "播放出现未知错误"
    }
