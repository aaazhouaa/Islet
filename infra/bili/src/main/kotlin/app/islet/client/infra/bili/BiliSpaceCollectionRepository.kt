package app.islet.client.infra.bili

import app.islet.client.core.domain.SpaceCollectionRepository
import app.islet.client.core.model.collection.SpaceCollectionPage

class BiliSpaceCollectionRepository(
    private val loadPage: suspend (Long, Long, Int) -> SpaceCollectionPage,
) : SpaceCollectionRepository {
    override suspend fun page(mid: Long, seasonId: Long, page: Int) =
        biliOutcome { loadPage(mid, seasonId, page) }
}