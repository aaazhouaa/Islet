package app.islet.client.ui
import androidx.compose.runtime.Composable
import app.islet.client.feature.video.presentation.VideoDetailEffectPorts

@Composable
internal fun videoDetailEffectPorts(): VideoDetailEffectPorts {
    val page = LocalVideoPageState.current
    val background = page.dependencies.background
    return VideoDetailEffectPorts(page, { page.dependencies.sentHistory },
        publishFullscreen = {
            page.playerUi.fullscreen = it
            // 同一个值留给返回时的上一个视频页：在这里全屏/半屏切换过，返回后也保持一致。
            page.dependencies.fullscreenHandoff.last = it
        },
        restoreFullscreen = page.playerUi.fullscreenRestore,
        consumedFullscreenRestore = page.playerUi.consumedFullscreenRestore,
        onFullscreenRestoreConsumed = { page.playerUi.consumedFullscreenRestore = it },
        portraitVideo = page.playerUi.portraitVideo,
        updateBackground = { item, detail, cid, quality ->
            background.updateInfo(video = item, title = item.title, author = item.ownerName, cover = item.cover)
            background.updateSession(video = item, detail = detail, currentCid = cid, qualityId = quality)
        })
}
