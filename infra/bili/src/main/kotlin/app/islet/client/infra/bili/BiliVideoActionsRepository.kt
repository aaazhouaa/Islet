package app.islet.client.infra.bili

import app.islet.client.core.domain.VideoActionsRepository

class BiliVideoActionsRepository(private val backend: BiliBackend) : VideoActionsRepository {
    override suspend fun like(aid: Long, enabled: Boolean) = biliOutcome { backend.likeVideo(aid, enabled); Unit }
    override suspend fun dislike(aid: Long, enabled: Boolean) = biliOutcome { backend.dislikeVideo(aid, enabled); Unit }
    override suspend fun coin(aid: Long, count: Int, alsoLike: Boolean) =
        biliOutcome { backend.coinVideo(aid, count, alsoLike); Unit }
    override suspend fun triple(aid: Long, epId: Long) = biliOutcome { backend.triple(aid, epId) }
    override suspend fun follow(mid: Long, enabled: Boolean) = biliOutcome { backend.followUser(mid, enabled); Unit }
    override suspend fun watchLater(aid: Long, enabled: Boolean) =
        biliOutcome { if (enabled) backend.addWatchLater(aid) else backend.deleteWatchLater(aid) }
    override suspend fun folders() = biliOutcome { backend.favoriteFolders() }
    override suspend fun folderIds(aid: Long) = biliOutcome { backend.favoriteFolderIds(aid) }
    override suspend fun setFavorite(aid: Long, folderId: Long, enabled: Boolean) =
        biliOutcome { backend.setFavorite(aid, folderId, enabled) }
    override suspend fun removeFavorites(aid: Long, folderIds: Set<Long>) =
        biliOutcome { backend.removeFavoriteAll(aid, folderIds); Unit }
    override suspend fun createFolder(title: String, privacy: Int) =
        biliOutcome { backend.createFavoriteFolder(title, privacy) }
}
