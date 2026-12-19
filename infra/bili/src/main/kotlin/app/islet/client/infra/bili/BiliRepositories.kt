package app.islet.client.infra.bili

import app.islet.client.core.common.AppError
import app.islet.client.core.common.Outcome
import app.islet.client.core.domain.*
import app.islet.client.core.model.comment.CommentPage
import app.islet.client.core.model.feed.FeedPage
import app.islet.client.core.model.user.*
import app.islet.client.core.model.video.*
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** 回调由启动层装配，仓储不反向依赖 app，也便于离线替换。 */
class BiliVideoRepository(
    private val detail: suspend (String) -> VideoDetail,
    private val relatedVideos: suspend (String) -> List<VideoItem>,
    private val pgcDetail: suspend (Long, Long) -> VideoDetail = { _, _ -> throw UnsupportedOperationException("未配置番剧数据源") },
    private val pugvDetail: suspend (Long, Long) -> VideoDetail = { _, _ -> throw UnsupportedOperationException("未配置课程数据源") },
    private val seasonFav: suspend (String, Long) -> Boolean = { _, _ -> throw UnsupportedOperationException("未配置合集订阅") },
    private val setSeasonFav: suspend (Long, Boolean) -> Unit = { _, _ -> throw UnsupportedOperationException("未配置合集订阅") },
    private val loadSubscribedSeasons: suspend (Long, Int) -> Pair<List<SubscribedSeason>, Boolean> =
        { _, _ -> throw UnsupportedOperationException("未配置合集订阅列表") },
    private val loadSubscribedSeasonVideos: suspend (Long, Int) -> List<VideoItem> =
        { _, _ -> throw UnsupportedOperationException("未配置合集订阅列表") },
) : VideoRepository {
    override suspend fun videoDetail(bvid: String) = biliOutcome { detail(bvid) }
    override suspend fun related(bvid: String) = biliOutcome { relatedVideos(bvid) }
    override suspend fun pgcEpisode(epId: Long, seasonId: Long) = biliOutcome { pgcDetail(epId, seasonId) }
    override suspend fun pugvEpisode(epId: Long, seasonId: Long) = biliOutcome { pugvDetail(epId, seasonId) }
    override suspend fun seasonFavState(bvid: String, aid: Long) = biliOutcome { seasonFav(bvid, aid) }
    override suspend fun seasonFav(seasonId: Long, fav: Boolean) = biliOutcome { setSeasonFav(seasonId, fav) }
    override suspend fun subscribedSeasons(mid: Long, page: Int) = biliOutcome { loadSubscribedSeasons(mid, page) }
    override suspend fun subscribedSeasonVideos(seasonId: Long, page: Int) =
        biliOutcome { loadSubscribedSeasonVideos(seasonId, page) }
}

class BiliCommentRepository(
    private val loadComments: suspend (String, Int, Int) -> CommentPage,
    private val loadReplies: suspend (String, Int, Long, Int) -> CommentPage,
) : CommentRepository {
    override suspend fun comments(oid: String, type: Int, page: Int) = biliOutcome { loadComments(oid, type, page) }
    override suspend fun replies(oid: String, type: Int, root: Long, page: Int) =
        biliOutcome { loadReplies(oid, type, root, page) }
}

class BiliFeedRepository(
    private val loadRecommendations: suspend (Int) -> List<VideoItem>,
    private val loadFeeds: suspend (String) -> FeedPage,
) : FeedRepository {
    override suspend fun recommend(page: Int) = biliOutcome { loadRecommendations(page) }
    override suspend fun dynamics(offset: String) = biliOutcome { loadFeeds(offset) }
}

class BiliAccountRepository(
    private val loadProfile: suspend () -> UserProfile?,
    private val createQr: suspend () -> QrLogin,
    private val queryQr: suspend (String) -> QrPoll,
    private val clearSession: () -> Unit,
    private val loadMyInfo: suspend () -> AccountMyInfo = { throw UnsupportedOperationException("未配置账号资料") },
    private val submitProfile: suspend (ProfileField, String) -> AccountMyInfo = { _, _ -> throw UnsupportedOperationException("未配置资料修改") },
    private val submitAvatar: suspend (String) -> String = { throw UnsupportedOperationException("未配置头像上传") },
) : AccountRepository {
    override suspend fun profile() = biliOutcome { loadProfile() }
    override suspend fun generateQr() = biliOutcome { createQr() }
    override suspend fun pollQr(key: String) = biliOutcome { queryQr(key) }
    override fun logout() = clearSession()
    override suspend fun myInfo() = biliOutcome { loadMyInfo() }
    override suspend fun updateProfile(field: ProfileField, value: String) = biliOutcome { submitProfile(field, value) }
    override suspend fun updateAvatar(uri: String) = biliOutcome { submitAvatar(uri) }
}

internal suspend fun <T> biliOutcome(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: BiliException) {
    val message = e.message
    val error = when {
        e.code == -101 -> AppError.LoginExpired
        e.code == -352 || e.code == -412 -> AppError.RiskControl(message)
        message == "数据解析失败" || message == "服务器返回为空" -> AppError.Parsing(message)
        e.code == -1 || e.code in 400..599 -> AppError.Network(message)
        else -> AppError.Unknown(message)
    }
    Outcome.Failure(error)
} catch (e: IOException) {
    Outcome.Failure(AppError.Network(e.message.orEmpty()))
} catch (e: Exception) {
    Outcome.Failure(AppError.Unknown(e.message.orEmpty()))
}
