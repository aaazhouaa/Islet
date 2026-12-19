package app.islet.client.infra.bili

import app.islet.client.core.model.collection.SpaceCollectionPage
import app.islet.client.infra.bili.mapper.mapSpaceCollectionPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val spaceCollectionPageSize = 30

internal suspend fun BiliApiContext.spaceCollectionPage(
    mid: Long, seasonId: Long, page: Int,
): SpaceCollectionPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/polymer/web-space/seasons_archives_list",
        mapOf(
            "mid" to mid.toString(),
            "season_id" to seasonId.toString(),
            "page_num" to page.toString(),
            "page_size" to spaceCollectionPageSize.toString(),
            "sort_reverse" to "false",
        ),
        referer = "https://space.bilibili.com/$mid/channel/collectiondetail?sid=$seasonId",
    )
    mapSpaceCollectionPage(data, spaceCollectionPageSize)
}