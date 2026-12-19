package app.islet.client.ui
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import app.islet.client.core.model.comment.CommentItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

@Composable
internal fun CommentThreadEffects(
    runtime: CommentThreadRuntime, input: CommentThreadInput, viewport: CommentThreadViewport,
    allReplies: List<CommentItem>, latestLocalRpid: Long, localRevision: Long,
    navigation: CommentThreadNavigation,
) {
    val listState = runtime.listState
    val comment = input.comment
    val commentOid = input.commentOid
    val commentType = input.commentType
    val end = input.end
    val loading = input.loading
    val focusRpid = viewport.focusRpid
    // 「查看对话」层没有「原评论」「共 N 条评论」两个前导 item。
    val leadingItems = if (input.dialogueRoot == null) 2 else 0
    // 返回键：输入框打开时先交给页面 composer 处理（它注册得更早、优先级更低），
    // 只有没在回复时才由这里关闭展开页。
    val page = LocalVideoPageState.current
    androidx.activity.compose.BackHandler(
        enabled = !page.replyEditing && page.replyTarget.name == null,
    ) { navigation.onDismiss() }

    LaunchedEffect(runtime.controller, listState, commentOid, commentType, comment.rpid, allReplies.size, end, loading) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, count) ->
            if (!end && !loading && allReplies.isNotEmpty() && last >= count - 1) {
                navigation.onLoadMore()
            }
        }
    }

    // 点折叠回复进入楼中楼：目标回复已经在列表里就直接滚过去并闪灰。
    // 顶部那条 46dp 的渐变标题盖在列表之上，滚动时把目标压到标题下方，
    // 否则目标会被顶栏吃掉一截，看起来像是没定位到点的那条。
    val topChromePx = with(LocalDensity.current) { CommentThreadHeaderHeight.roundToPx() }
    LaunchedEffect(runtime.controller, comment.rpid, focusRpid, allReplies.size, loading, end) {
        // 对话层只列一条链，不参与整楼的定位。
        if (input.dialogueRoot != null) return@LaunchedEffect
        // 还在翻页就先等这一页落地：此刻列表里没有目标，滚了也是错的。
        if (loading) return@LaunchedEffect
        if (focusRpid <= 0L || runtime.transient.consumedFocusRpid == focusRpid) return@LaunchedEffect
        val index = allReplies.indexOfFirst { it.rpid == focusRpid }
        if (index < 0) {
            if (!end) {
                navigation.onLoadMore()
            } else {
                // 目标回复确实不在列表里（已删除/被折叠）：至少闪一下它所在的根评论楼。
                runtime.transient.consumedFocusRpid = focusRpid
                runtime.flash(comment.rpid)
            }
            return@LaunchedEffect
        }
        // 「已消费」必须等滚动真的结束再写：滚动途中列表每翻一页都会重启本 effect、
        // 连带取消滚动动画，提前写掉就停在动画中段，变成「点了 A 却停在别处」。
        runCatching {
            listState.animateScrollToItem(index + leadingItems, scrollOffset = -topChromePx)
        }.onFailure { if (it is CancellationException) throw it }
        runtime.transient.consumedFocusRpid = focusRpid
        runtime.flash(focusRpid)
    }

    // 「查看对话」：进层先把目标那条滚到标题下方并闪灰。
    // 列表状态对象与整楼共用，不滚就会停在整楼原来那一条，看起来像没定位。
    val dialogueTarget = input.dialogueRoot
    LaunchedEffect(runtime.controller, dialogueTarget?.rpid) {
        if (dialogueTarget == null) return@LaunchedEffect
        val index = allReplies.indexOfFirst { it.rpid == dialogueTarget.rpid }
        if (index < 0) return@LaunchedEffect
        runCatching {
            listState.scrollToItem(index, scrollOffset = -topChromePx)
        }.onFailure { if (it is CancellationException) throw it }
        runtime.flash(dialogueTarget.rpid)
    }

    // 本地刚发出的回复：直接滚到它并闪灰；回复楼主时定位到末尾，楼内点名保留当前视口。
    val currentReplies by rememberUpdatedState(allReplies)
    LaunchedEffect(runtime.controller, localRevision) {
        if (localRevision == 0L || latestLocalRpid <= 0L) return@LaunchedEffect
        val reply = snapshotFlow { currentReplies.firstOrNull { it.rpid == latestLocalRpid } }
            .first { it != null } ?: return@LaunchedEffect
        val index = currentReplies.indexOfFirst { it.rpid == latestLocalRpid }
        if (index < 0) return@LaunchedEffect
        if (reply.parent == 0L || reply.parent == comment.rpid) {
            try {
                listState.animateScrollToItem(index + leadingItems)
            } finally {
                runtime.flash(latestLocalRpid)
            }
        } else {
            runtime.flash(latestLocalRpid)
        }
    }
}
