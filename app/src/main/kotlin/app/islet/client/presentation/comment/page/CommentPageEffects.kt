package app.islet.client.ui
import androidx.compose.runtime.*
import app.islet.client.core.model.comment.CommentMention
import app.islet.client.feature.comment.application.commentPictureUrls
import app.islet.client.feature.comment.application.commentPostTarget
import app.islet.client.feature.comment.application.threadReplyMessage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun CommentPageEffects(runtime: CommentPageRuntime, layout: CommentScreenLayout) {
    val request = runtime.request
    LaunchedEffect(runtime.actions, layout.playerFullscreen) {
        if (layout.playerFullscreen) {
            runtime.ui.replySheetVisible = false
            runtime.menu.hide()
        }
    }
    val emotes = LocalRichTextDependencies.current.emotes
    LaunchedEffect(Unit) { emotes.ensure() }
    LaunchedEffect(runtime.list) { runtime.list.reset(request.query()) }
    // 主列表重新加载时，楼中楼里还没有服务端 id 的本地回复失去对应关系，先清掉等接口接管。
    LaunchedEffect(runtime.list) {
        snapshotFlow { runtime.list.state.value.loading }
            .distinctUntilChanged()
            .collect { loading -> if (loading) runtime.threadController?.clearLocal() }
    }
    CommentPaginationEffect(runtime)
    CommentSenderEffect(runtime)
    CommentFocusEffect(runtime)
}

@Composable
private fun CommentPaginationEffect(runtime: CommentPageRuntime) {
    val state by key(runtime.list) { runtime.list.state.collectAsState() }
    val listState = runtime.listState
    // 键里不再带 items.size/end：否则每翻一页都会重启 snapshotFlow，
    // 首帧还会重复触发一次加载判断；最新页码/结束态由 shouldLoadMore 在读时判断。
    LaunchedEffect(runtime.list, listState, state.query.sortHot) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, count) ->
            if (runtime.list.shouldLoadMore(last, count)) runtime.list.loadMore()
        }
    }
}

@Composable
private fun CommentSenderEffect(runtime: CommentPageRuntime) {
    val request = runtime.request
    val page = runtime.page
    val ui = runtime.ui
    DisposableEffect(runtime.actions, page) {
        if (request.commentType == 1) page.aid = request.aid
        val sender: suspend (String, String?, Boolean, Map<String, Long>) -> Boolean = sender@ { text, pictures, syncToDynamic, selectedMentions ->
            val visibleRoot = ui.replySheetTarget?.rpid?.takeIf { ui.replySheetVisible } ?: 0L
            val (root, parent) = commentPostTarget(page.replyTarget.root, page.replyTarget.parent, visibleRoot)
            val targetName = page.replyTarget.name
            val targetMid = page.replyTarget.mid
            // 回复楼里的某个人而不是楼主时，正文明确写出对象，否则服务端只会显示成回复楼主。
            val message = threadReplyMessage(text, targetName, parent, root)
            // 同时登记成真正的提及：对方能收到 @ 通知，正文里的 @ 也能点进主页。
            val replyMention = if (parent > 0L && parent != root && targetMid > 0L && !targetName.isNullOrBlank()) {
                mapOf(targetName to targetMid)
            } else {
                emptyMap()
            }
            val atNameToMid = selectedMentions.filterKeys { "@$it" in text } + replyMention
            val mentions = atNameToMid.map { (name, mid) -> CommentMention(mid, name) }
            val posted = runtime.actions.post(message, root, parent, pictures, atNameToMid, syncToDynamic)
                ?: return@sender false
            page.dependencies.sentHistory.record("comment", text, request.bvid, request.title)
            page.replyTarget.clear()
            currentCoroutineContext().ensureActive()
            if (!runtime.actions.isActive) return@sender false
            // 对齐 PiliPlus：直接用服务端返回的 reply（含图片/表情/@人）；没回完整对象时再用本地投影兑底。
            val local = posted.comment ?: runtime.localComment(
                message, posted.rpid, root, parent, mentions, commentPictureUrls(pictures),
            )
            if (root <= 0L) {
                // 新主评论不立刻整页重载：先本地钉在主评论区第一条并闪灰，
                // 等下一次刷新/重置才回到 API 的正常排序位置。
                runtime.list.prependLocal(local)
                runtime.scope.launch {
                    try {
                        runtime.listState.animateScrollToItem(0)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                    runtime.flashComment(local.rpid)
                }
            } else {
                // 回复别人的评论：先出现在对应根评论的折叠预览里；楼中楼开着就直接插入楼中楼。
                val attached = runtime.list.addLocalPreviewReply(root, local)
                // 这一楼如果正好折叠着，刚发的回复会被藏在「共 N 条回复」后面：先展开再闪。
                runtime.ui.expandReplies(root)
                val visibleThread = runtime.threadController?.takeIf {
                    ui.replySheetVisible && ui.replySheetTarget?.rpid == root && it.isActive
                }
                if (visibleThread != null) visibleThread.addLocal(local)
                else if (attached) {
                    runtime.scope.launch {
                        try {
                            runtime.listState.animateScrollToItem(0)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                        runtime.flashComment(local.rpid)
                    }
                } else {
                    // 根评论已翻页翻出去：退回原来的重载 + 定位。
                    runtime.list.reload()
                    runtime.scope.launch {
                        val index = if (posted.rpid > 0) runtime.list.state.value.items.indexOfFirst { it.rpid == posted.rpid } else -1
                        try {
                            if (index >= 0) runtime.listState.animateScrollToItem(index + 1)
                            else runtime.listState.animateScrollToItem(0)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            runtime.context.showToast("回复成功")
            true
        }
        page.commentSender = sender
        onDispose { if (page.commentSender === sender) page.commentSender = null }
    }
}

@Composable
private fun CommentFocusEffect(runtime: CommentPageRuntime) {
    val request = runtime.request
    val state by key(runtime.list) { runtime.list.state.collectAsState() }
    val ui = runtime.ui
    LaunchedEffect(runtime.list, state.items.size, request.focusRootRpid, request.focusTargetRpid, state.end) {
        if (request.focusRootRpid <= 0L || state.items.isEmpty()) return@LaunchedEffect
        val key = "${request.focusRootRpid}:${request.focusTargetRpid}"
        if (ui.consumedFocusKey == key) return@LaunchedEffect
        val rootIndex = state.items.indexOfFirst { it.rpid == request.focusRootRpid }
        if (rootIndex < 0) {
            // 根评论不在当前页时最多自动翻 5 页，与 main 一致。
            if (!state.end && !state.loadingMore && state.page < 5) runtime.list.loadMore()
            return@LaunchedEffect
        }
        ui.consumedFocusKey = key
        val flashTarget = request.focusTargetRpid.takeIf { it > 0L } ?: request.focusRootRpid
        // 闪灰放在 finally：滚动过程中列表状态变化会取消这个 effect，
        // 不能把“已经消费焦点”和“实际闪灰”拆成两段，否则偶发不闪。
        try {
            runCatching { runtime.listState.animateScrollToItem(rootIndex + 1) }
                .getOrElse { if (it is CancellationException) throw it }
        } finally {
            runtime.flashComment(flashTarget)
        }
        val target = request.focusTargetRpid
        if (target > 0L && target != request.focusRootRpid) runtime.openReplySheet(state.items[rootIndex])
    }
}
