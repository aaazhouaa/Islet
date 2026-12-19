package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.collection.SpaceCollectionMeta
import app.islet.client.core.model.collection.SpaceCollectionPage
import org.json.JSONObject

/** `/x/polymer/web-space/seasons_archives_list` 的 `data`：复用空间合集 mapper 的视频部分。 */
internal fun mapSpaceCollectionPage(data: JSONObject, pageSize: Int): SpaceCollectionPage {
    val metaJson = data.optJSONObject("meta")
    val page = data.optJSONObject("page")
    val mid = metaJson?.l("mid") ?: 0L
    val total = metaJson?.optInt("total", 0) ?: page?.optInt("total", 0) ?: 0
    val pageNum = page?.optInt("page_num", 1) ?: 1
    return SpaceCollectionPage(
        meta = SpaceCollectionMeta(
            seasonId = metaJson?.l("season_id") ?: 0L,
            mid = mid,
            title = metaJson?.s("name").orEmpty().ifBlank { metaJson?.s("title").orEmpty() },
            cover = metaJson?.s("cover").orEmpty(),
            description = metaJson?.s("description").orEmpty(),
            total = total,
        ),
        videos = mapSpaceArchives(data, mid),
        hasMore = total > 0 && pageNum * pageSize < total,
    )
}