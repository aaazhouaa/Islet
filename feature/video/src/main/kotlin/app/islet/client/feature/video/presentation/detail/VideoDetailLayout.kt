package app.islet.client.feature.video.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VideoDetailLayout(
    presentation: VideoScreenPresentation, inlineLayout: VideoInlineLayout,
    pageUi: VideoDetailUiStateHolder, loading: Boolean, slots: VideoDetailLayoutSlots,
    onStatusBarOnVideo: (Boolean) -> Unit = {},
) {
    val fullscreen by pageUi.fullscreen
    val ended by pageUi.ended
    val colors = MiuixTheme.colorScheme
    val pictureInPicture = presentation.pictureInPicture
    val paneLayout = presentation.paneLayout
    val immersiveStatusBar = presentation.immersiveStatusBar
    val statusBarTop = presentation.statusBarTop
    val statusTop = statusBarTop
    val splitPanes = paneLayout.isSplit && !fullscreen && !pictureInPicture
    val playerBlockHeight = inlineLayout.playerBlockHeight
    val expandedPlayerHeight = inlineLayout.expandedPlayerHeight
    val collapsedPlayerHeight = inlineLayout.collapsedPlayerHeight
    val animatedPlayerHeight = inlineLayout.animatedPlayerHeight
    val collapseState = inlineLayout.collapseState
    val viewport = resolveVideoPlayerViewport(VideoViewportInput(
        expandedPlayerHeight, collapsedPlayerHeight, animatedPlayerHeight, statusTop, immersiveStatusBar,
        fullscreen, pictureInPicture, splitPanes,
    ))
    // 状态栏图标明暗看状态栏下面真正铺的什么：播放器展开（收起进度未过半）时
    // 播放器容器连同状态栏区域一起铺满，画面/黑边都是深色，用浅色图标；
    // 上滑收起后遮罩改成页面底色，图标跟页面深浅；分屏同理跟页面。
    val statusBarOnVideo = !splitPanes &&
        (fullscreen || viewport.collapseProgress < 0.5f)
    androidx.compose.runtime.SideEffect { onStatusBarOnVideo(statusBarOnVideo) }
    Box(modifier = Modifier.fillMaxSize()) {
        // 小窗只有画面：pager / loading / 收起工具条都不进树，避免整页测量。
        if (!pictureInPicture) {
            slots.pager(this)

            if (loading) {
                slots.loading(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 120.dp)
                        .size(28.dp),
                    colors.primary,
                )
            }
        }

        // 播放器组用固定 key：进出小窗时前后兄弟节点会增减，没有 key 的话
        // Compose 会把这组当成新节点重建，连带销毁 ExoPlayer / PlayerView——
        // 窗口先按 16:9、出帧后再改比例，展开时新 Surface 未就绪又会先黑一下。
        key("player") { slots.player(this, viewport) }

        if (!pictureInPicture) {
            VideoCollapseOverlay(
                fullscreen = fullscreen,
                collapseProgress = viewport.collapseProgress,
                playerBlockHeight = playerBlockHeight,
                statusTop = statusTop,
                playIcon = slots.playIcon,
                hidesPicture = inlineLayout.hidesPictureOnCollapse,
                ended = ended,
                onRestorePlay = {
                    collapseState.restore()
                    slots.togglePlayback()
                },
                onBack = slots.onBack,
                onHome = slots.onHome,
            )
        }
    }
}
