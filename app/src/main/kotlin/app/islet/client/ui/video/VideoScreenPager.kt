package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import app.islet.client.navigateToVideo
import app.islet.client.navigateToSpace
import app.islet.client.feature.video.presentation.VideoCommentPane
import app.islet.client.feature.video.presentation.VideoDescriptionStateHolder
import app.islet.client.feature.video.presentation.VideoDetailContentPager
import app.islet.client.feature.video.presentation.VideoDetailPagerSlots
import app.islet.client.feature.video.presentation.VideoDetailRenderActions
import app.islet.client.feature.video.presentation.VideoDetailUiStateHolder
import app.islet.client.feature.video.presentation.VideoDetailViewActions
import app.islet.client.feature.video.presentation.VideoInlineLayout
import app.islet.client.feature.video.presentation.VideoMetadataActions
import app.islet.client.feature.video.presentation.VideoMetadataVisuals
import app.islet.client.feature.video.presentation.VideoScreenContent
import app.islet.client.feature.video.presentation.VideoScreenPresentation
import app.islet.client.feature.video.presentation.VideoScreenRequest

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.VideoScreenPager(
    request: VideoScreenRequest, presentation: VideoScreenPresentation,
    pager: androidx.compose.foundation.pager.PagerState, inlineLayout: VideoInlineLayout,
    pageUi: VideoDetailUiStateHolder, description: VideoDescriptionStateHolder,
    content: VideoScreenContent, actions: VideoDetailViewActions,
) {
    val page = LocalVideoPageState.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val renderActions = VideoDetailRenderActions(
        VideoMetadataActions(actions::toggleFollow, actions::toggleLike, actions::toggleDislike,
            actions::giveCoin, actions::toggleFavorite, actions::shareVideo, actions::tripleAction,
            onOpenSpace = {
                page.pauseAll()
                navigateToSpace(context, content.read.detail?.ownerMid ?: content.video.ownerMid)
            },
            // 互动栏的「下载」「稍后再看」：原在播放器「更多」面板里。
            download = actions::download,
            addWatchLater = actions::addWatchLater,
        ),
        onPage = actions::switchPage,
        onRelated = {
            // 半屏推荐也不从全屏起步，但仍是本页直接打开下一个视频页：返回时要跟随它的状态。
            page.dependencies.fullscreenHandoff.openedFrom = page
            page.pauseAll()
            navigateToVideo(context, it, fromVideoPage = true, fullscreen = page.playerUi.fullscreen)
        },
        onToggleSeasonFav = actions::toggleSeasonFav,
    )
    VideoDetailContentPager(request, presentation, pager, inlineLayout, pageUi, description,
        content, renderActions, VideoDetailPagerSlots(
            metadata = {
                val metadata = rememberVideoMetadataAssembly()
                VideoMetadataVisuals(metadata.appearance, metadata.slots)
            },
            tail = rememberVideoDetailTailSlots(), comments = { pane ->
                VideoScreenComments(pane, scrollTop = pager.currentPage == 1)
            },
        ))
}

@Composable
private fun VideoScreenComments(pane: VideoCommentPane, scrollTop: Boolean) {
    val d = pane.detail
    // PGC 评论挂在 epId 上；换集后 bvid/aid/oid 都会变，显式换 key，评论列表、滚动位置、楼中楼全部从新集重建。
    val target = app.islet.client.core.domain.videoCommentTarget(d)
    key(d.bvid, d.aid, target.oid, target.type) {
        CommentScreen(
            request = CommentScreenRequest(aid = d.aid, upMid = if (d.isPgc) 0L else d.ownerMid,
                title = d.title, bvid = d.bvid,
                commentOid = target.oid, commentType = target.type,
                focusRootRpid = pane.root, focusTargetRpid = pane.target),
            onBack = {},
            showCommentCount = false,
            layout = CommentScreenLayout(bare = true, flatList = true, topInset = pane.topInset,
                trackBackProgress = pane.trackBackProgress, threadPlayerBottom = pane.threadPlayerBottom,
                threadPaneWidth = pane.threadPaneWidth, playerFullscreen = pane.fullscreen,
                scrollTop = scrollTop, compactHeaderSpacing = pane.compactHeaderSpacing,
                listState = pane.listState),
        )
    }
}
