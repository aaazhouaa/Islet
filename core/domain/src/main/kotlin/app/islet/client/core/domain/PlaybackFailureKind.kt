package app.islet.client.core.domain

/** 播放失败的类别：用于向用户说明原因，并让提示口径与恢复策略保持一致。 */
enum class PlaybackFailureKind {
    ExpiredSource, Network, HttpStatus, Decoding, Parsing, SourceMissing, Io, Unknown,
}

/**
 * 把播放器错误码归成可解释的类别。
 * 403/410 与短暂断网的判定直接复用恢复策略，避免提示与自动重取/重试走两套口径。
 */
fun classifyPlaybackFailure(code: String, httpStatus: Int?): PlaybackFailureKind = when {
    isPlaybackSourceExpiredFailure(code, httpStatus) -> PlaybackFailureKind.ExpiredSource
    isTransientPlaybackNetworkFailure(code) -> PlaybackFailureKind.Network
    code == "ERROR_CODE_IO_BAD_HTTP_STATUS" -> PlaybackFailureKind.HttpStatus
    code.startsWith("ERROR_CODE_DECODING") -> PlaybackFailureKind.Decoding
    code.startsWith("ERROR_CODE_PARSING") -> PlaybackFailureKind.Parsing
    code == "ERROR_CODE_IO_FILE_NOT_FOUND" -> PlaybackFailureKind.SourceMissing
    code.startsWith("ERROR_CODE_IO") -> PlaybackFailureKind.Io
    else -> PlaybackFailureKind.Unknown
}
