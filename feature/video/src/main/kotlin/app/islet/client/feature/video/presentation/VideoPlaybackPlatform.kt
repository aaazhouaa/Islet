package app.islet.client.feature.video.presentation

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import app.islet.client.core.application.ForegroundMediaSession
import app.islet.client.core.application.PlaybackController
import app.islet.client.core.application.PlaybackVideoTarget
import kotlinx.coroutines.flow.StateFlow

/** 一个播放器组合的原生接缝；展示不读取解码器、Media3 轨道或平台会话实现。 */
interface VideoPlaybackPlatform : PlaybackController {
    val userAgent: String

    val videoOutputTarget: StateFlow<PlaybackVideoTarget?>
    fun createOutput(context: Context): VideoOutput
    fun setVideoEnabled(enabled: Boolean)
    /** 页面不可见时真正释放解码器：停用视频轨只 flush 不 release MediaCodec。 */
    fun suspendDecoding()
    /** 回到页面时按挂起前的位置重新准备播放源（不自动起播，交给续播逻辑）。 */
    fun resumeDecoding()
    fun createMediaSession(
        context: Context, title: String, artist: String, artworkUrl: String?, shareUrl: String,
        onQueueSelected: (Int) -> Unit,
    ): ForegroundMediaSession
}

interface VideoOutput {
    val view: View
    var resizeMode: Int

    /** 只有纹理输出能抓帧；直通表面返回 null，调用方按“没有背景图”处理。 */
    fun captureThirdSize(): Bitmap?

    /** 换输出表面前先解绑，避免旧视图把新表面清掉。 */
    fun release()
}
