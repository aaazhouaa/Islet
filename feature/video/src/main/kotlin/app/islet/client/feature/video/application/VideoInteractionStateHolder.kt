package app.islet.client.feature.video.application

import app.islet.client.core.common.*
import app.islet.client.core.domain.VideoActionsRepository
import app.islet.client.core.model.library.FavoriteFolder
import app.islet.client.core.model.video.VideoDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VideoInteractionState(
    val detail: VideoDetail? = null,
    val liked: Boolean = false, val disliked: Boolean = false, val likeCount: Long = 0,
    val coined: Boolean = false, val coinCount: Long = 0,
    val favorited: Boolean = false, val favoriteCount: Long = 0, val shareCount: Long = 0,
    val followed: Boolean = false,
    /** 本会话内稍后再看是否已添加；详情接口不带该状态，点添加置位、点移除清零。 */
    val inWatchLater: Boolean = false,
    val favorites: VideoFavoriteState = VideoFavoriteState(), val busy: Boolean = false,
) {
    val folders get() = favorites.folders
    val folderIds get() = favorites.folderIds
    val favoritesLoading get() = favorites.favoritesLoading
    val favoritesLoaded get() = favorites.favoritesLoaded
    val pendingFolder get() = favorites.pendingFolder
}

data class VideoFavoriteState(
    val folders: List<FavoriteFolder> = emptyList(), val folderIds: Set<Long> = emptySet(),
    val favoritesLoading: Boolean = false, val favoritesLoaded: Boolean = false,
    val pendingFolder: Long? = null,
)

/** 写操作按视频隔离；失败或取消撤销乐观状态，旧单集响应不能回写当前单集。 */
class VideoInteractionStateHolder(private val repository: VideoActionsRepository) {
    private val mutableState = MutableStateFlow(VideoInteractionState())
    val state = mutableState.asStateFlow()
    private var revision = 0L
    private var relationRevision = 0L

    fun bind(detail: VideoDetail) {
        if (mutableState.value.detail?.bvid == detail.bvid) return
        revision++
        relationRevision++
        mutableState.value = VideoInteractionState(
            detail, detail.liked, false, detail.like, detail.coined, detail.coin,
            detail.favorited, detail.favorite, detail.share, detail.isFollowed,
        )
    }

    fun recordShare() {
        if (mutableState.value.detail != null) mutableState.update { it.copy(shareCount = it.shareCount + 1) }
    }

    fun relationToken(): Long = relationRevision
    fun restoreFollowed(value: Boolean, token: Long) {
        if (token == relationRevision) mutableState.update { it.copy(followed = value) }
    }

    suspend fun loadFavorites() {
        val initial = mutableState.value
        val detail = initial.detail ?: return
        if (initial.favoritesLoading || initial.favoritesLoaded) return
        val version = revision
        mutableState.update { it.copy(
            favorites = it.favorites.copy(
                favoritesLoading = true,
            ),
        ) }
        try {
            val folders = repository.folders()
            if (folders !is Outcome.Success) return
            val ids = repository.folderIds(detail.aid)
            if (version == revision) mutableState.update { it.copy(
                favorites = it.favorites.copy(
                    folders = folders.value,
                    folderIds = (ids as? Outcome.Success)?.value.orEmpty(),
                    favoritesLoaded = true,
                ),
            ) }
        } finally {
            if (version == revision) mutableState.update { it.copy(
                favorites = it.favorites.copy(
                    favoritesLoading = false,
                ),
            ) }
        }
    }

    suspend fun toggleLike(): String? = optimistic(
        { it.copy(liked = !it.liked, disliked = false,
            likeCount = (it.likeCount + if (it.liked) -1 else 1).coerceAtLeast(0)) },
        { repository.like(it.detail!!.aid, it.liked) },
        { if (it.liked) "点赞成功" else "已取消赞" }, "点赞失败",
    )

    suspend fun toggleDislike(): String? = optimistic(
        { it.copy(disliked = !it.disliked, liked = if (!it.disliked) false else it.liked,
            likeCount = (it.likeCount - if (!it.disliked && it.liked) 1 else 0).coerceAtLeast(0)) },
        { repository.dislike(it.detail!!.aid, it.disliked) },
        { if (it.disliked) "已点踩" else "已取消点踩" }, "操作失败",
    )

    suspend fun toggleFollow(mid: Long): String? {
        relationRevision++
        return optimistic({ it.copy(followed = !it.followed) },
            { repository.follow(mid, it.followed) },
            { if (it.followed) "关注成功" else "已取消关注" }, "操作失败")
    }

    private suspend fun optimistic(
        transform: (VideoInteractionState) -> VideoInteractionState,
        action: suspend (VideoInteractionState) -> Outcome<Unit>,
        message: (VideoInteractionState) -> String,
        fallback: String,
    ): String? {
        val before = mutableState.value
        if (before.detail == null || before.busy) return null
        val version = revision
        val next = transform(before)
        mutableState.value = next.copy(busy = true)
        try {
            val result = action(next)
            if (version != revision) return null
            return when (result) {
                is Outcome.Success -> message(next)
                is Outcome.Failure -> { mutableState.value = before; result.error.messageOr(fallback) }
            }
        } catch (cancelled: CancellationException) {
            if (version == revision) mutableState.value = before
            throw cancelled
        } finally {
            if (version == revision) mutableState.update { it.copy(busy = false) }
        }
    }

    private suspend fun perform(action: suspend (VideoInteractionState, Long) -> String?): String? {
        val before = mutableState.value
        if (before.busy || before.detail == null) return null
        val version = revision
        mutableState.update { it.copy(busy = true) }
        try { return action(before, version).takeIf { version == revision } }
        finally { if (version == revision) mutableState.update { it.copy(
            busy = false,
            favorites = it.favorites.copy(
                pendingFolder = null,
            ),
        ) } }
    }

    suspend fun coin(count: Int, alsoLike: Boolean = false): String? = perform { before, version ->
        val result = repository.coin(before.detail!!.aid, count, alsoLike)
        if (result is Outcome.Success && version == revision) {
            mutableState.update {
                // select_like=1 时服务端会顺带点赞，界面要跟上，否则看起来没生效。
                val likeDelta = if (alsoLike && !it.liked) 1 else 0
                it.copy(
                    coined = true,
                    coinCount = it.coinCount + count,
                    liked = it.liked || alsoLike,
                    likeCount = it.likeCount + likeDelta,
                )
            }
        }
        if (result is Outcome.Success) "投币成功" else "投币失败"
    }

    suspend fun watchLater(): String? = perform { before, version ->
        val add = !before.inWatchLater
        val result = repository.watchLater(before.detail!!.aid, add)
        if (result is Outcome.Success && result.value) {
            if (version == revision) mutableState.update { it.copy(inWatchLater = add) }
            if (add) "已添加到稍后再看" else "已从稍后再看移除"
        } else if (add) "添加稍后再看失败" else "移除稍后再看失败"
    }

    /** 新建收藏夹：成功后把新夹补进本地列表，返回 media_id 供调用方直接勾选。 */
    suspend fun createFolder(title: String, privacy: Int): Outcome<Long> {
        val result = repository.createFolder(title.trim(), privacy)
        if (result is Outcome.Success) {
            mutableState.update { it.copy(
                favorites = it.favorites.copy(
                    folders = it.folders + FavoriteFolder(result.value, title.trim(), 0, ""),
                    favoritesLoaded = true,
                ),
            ) }
        }
        return result
    }

    /** 重新拉取收藏夹列表（新建后服务端返回可能与本地补齐的不一致）。 */
    suspend fun refreshFolders() {
        if (mutableState.value.detail == null || !mutableState.value.favoritesLoaded) return
        val folders = repository.folders()
        if (folders is Outcome.Success) mutableState.update { it.copy(
            favorites = it.favorites.copy(folders = folders.value, favoritesLoaded = true),
        ) }
    }

    suspend fun toggleFolder(folderId: Long): String? = perform { before, version ->
        val contains = folderId in before.folderIds
        mutableState.update { it.copy(
            favorites = it.favorites.copy(
                pendingFolder = folderId,
            ),
        ) }
        val result = repository.setFavorite(before.detail!!.aid, folderId, !contains)
        if (result is Outcome.Success && result.value && version == revision) {
            mutableState.update { it.copy(
                favorites = it.favorites.copy(
                    folderIds = if (contains) it.folderIds - folderId else it.folderIds + folderId,
                ),
                favorited = if (contains) (it.folderIds - folderId).isNotEmpty() else true,
                favoriteCount = (it.favoriteCount + if (contains) -1 else 1).coerceAtLeast(0),
            ) }
            if (contains) "已取消收藏" else "已收藏"
        } else if (contains) "取消收藏失败" else "收藏失败"
    }

    /**
     * 「选完收藏夹再点完成」：把当前选择与已有收藏夹做 diff，逐个提交后一次性回写状态。
     * 不做逐次 toggle 的乐观动画，避免用户连续勾选时每个勾都发一次请求。
     */
    suspend fun applyFolders(desired: Set<Long>): String? = perform { before, version ->
        val aid = before.detail!!.aid
        val current = before.folderIds
        val added = desired - current
        val removed = current - desired
        if (added.isEmpty() && removed.isEmpty()) return@perform null
        var ok = true
        val applied = current.toMutableSet()
        for (id in added) {
            if (repository.setFavorite(aid, id, true) is Outcome.Failure) ok = false else applied += id
        }
        for (id in removed) {
            if (repository.setFavorite(aid, id, false) is Outcome.Failure) ok = false else applied -= id
        }
        if (version == revision) {
            val countDelta = when {
                before.folderIds.isEmpty() && applied.isNotEmpty() -> 1
                before.folderIds.isNotEmpty() && applied.isEmpty() -> -1
                else -> 0
            }
            mutableState.update {
                it.copy(
                    favorites = it.favorites.copy(folderIds = applied),
                    favorited = applied.isNotEmpty(),
                    favoriteCount = (it.favoriteCount + countDelta).coerceAtLeast(0),
                )
            }
        }
        if (ok) "已更新收藏" else "部分收藏夹保存失败"
    }

    suspend fun removeFavorites(): String? = perform { before, version ->
        val aid = before.detail!!.aid
        val ids = before.folderIds.ifEmpty { (repository.folderIds(aid) as? Outcome.Success)?.value.orEmpty() }
        if (ids.isEmpty()) return@perform "取消收藏失败"
        val result = repository.removeFavorites(aid, ids)
        var anyOk = result is Outcome.Success
        if (!anyOk) {
            // 保持旧版批量失败时逐夹回退的顺序，取消不会被解释为成功。
            ids.forEach { if (repository.setFavorite(aid, it, false) is Outcome.Success) anyOk = true }
        }
        if (anyOk && version == revision) {
            mutableState.update { it.copy(
                favorites = it.favorites.copy(
                    folderIds = emptySet(),
                ),
                favorited = false,
                favoriteCount = (it.favoriteCount - 1).coerceAtLeast(0),
            ) }
            "已取消收藏"
        } else "取消收藏失败：${(result as? Outcome.Failure)?.error?.messageOr("未知错误") ?: "未知错误"}"
    }

    suspend fun tripleAction(): String? = perform { before, version ->
        val detail = before.detail!!
        // 服务端一次性完成赞/币/藏，并按自己的规则处理投币上限（转载只能 1 币、已投过币等），
        // 避免客户端连发三个请求时明明已生效却报“部分失败”。
        val result = repository.triple(detail.aid, if (detail.isPgc) detail.epId else 0L)
        val triple = when (result) {
            is Outcome.Success -> result.value
            is Outcome.Failure -> return@perform result.error.messageOr("一键三连失败")
        }
        if (version != revision) return@perform ""
        val newLike = !before.liked && triple.liked
        val newCoin = !before.coined && triple.coinCount > 0
        val newFavorite = !before.favorited && triple.favorited
        mutableState.update {
            it.copy(
                liked = it.liked || triple.liked,
                disliked = if (triple.liked) false else it.disliked,
                likeCount = it.likeCount + if (newLike) 1 else 0,
                coined = it.coined || newCoin,
                coinCount = it.coinCount + if (newCoin) triple.coinCount else 0,
                favorited = it.favorited || triple.favorited,
                favoriteCount = it.favoriteCount + if (newFavorite) 1 else 0,
            )
        }
        if (newFavorite) {
            // 三连收藏进的是服务端默认收藏夹，把本地勾选状态补齐。
            val ids = repository.folderIds(detail.aid)
            if (ids is Outcome.Success && version == revision) mutableState.update {
                it.copy(favorites = it.favorites.copy(
                    folderIds = it.folderIds + ids.value,
                    favoritesLoaded = true,
                ))
            }
        }
        val current = mutableState.value
        if (current.liked && current.coined && current.favorited) "已一键三连" else "一键三连部分失败"
    }
}
