package app.islet.client.infra.bili

import app.islet.client.core.model.course.CourseDetail
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.infra.bili.mapper.mapCourseDetail
import app.islet.client.infra.bili.mapper.mapPugvVideoDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val pugvReferer = "https://www.bilibili.com/cheese/play/"

/** 课程季详情（不签名；带 season_id 或 ep_id 都能拿到整季）。 */
internal suspend fun BiliApiContext.pugvSeason(seasonId: Long): CourseDetail = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/pugv/view/web/season",
        mapOf("season_id" to seasonId.toString()),
        referer = "${pugvReferer}ss$seasonId",
    )
    mapCourseDetail(data, fallbackSeasonId = seasonId)
}

internal suspend fun BiliApiContext.pugvSeasonByEpisode(epId: Long): CourseDetail = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/pugv/view/web/season",
        mapOf("ep_id" to epId.toString()),
        referer = "${pugvReferer}ep$epId",
    )
    mapCourseDetail(data)
}

internal suspend fun BiliApiContext.pugvVideoDetail(epId: Long, seasonId: Long = 0L): VideoDetail =
    withContext(Dispatchers.IO) {
        if (epId <= 0L && seasonId <= 0L) throw BiliException(-400, "缺少课程标识")
        val course = if (seasonId > 0L) pugvSeason(seasonId) else pugvSeasonByEpisode(epId)
        mapPugvVideoDetail(course, epId)
    }