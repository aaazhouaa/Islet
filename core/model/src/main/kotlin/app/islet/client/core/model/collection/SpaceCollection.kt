package app.islet.client.core.model.collection

import app.islet.client.core.model.video.VideoItem

/** 空间合集（video season）的元信息与一页视频。 */
data class SpaceCollectionMeta(
    val seasonId: Long,
    val mid: Long,
    val title: String,
    val cover: String = "",
    val description: String = "",
    val total: Int = 0,
)

data class SpaceCollectionPage(
    val meta: SpaceCollectionMeta,
    val videos: List<VideoItem>,
    val hasMore: Boolean,
)