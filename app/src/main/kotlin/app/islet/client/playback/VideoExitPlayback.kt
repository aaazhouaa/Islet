package app.islet.client.playback
import app.islet.client.AppGraph
import app.islet.client.VideoActivity
import app.islet.client.ui.BackgroundPlayback

/**
 * 退出视频页：关掉「退出视频页后继续播放」就暂停并关闭；
 * 开着则先在窗口可见时启动后台保活，再按「播放控件」进画中画或交给唱片。
 */
internal fun VideoActivity.applyVideoExitPlayback(sourceRect: android.graphics.Rect?, pause: () -> Unit) {
    val settings = AppGraph.settings
    if (!settings.continueAfterVideoExit) {
        BackgroundPlayback.cancelHandOff()
        pause()
        finish()
        return
    }
    BackgroundPlayback.startKeepAlive(this)
    if (settings.exitVideoControl == 0) {
        val ok = runCatching {
            enterPictureInPictureMode(
                pictureInPictureParamsFor(AppGraph.backgroundPlayback.playbackSnapshot, sourceRect),
            )
        }.getOrDefault(false)
        if (ok) return
    }
    finish()
}

/**
 * 后台播放开着、且勾了「后台播放默认开启画中画」时，用户离开 App 自动进画中画。
 *
 * 退出视频页（finish）不触发；暂停/播完也不触发，免得小窗里是个停住的画面。
 */
internal fun VideoActivity.tryEnterBackgroundPip(sourceRect: android.graphics.Rect?) {
    val settings = AppGraph.settings
    if (!settings.backgroundPlay || !settings.backgroundPip) return
    if (isFinishing || isInPictureInPictureMode) return
    val session = BackgroundPlayback.state.value
    if (!session.active || !session.playback.playWhenReady) return
    runCatching {
        enterPictureInPictureMode(
            pictureInPictureParamsFor(AppGraph.backgroundPlayback.playbackSnapshot, sourceRect),
        )
    }
}
