package app.islet.client.core.domain

import app.islet.client.core.model.video.VideoDetail

/**
 * 视频页评论区身份。
 *
 * 普通稿件与番剧/影视用**当前集的 aid** + type=1（2026-11-19 实测：把 PGC 的
 * `ep_id` 直接当 oid 请求 `/x/v2/reply/main` 会返回 0 条，必须用该集的 aid）。
 * 课程（PUGV）相反：与 PiliPlus 的 `oid = isPugv ? epId : aid` 一致，用课程课时 id + type=33。
 * 换集时 aid/epId 会变化，视频页把 oid 放进 key，评论区自动重建。
 */
data class VideoCommentTarget(val oid: String, val type: Int)

fun videoCommentTarget(detail: VideoDetail): VideoCommentTarget =
    if (detail.isPugv) VideoCommentTarget(detail.epId.toString(), 33)
    else VideoCommentTarget(detail.aid.toString(), 1)
