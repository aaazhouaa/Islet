package app.islet.client.ui
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import app.islet.client.feature.video.presentation.VideoDetailLayout
import app.islet.client.feature.video.presentation.VideoDetailLayoutSlots
import app.islet.client.feature.video.presentation.VideoDetailViewActions
import app.islet.client.feature.video.presentation.VideoInlineLayout
import app.islet.client.feature.video.presentation.VideoScreenContent
import app.islet.client.feature.video.presentation.VideoScreenEvents
import app.islet.client.feature.video.presentation.VideoScreenPresentation
import app.islet.client.feature.video.presentation.VideoScreenRequest
import app.islet.client.feature.video.presentation.VideoScreenStateHolders
@Composable
internal fun VideoScreenLayout(
    request: VideoScreenRequest, presentation: VideoScreenPresentation,
    events: VideoScreenEvents, pager: PagerState, inlineLayout: VideoInlineLayout,
    holders: VideoScreenStateHolders, content: VideoScreenContent,
    actions: VideoDetailViewActions, scope: CoroutineScope,
) {
    val background = LocalVideoPageState.current.dependencies.background
    VideoDetailLayout(presentation, inlineLayout, holders.ui, content.read.loading,
        VideoDetailLayoutSlots(
            pager = { VideoScreenPager(request, presentation, pager, inlineLayout, holders.ui,
                holders.description, content, actions) },
            player = { viewport -> VideoDetailPlayerWindow(content, presentation, events, inlineLayout,
                viewport, holders.ui, actions, holders.metadata, scope) },
            loading = { modifier, color -> TeakLoading(modifier = modifier, color = color) },
            togglePlayback = background::togglePlayPause, playIcon = TeakIcon.PlayerPlay,
            onBack = { actions.leaveVideo() }, onHome = { actions.openHome() },
        ), onStatusBarOnVideo = events.onStatusBarOnVideo)
}
