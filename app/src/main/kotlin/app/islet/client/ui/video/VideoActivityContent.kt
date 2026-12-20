package app.islet.client.ui
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.islet.client.feature.video.presentation.BindVideoActivityQueue
import app.islet.client.feature.video.presentation.BindVideoActivityWindow
import app.islet.client.feature.video.presentation.VideoActivityHostActions
import app.islet.client.feature.video.presentation.VideoActivityLayout
import app.islet.client.feature.video.presentation.VideoActivityPageStateHolder
import app.islet.client.feature.video.presentation.rememberVideoActivityEntry
import app.islet.client.feature.video.presentation.resolveVideoPaneLayout

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun VideoActivityContent(
    isLoggedIn: () -> Boolean, settings: app.islet.client.feature.settings.presentation.SettingsBindings,
    route: app.islet.client.core.navigation.Route.Video?, requestedBvid: String?, requestedAid: Long,
    pipMode: Boolean, host: VideoActivityHostActions,
) {
    val page = LocalVideoPageState.current
    val video = rememberVideoActivityEntry(route?.snapshot, requestedBvid, requestedAid, host, page.dependencies.controllers) ?: return
    val ui = remember { VideoActivityPageStateHolder(page.autoNextRequest) }
    BindVideoActivityQueue(video, ui, host, page.dependencies.queue, { page.autoNextRequest },
        canPlay = page.dependencies.controllers::playableError)
    val pipWindow = pipMode
    val fullscreen = page.playerUi.fullscreen || pipWindow
    val alpha = rememberManualProgress(if (fullscreen) 0f else 1f, 200f)
    val commentRequest = remember { Triple(route?.commentRoot ?: 0L, route?.commentTarget ?: 0L, route?.seekMs ?: 0L) }
    val pager = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = if (commentRequest.first > 0L) 1 else 0, pageCount = { 2 },
    )
    val scope = rememberCoroutineScope()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val smallestWidthDp = configuration.smallestScreenWidthDp
    val statusBarDp = rememberStatusBarTop()
    val playerHeightDp = (screenWidthDp * 9f / 16f).dp
    val immersiveStatus = settings.videoImmersiveStatusBar
    val playerTopInset = if (immersiveStatus) 0.dp else statusBarDp
    BindVideoActivityWindow(immersiveStatus, ui, host)
    // 楼中楼的页面级覆盖宿主：评论页把运行时登记进来，渲染放在页面最顶层。
    val commentThreadOverlayHost = remember { CommentThreadOverlayHost() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val paneLayout = resolveVideoPaneLayout(maxWidth.value, maxHeight.value, smallestWidthDp)
        val layout = VideoActivityLayout(paneLayout, statusBarDp, fullscreen, pipMode, alpha, playerTopInset)
        // 状态栏图标明暗由 VideoDetailLayout 按实际画面位置上报（见 VideoScreenEvents.onStatusBarOnVideo）。
        androidx.compose.runtime.CompositionLocalProvider(
            LocalCommentThreadOverlayHost provides commentThreadOverlayHost,
        ) {
            val scene = VideoActivityScene(video, commentRequest, route?.epId ?: 0L, route?.seasonId ?: 0L, route?.pugv ?: false)
            // 小窗与普通播放走同一棵骨架：播放器（ExoPlayer / PlayerView）必须在同一条组合链路上，
            // 否则进/出小窗会卸载整棵子树、销毁播放器再重建——窗口先按 16:9、出帧后再改比例，
            // 展开时新 Surface 未就绪又会先黑一下。小窗只是把页面其余部分藏起来（各层按 pictureInPicture 跳过），
            // 画面本身不重建。
            // Tab 玻璃只盖在播放器下方，采不到视频像素；单独给它一份“播放器以下内容”的底片。
            // 小窗里没有 Tab，直接传 null 让那份底片不录制。
            val contentBackground = com.aritxonly.teak.common.theme.LocalTeakContentColors.current.background
            val contentBackdrop = top.yukonga.miuix.kmp.blur.rememberLayerBackdrop {
                drawRect(contentBackground)
                drawContent()
            }
            TeakActivityScaffold(
                settings = settings,
                onBack = { host.onBack() },
                options = ActivityPageOptions(
                    backRevealed = false,
                    showBackButton = false,
                    showTopBar = false,
                    // 全屏时评论页不可见，回到顶部控件也必须一起消失。
                    showScrollTop = !fullscreen,
                ),
                disc = ActivityDiscOptions(
                    showBackgroundDisc = false,
                ),
                slots = ActivityPageSlots(
                    overlay = { VideoActivityOverlay(layout, ui, pager, scope, contentBackdrop) },
                ),
            ) {
                VideoActivityBody(isLoggedIn, settings, scene, layout, ui, pager, scope, host,
                    contentBackdrop = if (pipMode) null else contentBackdrop)
            }
        }
    }
}
