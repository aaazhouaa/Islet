package app.islet.client.core.domain

/** 只重试短暂断网/超时；鉴权、地址过期和解码失败继续交给原换源策略。 */
fun isTransientPlaybackNetworkFailure(code: String): Boolean = code in setOf(
    "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT",
)

fun playbackNetworkRetryDelay(code: String, attempted: Int): Long? =
    if (isTransientPlaybackNetworkFailure(code)) when (attempted) {
        0 -> 1_000L
        1 -> 3_000L
        else -> null
    } else null

/**
 * 解码/解析失败后先原地重建一次播放源，再交给换源策略。
 *
 * 相关推荐跳转时新旧两个播放器会短暂并存，返回旧页时旧页恢复视频轨也比新页销毁早一步，
 * 这些瞬间可能一时分配不到硬件解码器；等旧页让出解码器后重新起播即可恢复，重试一次足够，
 * 不必把用户推向换画质；持续失败的真不支持格式重试一次后仍走原失败路径。
 */
fun playbackDecodeRetryDelay(code: String, httpStatus: Int?, attempted: Int): Long? {
    if (attempted > 0) return null
    return when (classifyPlaybackFailure(code, httpStatus)) {
        PlaybackFailureKind.Decoding, PlaybackFailureKind.Parsing -> 600L
        else -> null
    }
}

/**
 * 播放地址已过期（服务端签名约 120 分钟失效）：CDN 对越权的字节请求返回 403/410。
 * 命中后应重新拉取播放地址在原进度续播，而不是切到同样已过期的备用地址。
 *
 * ExoPlayer 的 PlaybackException.message 对源错误固定是 "Source error"，HTTP 状态码
 * 只存在于 cause 的 InvalidResponseCodeException 里，因此必须显式取 httpStatus 判断。
 */
fun isPlaybackSourceExpiredFailure(code: String, httpStatus: Int?): Boolean =
    code == "ERROR_CODE_IO_BAD_HTTP_STATUS" && (httpStatus == 403 || httpStatus == 410)
