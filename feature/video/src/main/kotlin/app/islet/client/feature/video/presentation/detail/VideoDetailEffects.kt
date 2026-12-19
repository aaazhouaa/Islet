package app.islet.client.feature.video.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun BindVideoDetailEffects(
    request: VideoScreenRequest, content: VideoScreenContent,
    holders: VideoScreenStateHolders, actions: VideoDetailViewActions, pager: PagerState,
    load: VideoDetailLoadPorts, ports: VideoDetailEffectPorts, autoRotate: Boolean,
    pictureInPicture: Boolean = false,
) {
    val detail = content.read.detail
    val currentCid = content.selection.cid
    val controllers = holders.controllers
    val ui = holders.ui
    var fullscreen by ui.fullscreen
    BindVideoAuthor(detail, content.loggedIn, holders.metadata, controllers.interaction, ui, holders.description)
    LaunchedEffect(content.interaction) {
        val current = content.interaction
        val d = current.detail ?: return@LaunchedEffect
        controllers.readCache.updateVideo(d.bvid) { cached ->
            cached.copy(
                interaction = cached.interaction.copy(liked = current.liked, coined = current.coined,
                    favorited = current.favorited),
                counts = cached.counts.copy(like = current.likeCount, coin = current.coinCount,
                    favorite = current.favoriteCount),
            )
        }
    }
    BackHandler {
        when {
            fullscreen -> fullscreen = false
            else -> actions.leaveVideo()
        }
    }
    LoadInitialVideo(request.video, request.defaultQuality, request.epId, request.seasonId, request.pugv, controllers, ui, load)
    BindVideoPageMetadata(detail, currentCid, content.loggedIn, holders.metadata, controllers.interaction,
        controllers.detail, ui)
    RegisterVideoDanmakuSender(detail, currentCid, holders.metadata, controllers.detail, ports)
    BindVideoFullscreenState(ui, ports.publishFullscreen, autoRotate, pictureInPicture, ports.restoreFullscreen,
        ports.consumedFullscreenRestore, ports.onFullscreenRestoreConsumed, ports.portraitVideo)
    BindBackgroundVideoMetadata(request.video, detail, currentCid, content.quality, ports)
    ReconcileVideoPager(pager)
}
