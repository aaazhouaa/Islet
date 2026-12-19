package app.islet.client.presentation.article

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.islet.client.AppGraph
import app.islet.client.ui.ActivityDiscOptions
import app.islet.client.ui.ActivityPageOptions
import app.islet.client.ui.ActivityPageSlots
import app.islet.client.ui.BackgroundDiscDockLift
import app.islet.client.ui.CommentReplyBar
import app.islet.client.ui.CommentThreadOverlayHost
import app.islet.client.ui.CommentThreadOverlaySlot
import app.islet.client.ui.LocalCommentThreadOverlayHost
import app.islet.client.ui.LocalVideoPageState
import app.islet.client.ui.TeakActivityScaffold
import app.islet.client.feature.video.presentation.CommentEditorScrim
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import com.aritxonly.teak.common.material.teakBackdropRecording
import com.aritxonly.teak.common.theme.LocalTeakContentColors
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 专栏页装配：和动态详情同一套外壳——评论页画在页面里，回复栏与楼中楼
 * 由页面级覆盖层托管，玻璃设置关闭时保持平面底。
 */
@Composable
internal fun ArticleContent(
    cvid: Long,
    commentRoot: Long = 0L,
    commentTarget: Long = 0L,
    onBack: () -> Unit,
) {
    val pageScope = rememberCoroutineScope()
    val pageState = remember { AppGraph.videoPageState(pageScope) }
    val commentThreadOverlayHost = remember { CommentThreadOverlayHost() }
    val controller = remember(cvid) { AppGraph.articleStateHolder(cvid) }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }
    LaunchedEffect(controller) { controller.load() }
    val state by controller.state.collectAsState()

    CompositionLocalProvider(
        LocalVideoPageState provides pageState,
        LocalCommentThreadOverlayHost provides commentThreadOverlayHost,
    ) {
        TeakActivityScaffold(
            settings = AppGraph.settings,
            onBack = onBack,
            options = ActivityPageOptions(title = "专栏"),
            disc = ActivityDiscOptions(
                discLift = BackgroundDiscDockLift,
                discEndPadding = 0.dp,
            ),
            slots = ActivityPageSlots(
                overlay = {
                    val threadVisible = pageState.commentThreadVisible
                    val threadBackdrop = rememberLayerBackdrop { drawContent() }
                    if (threadVisible) {
                        Box(Modifier.fillMaxSize().teakBackdropRecording(threadBackdrop)) {
                            CommentThreadOverlaySlot()
                        }
                    } else {
                        CommentThreadOverlaySlot()
                    }
                    CompositionLocalProvider(
                        LocalTeakBackdrop provides if (threadVisible) threadBackdrop else LocalTeakBackdrop.current,
                    ) {
                        CommentEditorScrim(pageState.replyEditing) {
                            pageState.dismissReply++
                        }
                        CommentReplyBar(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            expandedVideoStyle = true,
                            showSyncToDynamic = false,
                        )
                    }
                },
            ),
        ) {
            Box(Modifier.fillMaxSize().background(LocalTeakContentColors.current.background)) {
                ArticleScreen(
                    cvid = cvid,
                    state = state,
                    controller = controller,
                    commentRoot = commentRoot,
                    commentTarget = commentTarget,
                    onBack = onBack,
                )
            }
        }
    }
}