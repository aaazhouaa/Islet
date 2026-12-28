@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package app.islet.client.playback
import android.content.Context
import app.islet.client.core.application.MediaControlsRegistry
import app.islet.client.core.application.PlaybackController
import app.islet.client.feature.video.presentation.VideoPlaybackPlatform
import app.islet.client.infra.bili.BiliBackend
import app.islet.client.infra.playback.Media3PlaybackController
import app.islet.client.infra.playback.MediaPlaybackSession
import app.islet.client.ui.MediaActionReceiver

/** 只在 app 装配平台实现；传输命令仍落到原来的单个控制器。 */
internal class AndroidVideoPlaybackPlatform(
    private val controller: Media3PlaybackController,
    private val registry: MediaControlsRegistry,
) : VideoPlaybackPlatform, PlaybackController by controller {
    override val userAgent = BiliBackend.UA
    override val videoOutputTarget = controller.videoOutputTarget
    override fun createOutput(context: Context) = Media3VideoOutput(context, controller)
    override fun setVideoEnabled(enabled: Boolean) = controller.setVideoEnabled(enabled)
    override fun suspendDecoding() = controller.suspendDecoding()
    override fun resumeDecoding() = controller.resumeDecoding()
    override fun createMediaSession(
        context: Context, title: String, artist: String, artworkUrl: String?, shareUrl: String,
        onQueueSelected: (Int) -> Unit,
    ) = MediaPlaybackSession(context, registry, MediaActionReceiver::class.java, this,
        title, artist, artworkUrl, shareUrl, onQueueSelected)
}
