package app.islet.client.feature.comment.application
import app.islet.client.core.common.*
import app.islet.client.core.domain.*
import app.islet.client.core.model.comment.CommentItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class CommentListState(
    val items: List<CommentItem> = emptyList(), val total: Int = 0, val page: Int = 0,
    val loading: Boolean = true, val loadingMore: Boolean = false, val end: Boolean = false,
    val error: AppError? = null, val query: CommentQuery,
)

/** 一页评论被屏蔽干净时最多再往后补取几页，防止极端情况下无限翻页。 */
private const val FILTERED_PAGE_SKIPS = 3

/** 缺楼中楼预览时补拉的并发数与预览条数（与接口自带预览上限一致）。 */
private const val PREVIEW_FETCH_CONCURRENCY = 3
private const val PREVIEW_FETCH_SIZE = 3
/** 评论区列表里实际展示的预览条数（ReplyBlock 只画前 2 条）。 */
private const val PREVIEW_SHOW_SIZE = 2

/** 主评论与楼中楼共用分页规则，查询版本隔离排序、评论区与根评论切换。 */
internal class CommentListStateHolder(
    private val repository: CommentContentRepository,
    query: CommentQuery,
    /** 每次拉取时读取当前屏蔽设置；关闭时策略是空转的，不改动任何数据。 */
    private val blockConfig: () -> CommentAiBlockConfig = { CommentAiBlockConfig() },
) {
    private val mutableState = MutableStateFlow(CommentListState(query = query))
    val state = mutableState.asStateFlow()
    private var revision = 0L
    private var closed = false
    /** 下一页游标：主评论列表（wbi/main）靠它翻页，重置时清空。 */
    private var nextOffset = ""

    fun close() {
        if (closed) return
        closed = true
        revision++
        mutableState.update { it.copy(loading = false, loadingMore = false) }
    }

    suspend fun reset(query: CommentQuery = mutableState.value.query) {
        if (closed) return
        revision++
        nextOffset = ""
        mutableState.value = CommentListState(query = query)
        reload()
    }

    suspend fun reload() {
        if (closed) return
        val version = ++revision
        mutableState.update { it.copy(loading = true, loadingMore = false, error = null, end = false) }
        try { fetch(1, version) }
        finally { if (version == revision) mutableState.update { it.copy(loading = false) } }
    }

    /** 保留 main 的可见项触发条件，但每次滚动读取当前状态，避免捕获首次组合的 loading 值。 */
    fun shouldLoadMore(last: Int, count: Int): Boolean {
        val current = mutableState.value
        return !closed && current.items.isNotEmpty() && !current.end && !current.loading && !current.loadingMore && last >= count - 1
    }

    suspend fun loadMore() {
        val before = mutableState.value
        if (closed || before.loading || before.loadingMore || before.end) return
        val version = revision
        mutableState.update { it.copy(loadingMore = true, error = null) }
        try { fetch(before.page + 1, version) }
        finally { if (version == revision) mutableState.update { it.copy(loadingMore = false) } }
    }

    private suspend fun fetch(page: Int, version: Long) {
        val query = mutableState.value.query
        val policy = CommentAiBlockPolicy(blockConfig())
        val replace = page == 1
        var target = page
        var offset = if (replace) "" else nextOffset
        var skipped = 0
        while (true) {
            val result = repository.page(query, target, offset)
            currentCoroutineContext().ensureActive()
            if (closed || version != revision) return
            if (result is Outcome.Failure) {
                mutableState.update { it.copy(error = result.error) }
                return
            }
            val pageData = (result as Outcome.Success).value
            offset = pageData.nextOffset
            val filtered = policy.filter(pageData.items)
            // 整页都是 AI 评论时继续往后取，否则用户只会看到空评论区；上限避免极端情况下空转翻页。
            if (filtered.isEmpty() && pageData.items.isNotEmpty() && !pageData.isEnd && skipped < FILTERED_PAGE_SKIPS) {
                target++
                skipped++
                continue
            }
            nextOffset = offset
            mutableState.update {
                val items = if (replace) filtered else (it.items + filtered).distinctBy { item -> item.rpid }
                it.copy(items = items, total = pageData.total.takeIf { count -> count > 0 } ?: items.size,
                    page = target, end = pageData.isEnd || filtered.isEmpty())
            }
            // 楼中楼分页本身不补；主评论先出列表，再补拉缺失的楼中楼预览（见 enrichPublished）。
            if (query.root == 0L) enrichPublished(query, version, policy, filtered)
            return
        }
    }

    /**
     * 主评论接口常不给楼中楼预览（rcount > 0 但 replies 为空），先让列表落屏，
     * 再逐楼补拉第一页回复填回预览；补拉失败保持原样。
     */
    private suspend fun enrichPublished(
        query: CommentQuery, version: Long, policy: CommentAiBlockPolicy, published: List<CommentItem>,
    ) {
        val enriched = enrichMissingPreviews(query, published)
        if (enriched === published) return
        val kept = policy.filter(enriched).associateBy { it.rpid }
        currentCoroutineContext().ensureActive()
        if (closed || version != revision) return
        mutableState.update { state ->
            state.copy(items = state.items.map { current ->
                val fresh = kept[current.rpid] ?: return@map current
                if (fresh.previewReplies.size > current.previewReplies.size) fresh else current
            })
        }
    }

    /**
     * 对预览条数不足（回复数 ≥ 2 但只拿到 1 条）或缺失预览的评论，
     * 补拉该楼第一页回复（热度排序，与打开楼中楼一致）补齐预览；拉取失败保持原样。
     */
    private suspend fun enrichMissingPreviews(query: CommentQuery, items: List<CommentItem>): List<CommentItem> {
        val missing = items.filter {
            it.replyCount > 0 && it.previewReplies.size < minOf(PREVIEW_SHOW_SIZE, it.replyCount)
        }
        if (missing.isEmpty()) return items
        val gate = Semaphore(PREVIEW_FETCH_CONCURRENCY)
        val previews = coroutineScope {
            missing.map { item ->
                async {
                    gate.withPermit {
                        val result = repository.page(query.copy(root = item.rpid, sortHot = true), 1, "")
                        if (result is Outcome.Success) item.rpid to result.value.items.take(PREVIEW_FETCH_SIZE)
                        else item.rpid to emptyList()
                    }
                }
            }.awaitAll()
        }.filter { it.second.isNotEmpty() }.toMap()
        if (previews.isEmpty()) return items
        return items.map { item ->
            val fetched = previews[item.rpid] ?: return@map item
            // 补拉结果按热度排在前，接口自带的预览里没出现在第一页的条目追在后面。
            val merged = mergePreviewReplies(fetched, item.previewReplies).take(PREVIEW_FETCH_SIZE)
            if (merged == item.previewReplies) item else item.copy(extras = item.extras.copy(previewReplies = merged))
        }
    }

    fun applyLike(rpid: Long, liked: Boolean, count: Int) {
        if (closed) return
        mutableState.update { it.copy(
            items = it.items.map { item ->
            if (item.rpid == rpid) item.copy(liked = liked, like = count)
            else item.copy(
                extras = item.extras.copy(
                    previewReplies = item.previewReplies.map { reply ->
                if (reply.rpid == rpid) reply.copy(liked = liked, like = count) else reply
            },
                ),
            )
        },
        ) }
    }

    /**
     * 本地刚发出的评论钉在第一条；下一次 [reload]/[reset] 会用 API 结果整体替换，
     * 因此刷新后自然回到服务端排序位置，不需要额外的去重状态。
     */
    fun prependLocal(item: CommentItem) {
        if (closed) return
        mutableState.update {
            it.copy(
                items = listOf(item) + it.items.filterNot { row -> row.rpid == item.rpid },
                total = it.total + 1,
            )
        }
    }

    /**
     * 主评论区里回复别人：先塞进对应根评论的折叠预览并让条数 +1。
     * 找不到根评论（已翻页出去）时返回 false，调用方退回“重载 + 定位”。
     */
    fun addLocalPreviewReply(rootRpid: Long, reply: CommentItem): Boolean {
        if (closed) return false
        var found = false
        mutableState.update { state ->
            val items = state.items.map { item ->
                if (item.rpid != rootRpid) item else {
                    found = true
                    item.copy(
                        replyCount = item.replyCount + if (item.previewReplies.any { it.rpid == reply.rpid }) 0 else 1,
                        extras = item.extras.copy(
                            previewReplies = mergePreviewReplies(item.previewReplies, listOf(reply)),
                        ),
                    )
                }
            }
            if (found) state.copy(items = items) else state
        }
        return found
    }

    /** 删除成功后只投影到对应根评论；重复回调不会重复减少回复数。 */
    fun removePreviewReply(rootRpid: Long, replyRpid: Long): Boolean {
        if (closed) return false
        var removed = false
        mutableState.update { state ->
            val items = state.items.map { item ->
                if (item.rpid != rootRpid || item.previewReplies.none { it.rpid == replyRpid }) item
                else {
                    removed = true
                    item.copy(
                        replyCount = (item.replyCount - 1).coerceAtLeast(0),
                        extras = item.extras.copy(previewReplies = item.previewReplies.filterNot { it.rpid == replyRpid }),
                    )
                }
            }
            if (removed) state.copy(items = items) else state
        }
        return removed
    }

    fun remove(rpid: Long) { if (closed) return; mutableState.update { it.copy(items = it.items.filterNot { item -> item.rpid == rpid }, total = (it.total - 1).coerceAtLeast(0)) } }
}
