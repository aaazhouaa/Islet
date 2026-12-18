package app.islet.client.core.domain

import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.VideoEpisode
import app.islet.client.core.model.video.VideoPage

/**
 * 前后台共用选集顺序。
 *
 * 多 P 稿件把自己的分 P 按合集里的位置插进季列表（合集条目只存第一 P 的 cid），
 * 这样播完最后一 P 的「下一项」就是合集里真正的下一集，而不是回到合集第一集。
 * 不在合集里的稿件仍按「分 P + 合集其余单集」拼接。
 */
fun videoPlaybackPages(detail: VideoDetail): List<VideoPage> {
    val episodes = detail.episodes.mapIndexed { index, episode ->
        VideoPage(episode.cid, index + 1, episode.title, episode.duration)
    }
    if (detail.pages.size > 1) {
        val anchor = seasonAnchor(detail)
        if (anchor < 0) return (detail.pages + episodes).distinctBy { it.cid }
        return episodes.take(anchor) + detail.pages + episodes.drop(anchor + 1)
    }
    if (episodes.size > 1) return episodes
    return detail.pages
}

/** 多 P 稿件在合集条目里的下标；-1 表示这个稿件不在这份合集的条目里。 */
private fun seasonAnchor(detail: VideoDetail): Int {
    if (detail.pages.size <= 1 || detail.episodes.size <= 1) return -1
    if (detail.bvid.isNotBlank()) {
        val byBvid = detail.episodes.indexOfFirst { it.bvid == detail.bvid }
        if (byBvid >= 0) return byBvid
    }
    return detail.episodes.indexOfFirst { it.cid == detail.pages.first().cid }
}

/**
 * 合集面板里当前集的下标：先按 cid 精确匹配，找不到再按 bvid 兜底。
 *
 * 合集条目的 cid 是该稿件第一 P 的 cid，正在播第 2 P 及以后时对不上；
 * 本地合集（稍后再看）缺 cid 时填的是占位值，同样只能靠 bvid 定位。
 * 返回 -1 表示当前稿件不在这个合集里。
 */
fun collectionEpisodeIndex(episodes: List<VideoEpisode>, currentCid: Long, currentBvid: String): Int {
    val byCid = episodes.indexOfFirst { it.cid == currentCid }
    if (byCid >= 0) return byCid
    if (currentBvid.isBlank()) return -1
    return episodes.indexOfFirst { it.bvid == currentBvid }
}

/**
 * 合集第一集在 [videoPlaybackPages] 结果里的下标，没有合集时返回 -1。
 *
 * 列表循环放到合集最后一集后要回到这里重新循环，所以起点不能靠分 P 数量去猜：
 * 单 P 视频的结果是纯合集列表，合集从第 0 项开始。
 */
fun collectionStartIndex(detail: VideoDetail): Int {
    if (detail.episodes.size <= 1) return -1
    if (detail.pages.size <= 1) return 0
    // 分 P 已按合集位置插好时，合集第一集就在列表开头（可能就是当前稿件的 P1）；
    // 不在合集里的多 P 稿件才是「分 P 之后」开集合集。
    if (seasonAnchor(detail) >= 0) return 0
    return videoPlaybackPages(detail).indexOfFirst { page ->
        detail.pages.none { it.cid == page.cid }
    }
}