package app.islet.client
import app.islet.client.ui.ActivityDiscOptions
import app.islet.client.ui.ActivityPageOptions
import app.islet.client.ui.ActivityPageSlots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.theme.LocalTeakContentColors
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import app.islet.client.core.model.feed.FeedItem
import app.islet.client.feature.video.presentation.CommentEditorScrim
import app.islet.client.ui.CommentReplyBar
import app.islet.client.ui.LocalVideoPageState
import app.islet.client.ui.TeakActivityScaffold
import com.aritxonly.teak.common.material.teakBackdropRecording
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

@Composable
internal fun FeedDetailContent(
    dynamic: FeedItem, onBack: () -> Unit,
    commentRoot: Long = 0L, commentTarget: Long = 0L,
) {
    val pageScope = rememberCoroutineScope()
    val pageState = remember { AppGraph.videoPageState(pageScope) }
    // 楼中楼的页面级覆盖宿主：动态详情的评论页和视频页共用同一套顶层渲染。
    val commentThreadOverlayHost = remember { app.islet.client.ui.CommentThreadOverlayHost() }
    CompositionLocalProvider(
        LocalVideoPageState provides pageState,
        app.islet.client.ui.LocalCommentThreadOverlayHost provides commentThreadOverlayHost,
    ) {
        TeakActivityScaffold(
            settings = AppGraph.settings,
            onBack = onBack,
            options = ActivityPageOptions(
                title = "动态详情",
            ),
            disc = ActivityDiscOptions(
                discLift = app.islet.client.ui.BackgroundDiscDockLift,
                discEndPadding = 0.dp,
            ),
            slots = ActivityPageSlots(
                // 楼中楼先画、回复条后画：展开楼中楼时主评论输入框仍浮在最上层，不会消失。
                // 展开时给输入框单独录一份楼中楼底片，玻璃才会模糊展开的内容而不是被盖住的主评论区。
                overlay = {
                    val threadVisible = pageState.commentThreadVisible
                    val threadBackdrop = rememberLayerBackdrop { drawContent() }
                    if (threadVisible) {
                        Box(Modifier.fillMaxSize().teakBackdropRecording(threadBackdrop)) {
                            app.islet.client.ui.CommentThreadOverlaySlot()
                        }
                    } else {
                        app.islet.client.ui.CommentThreadOverlaySlot()
                    }
                    CompositionLocalProvider(
                        LocalTeakBackdrop provides if (threadVisible) threadBackdrop else LocalTeakBackdrop.current,
                    ) {
                        CommentEditorScrim(pageState.replyEditing) {
                            pageState.dismissReply++
                        }
                        CommentReplyBar(modifier = Modifier.align(Alignment.BottomCenter), expandedVideoStyle = true, showSyncToDynamic = false)
                    }
                },
            ),
        ) {
            // 和视频详情同款平铺底色：评论区、折叠回复的分组灰都基于这份白色，
            // 不然页面会落回外壳的 grouped 灰，折叠回复和背景同色看不见。
            Box(Modifier.fillMaxSize().background(LocalTeakContentColors.current.background)) {
                FeedDetailScreen(
                    dynamic = dynamic, onBack = onBack,
                    commentRoot = commentRoot, commentTarget = commentTarget,
                )
            }
        }
    }
}
