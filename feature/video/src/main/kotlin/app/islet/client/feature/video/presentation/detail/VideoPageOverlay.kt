package app.islet.client.feature.video.presentation


import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.interaction.blockTouches
import com.aritxonly.teak.common.chrome.rememberManualProgress
import top.yukonga.miuix.kmp.blur.layerBackdrop

@Composable
fun androidx.compose.foundation.layout.BoxScope.VideoPageOverlay(
    layout: VideoActivityLayout, ui: VideoActivityPageStateHolder,
    pager: androidx.compose.foundation.pager.PagerState, host: VideoPageOverlayHost, slots: VideoPageOverlaySlots,
) {
    if (layout.pictureInPicture) return
    val page = host
    LaunchedEffect(layout.fullscreen) {
        if (layout.fullscreen) {
            page.dismissReply++
            ui.danmakuInputOpen.value = false
        }
    }
    if (layout.overlayAlpha > 0.01f) {
        slots.tabs(this)
        // 楼中楼画在回复条之下：主评论区输入框要始终浮在展开页上面，展开后也不能消失。
        // 展开时单独录一份楼中楼底片给输入框：否则玻璃仍然采样被盖住的主评论区，
        // 看起来就是「楼中楼开了，输入框还是糊着后面的列表」。
        val threadVisible = host.commentThreadVisible
        val threadBackdrop = top.yukonga.miuix.kmp.blur.rememberLayerBackdrop { drawContent() }
        // 结构固定包一层 Box，只切 layerBackdrop：展开那一帧若换分支（if/else），
        // 整个楼中楼子树会被销毁重建（形变 View、列表都要重来，展开动画也重播），点开明显卡一下。
        Box(Modifier.then(if (threadVisible) Modifier.fillMaxSize().layerBackdrop(threadBackdrop) else Modifier)) {
            slots.thread(this)
        }
        androidx.compose.runtime.CompositionLocalProvider(
            com.aritxonly.teak.common.material.LocalTeakBackdrop provides
                if (threadVisible) threadBackdrop else com.aritxonly.teak.common.material.LocalTeakBackdrop.current,
        ) {
            VideoActivityReplyLayer(layout, pager, host, slots)
            VideoActivityInputLayer(layout, ui, host, slots)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.VideoActivityReplyLayer(
    layout: VideoActivityLayout, pager: androidx.compose.foundation.pager.PagerState,
    host: VideoPageOverlayHost, slots: VideoPageOverlaySlots,
) {
    val VideoPageBus = host
    val PlayerUiState = host
    val pipMode = layout.pictureInPicture
    val pageFullscreen = layout.fullscreen
    val pageOverlayAlpha = layout.overlayAlpha
    val paneLayout = layout.paneLayout
    val splitPanes = layout.splitPanes
    val statusBarDp = layout.statusBarTop
    val playerTopInset = layout.playerTopInset
    val fs = pageFullscreen
    // 评论输入框跟随评论页一起滑动：组合期只判断“是否离开第一页”，
    // 位移在 graphicsLayer 里读连续进度，滑动时不会逐帧重组整层。
    val commentProgress = remember(pager) {
        derivedStateOf {
            (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
        }
    }
    val commentVisible = remember(commentProgress) {
        derivedStateOf { commentProgress.value > 0.001f }
    }
    val commentSettled = remember(commentProgress) {
        derivedStateOf { commentProgress.value >= 0.99f }
    }
    val density = LocalDensity.current
    val barWidthPx = with(density) {
        (if (splitPanes) paneLayout.detailsWidthDp else paneLayout.widthDp).dp.toPx()
    }
    // 评论回复栏属于详情栏；只有独占全屏才隐藏。
    if (!fs && commentVisible.value) {
        // 编辑中：铺一层全屏点击层，点空白处直接退出（同时杜绝点击穿透到播放器）。
        // 只在评论页真正落位后挂；淡出由 CommentEditorScrim 自己按 IME 进度处理。
        if (commentSettled.value) {
            CommentEditorScrim(VideoPageBus.replyEditing) { VideoPageBus.dismissReply++ }
        }
        // 长按评论弹出的下拉是独立 Dialog 窗口，层级本来就在输入栏之上；
        // 不能再因为菜单打开把人输入栏淡出，否则用户会以为输入框被吞了。
        slots.replyBar(
            Modifier
                .align(if (splitPanes) Alignment.BottomEnd else Alignment.BottomCenter)
                .then(if (splitPanes) Modifier.width(paneLayout.detailsWidthDp.dp) else Modifier)
                .graphicsLayer {
                    // 和评论页同一个水平位移：进度 1 在窗口内，进度 0 刚好移出右侧。
                    translationX = barWidthPx * (1f - commentProgress.value)
                },
        )
    }

}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.VideoActivityInputLayer(
    layout: VideoActivityLayout, ui: VideoActivityPageStateHolder,
    host: VideoPageOverlayHost, slots: VideoPageOverlaySlots,
) {
    val VideoPageBus = host
    val PlayerUiState = host
    val pipMode = layout.pictureInPicture
    val pageFullscreen = layout.fullscreen
    val pageOverlayAlpha = layout.overlayAlpha
    val paneLayout = layout.paneLayout
    val splitPanes = layout.splitPanes
    val statusBarDp = layout.statusBarTop
    val playerTopInset = layout.playerTopInset
    val fs = pageFullscreen
    var danmakuInputOpen by ui.danmakuInputOpen
    // 发弹幕输入：面板与评论编辑面板一样常驻挂载，开关只切展开态，
    // 点击那一下不再首次构建整块面板；遮罩自己按 IME 进度淡出。
    if (!fs) {
        CommentEditorScrim(danmakuInputOpen) { VideoPageBus.danmakuInputClose++ }
        slots.inputBar(
            danmakuInputOpen,
            { danmakuInputOpen = false },
            Modifier
                .align(if (splitPanes) Alignment.BottomStart else Alignment.BottomCenter)
                .then(if (splitPanes) Modifier.width(paneLayout.playerWidthDp.dp) else Modifier),
        )
    }
}
