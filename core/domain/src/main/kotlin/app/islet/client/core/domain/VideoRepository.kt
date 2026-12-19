package app.islet.client.core.domain

import app.islet.client.core.common.AppError
import app.islet.client.core.common.Outcome
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.SubscribedSeason
import app.islet.client.core.model.video.VideoItem

/** 失败通过 Outcome.Failure 返回；取消协程必须继续抛出，避免误显示为网络错误。 */
interface VideoRepository {
    suspend fun videoDetail(bvid: String): Outcome<VideoDetail>
    suspend fun related(bvid: String): Outcome<List<VideoItem>>

    /**
     * PGC 剧集按 ep_id（或只有 season_id 时按季）读取。
     *
     * 番剧/影视的评论挂在 ep_id 上，播放地址也要带 ep_id，不能只拿 bvid 当普通稿件。
     * 未实现该能力的数据源（离线/测试替身）返回失败，由调用方决定是否回退。
     */
    suspend fun pgcEpisode(epId: Long, seasonId: Long = 0L): Outcome<VideoDetail> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持番剧"))

    /** 课程（PUGV）课时：epId 是课程课时 id，评论 type=33、播放走 ogv 接口。 */
    suspend fun pugvEpisode(epId: Long, seasonId: Long = 0L): Outcome<VideoDetail> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持课程"))

    /**
     * UGC 合集是否已订阅。
     *
     * 状态只挂在合集上，不在详情响应里，必须单独读一次；未登录时接口会直接拒绝。
     */
    suspend fun seasonFavState(bvid: String, aid: Long): Outcome<Boolean> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持合集订阅"))

    /** 订阅 / 取消订阅 UGC 合集。 */
    suspend fun seasonFav(seasonId: Long, fav: Boolean): Outcome<Unit> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持合集订阅"))

    /**
     * 我订阅的合集（type=21）分页列表，第二个值为是否还有下一页。
     *
     * [mid] 是订阅者自己的 mid：接口 `/x/v3/fav/folder/collected/list` 用它定位「谁订阅了谁」。
     */
    suspend fun subscribedSeasons(mid: Long, page: Int): Outcome<Pair<List<SubscribedSeason>, Boolean>> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持合集订阅"))

    /** 某个已订阅合集里的视频分页列表（`/x/space/fav/season/list`）。 */
    suspend fun subscribedSeasonVideos(seasonId: Long, page: Int): Outcome<List<VideoItem>> =
        Outcome.Failure(AppError.Unknown("当前数据源不支持合集订阅"))
}
