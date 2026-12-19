package app.islet.client.ui
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import app.islet.client.feature.video.presentation.VideoActivityLayout
import app.islet.client.feature.video.presentation.VideoActivityPageStateHolder
import app.islet.client.feature.video.presentation.VideoPageOverlay
import app.islet.client.feature.video.presentation.VideoPageOverlaySlots

@Composable
internal fun BoxScope.VideoActivityOverlay(
    layout: VideoActivityLayout, ui: VideoActivityPageStateHolder,
    pager: androidx.compose.foundation.pager.PagerState, scope: kotlinx.coroutines.CoroutineScope,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        com.aritxonly.teak.common.theme.LocalTeakControlEmphasis provides true,
    ) {
    VideoPageOverlay(layout, ui, pager, LocalVideoPageState.current, VideoPageOverlaySlots(
        tabs = { VideoActivityTabs(layout, ui, pager, scope) },
        replyBar = { modifier -> CommentReplyBar(modifier = modifier, expandedVideoStyle = true) },
        thread = { CommentThreadOverlaySlot() },
        inputBar = { visible, onDismiss, modifier ->
            DanmakuInputBar(visible = visible, onDismiss = onDismiss, modifier = modifier)
        },
    ))
    }
}
