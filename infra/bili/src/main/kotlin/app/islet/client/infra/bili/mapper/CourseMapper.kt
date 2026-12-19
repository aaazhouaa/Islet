package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.course.CourseDetail
import app.islet.client.core.model.course.CourseEpisode
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.VideoDetailCounts
import app.islet.client.core.model.video.VideoDetailInfo
import app.islet.client.core.model.video.VideoDetailOwner
import app.islet.client.infra.bili.BiliException
import org.json.JSONObject

/** 课程季：`/pugv/view/web/season` 的 `data`。 */
internal fun mapCourseDetail(data: JSONObject, fallbackSeasonId: Long = 0L): CourseDetail {
    val up = data.optJSONObject("up_info")
    val brief = data.optJSONObject("brief")
    return CourseDetail(
        seasonId = data.optLong("season_id", 0L).takeIf { it > 0L } ?: fallbackSeasonId,
        title = data.s("title"),
        subtitle = data.s("subtitle"),
        cover = data.s("cover"),
        brief = brief?.s("content").orEmpty(),
        releaseInfo = data.s("release_info"),
        epCount = data.optInt("ep_count", 0),
        upMid = up?.l("mid") ?: 0L,
        upName = up?.s("uname").orEmpty(),
        upFace = up?.s("avatar").orEmpty(),
        upBrief = up?.s("brief").orEmpty(),
        episodes = data.optJSONArray("episodes")?.objects().orEmpty().mapNotNull(::mapCourseEpisode),
    )
}

private fun mapCourseEpisode(item: JSONObject): CourseEpisode? {
    val epId = item.optLong("id", 0L)
    val cid = item.optLong("cid", 0L)
    if (epId <= 0L || cid <= 0L) return null
    return CourseEpisode(
        epId = epId,
        aid = item.optLong("aid", 0L),
        cid = cid,
        index = item.optInt("index", 0),
        title = item.s("title"),
        cover = item.s("cover"),
        durationSec = item.optInt("duration", 0),
        canView = item.optBoolean("episode_can_view", true) && item.optBoolean("playable", true),
        previewToast = item.s("preview_toast"),
    )
}

/** 课程课时 → 视频页模型：epId/seasonId 供播放、评论（type=33）与分享使用。 */
internal fun mapPugvVideoDetail(course: CourseDetail, epId: Long): VideoDetail {
    val episode = course.episodes.firstOrNull { it.epId == epId }
        ?: course.episodes.firstOrNull()
        ?: throw BiliException(-404, "课程没有可播放的课时")
    val title = listOf(course.title, episode.title)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { episode.title }
    return VideoDetail(
        bvid = "",
        aid = episode.aid,
        title = title,
        cover = episode.cover.ifBlank { course.cover },
        desc = course.brief.ifBlank { course.subtitle },
        owner = VideoDetailOwner(
            ownerName = course.upName,
            ownerFace = course.upFace,
            ownerMid = course.upMid,
            ownerSign = course.upBrief,
        ),
        counts = VideoDetailCounts(
            play = 0L, danmaku = 0L, like = 0L, coin = 0L, favorite = 0L, share = 0L, reply = 0L,
        ),
        info = VideoDetailInfo(
            pubdate = 0L,
            duration = episode.durationSec,
            cid = episode.cid,
            tname = "课程",
            pages = emptyList(),
            episodes = emptyList(),
            epId = episode.epId,
            seasonId = course.seasonId,
            pugv = true,
        ),
    )
}