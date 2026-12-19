package app.islet.client.feature.collection.application

import app.islet.client.core.common.Outcome
import app.islet.client.core.common.messageOr
import app.islet.client.core.domain.SpaceCollectionRepository
import app.islet.client.core.model.collection.SpaceCollectionMeta
import app.islet.client.core.model.video.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class CollectionUiState(
    val meta: SpaceCollectionMeta? = null,
    val videos: List<VideoItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val end: Boolean = false,
    val error: String? = null,
)

internal class CollectionStateHolder(
    private val repository: SpaceCollectionRepository, private val mid: Long, private val seasonId: Long,
) {
    private val mutable = MutableStateFlow(CollectionUiState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var revision = 0
    private var page = 0

    fun close() {
        closed = true
        revision++
    }

    suspend fun load() {
        if (closed) return
        if (mid <= 0L || seasonId <= 0L) {
            mutable.value = CollectionUiState(error = "合集链接缺少标识")
            return
        }
        val ticket = ++revision
        page = 1
        mutable.value = mutable.value.copy(loading = true, error = null, end = false)
        val result = repository.page(mid, seasonId, 1)
        if (closed || ticket != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> CollectionUiState(
                meta = result.value.meta,
                videos = result.value.videos,
                end = !result.value.hasMore,
            )
            is Outcome.Failure -> CollectionUiState(error = result.error.messageOr("合集加载失败"))
        }
    }

    suspend fun loadMore() {
        val current = mutable.value
        if (closed || current.loading || current.loadingMore || current.end || current.meta == null) return
        val ticket = revision
        val next = page + 1
        mutable.value = current.copy(loadingMore = true)
        val result = repository.page(mid, seasonId, next)
        if (closed || ticket != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> {
                page = next
                mutable.value.copy(
                    videos = (mutable.value.videos + result.value.videos).distinctBy { it.bvid.ifBlank { it.aid.toString() } },
                    loadingMore = false,
                    end = !result.value.hasMore,
                )
            }
            is Outcome.Failure -> mutable.value.copy(
                loadingMore = false,
                error = result.error.messageOr("合集加载失败"),
            )
        }
    }
}