package app.islet.client.ui
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity

/** 展开窗口继续跟随播放器底边，挂载、退场与原 220ms 减速动画保持一致。 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun CommentThreadSheet(
    input: CommentThreadInput, viewport: CommentThreadViewport, navigation: CommentThreadNavigation,
    runtime: CommentPageRuntime,
    /** 和主评论区同一套左右留白：视频详情是平铺列表（4dp），其它入口 12dp。 */
    flatList: Boolean = false,
    animationsEnabled: Boolean = true,
) {
    val thread = rememberCommentThreadRuntime(input)
    DisposableEffect(runtime, thread.controller) {
        runtime.threadController = thread.controller
        onDispose { if (runtime.threadController === thread.controller) runtime.threadController = null }
    }
    val state by key(thread.controller) { thread.controller.state.collectAsState() }
    // 每次关闭都把定位标记清掉：列表滚动位置会保留，但标记留着的话，
    // 再点开同一楼的另一条预览就不会重新定位，直接停在关闭前的位置。
    LaunchedEffect(input.visible) {
        if (!input.visible) thread.transient.consumedFocusRpid = 0L
    }
    val page = LocalVideoPageState.current
    val navBottom = rememberNavigationBarBottom()
    // 只有输入法真的占了高度才算「键盘弹起」：部分 ROM/模拟器会报 isImeVisible=true 但 inset 为 0，
    // 这时若按键盘态去掉导航栏留白，输入框会压到导航栏底下（楼中楼改成页内覆盖层后尤其明显）。
    val imeVisible = WindowInsets.isImeVisible &&
        WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val mount = remember { CommentThreadMountStateHolder() }
    LaunchedEffect(Unit) { mount.mounted = true }
    DisposableEffect(page, input.visible) {
        if (input.visible) page.commentThreadVisible = true
        onDispose { page.commentThreadVisible = false }
    }
    // 展开/关闭比原来慢 20%（220ms → 264ms），并换成更柔和的先快后慢曲线，
    // 收起时不会一下子"抽"走。
    val progress = rememberSmoothFloat(
        target = if (input.visible && mount.mounted) 1f else 0f,
        durationMs = 264f, easing = EaseOutSoft,
    )
    // 全屏评论面板里主评论区要在楼中楼完整退场后再回来，避免两层文字叠在一起。
    // 其它入口仍保留原来的 page 状态用途，只把动画存活期同步出去。
    SideEffect {
        page.commentThreadVisible = input.visible || progress > 0.005f
    }
    if (!input.visible && progress <= 0.005f) return
    val connection = rememberCommentThreadCollapseConnection(page)
    val allReplies = remember(input.replies, state.extra, state.deleted) {
        mergeThreadReplies(input.replies, state.extra, state.deleted)
    }
    // 查看对话层：从已加载的整楼回复里反推出目标所在的链，不额外请求。
    // 根卡片换成链的起点（直接回复楼主的那条），目标回复固定在链尾。
    val dialogueRoot = input.dialogueRoot
    // 从「查看对话」退回整楼列表时，恢复到进入前点击处的位置。
    LaunchedEffect(dialogueRoot) {
        if (dialogueRoot == null && thread.transient.dialogueReturnIndex >= 0) {
            val index = thread.transient.dialogueReturnIndex
            val offset = thread.transient.dialogueReturnOffset
            thread.transient.dialogueReturnIndex = -1
            runCatching { thread.listState.scrollToItem(index, offset) }
        }
    }
    val chain = remember(dialogueRoot, allReplies) {
        dialogueRoot?.let { dialogueReplies(allReplies, it) }.orEmpty()
    }
    val threadRoot = chain.firstOrNull() ?: input.comment
    val visibleReplies = if (dialogueRoot == null) allReplies else chain
    CommentThreadEffects(thread, input, viewport, visibleReplies, state.latestLocalRpid, state.localRevision, navigation)
    // 展开页里的根评论、回复行共用同一个高亮目标；定位失败时也能退化到根评论。
    androidx.compose.runtime.CompositionLocalProvider(
        LocalCommentFlashTarget provides CommentFlashTarget(
            thread.transient.flashRpid, thread.transient.flashSeq,
        ),
    ) {
        CommentThreadDialog(
            runtime = runtime,
            content = ThreadSheetContent(threadRoot, visibleReplies, state.extra.size, input.loading, input.end,
                input.sortHot, dialogue = dialogueRoot != null),
            layout = ThreadSheetLayout(progress, viewport.minTopPx, viewport.playerBottomDp, viewport.paneWidth,
                imeVisible, navBottom, flatList),
            transient = thread.transient, listState = thread.listState, playerCollapseConnection = connection,
            callbacks = ThreadSheetCallbacks(navigation.onDismiss, navigation.onToggleSort, thread::toggleLike),
            animationsEnabled = animationsEnabled,
        )
    }
}
