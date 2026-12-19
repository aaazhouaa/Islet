package app.islet.client.core.domain

import app.islet.client.core.common.Outcome
import app.islet.client.core.model.library.FavoriteFolder

/** 一键三连的实际结果：只报告本次真正新完成的动作。 */
data class VideoTripleResult(
    val liked: Boolean = false,
    val coinCount: Int = 0,
    val favorited: Boolean = false,
)

interface VideoActionsRepository {
    suspend fun like(aid: Long, enabled: Boolean): Outcome<Unit>
    suspend fun dislike(aid: Long, enabled: Boolean): Outcome<Unit>
    /** 投币；[alsoLike] 对应 B 站 `select_like`，投币时同时点赞。 */
    suspend fun coin(aid: Long, count: Int, alsoLike: Boolean = false): Outcome<Unit>
    /** 一键三连；PGC 剧集传 [epId]，普通稿件传 0。 */
    suspend fun triple(aid: Long, epId: Long = 0L): Outcome<VideoTripleResult>
    suspend fun follow(mid: Long, enabled: Boolean): Outcome<Unit>
    /** [enabled] = true 添加，false 从稍后再看移除。 */
    suspend fun watchLater(aid: Long, enabled: Boolean = true): Outcome<Boolean>
    suspend fun folders(): Outcome<List<FavoriteFolder>>
    suspend fun folderIds(aid: Long): Outcome<Set<Long>>
    suspend fun setFavorite(aid: Long, folderId: Long, enabled: Boolean): Outcome<Boolean>
    suspend fun removeFavorites(aid: Long, folderIds: Set<Long>): Outcome<Unit>
    /** 新建收藏夹：返回 media_id；privacy 0 公开 / 1 私有。 */
    suspend fun createFolder(title: String, privacy: Int): Outcome<Long>
}
