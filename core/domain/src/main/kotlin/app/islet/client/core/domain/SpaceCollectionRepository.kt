package app.islet.client.core.domain

import app.islet.client.core.common.Outcome
import app.islet.client.core.model.collection.SpaceCollectionPage

interface SpaceCollectionRepository {
    suspend fun page(mid: Long, seasonId: Long, page: Int): Outcome<SpaceCollectionPage>
}