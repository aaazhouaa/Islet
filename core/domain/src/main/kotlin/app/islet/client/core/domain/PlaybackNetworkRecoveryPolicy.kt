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
 * 播放地址已过期（服务端签名约 120 分钟失效）：CDN 对越权的字节请求返回 403/410。
 * 命中后应重新拉取播放地址在原进度续播，而不是切到同样已过期的备用地址。
 */
fun isPlaybackSourceExpiredFailure(code: String, message: String?): Boolean {
    if (code != "ERROR_CODE_IO_BAD_HTTP_STATUS") return false
    val text = message ?: return false
    return text.contains("403") || text.contains("410") || text.contains("Forbidden", ignoreCase = true)
}
