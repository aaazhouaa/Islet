package app.islet.client.core.domain

import app.islet.client.core.model.feed.FeedAttachments
import app.islet.client.core.model.feed.FeedCounts
import app.islet.client.core.model.feed.FeedItem
import app.islet.client.core.model.feed.FeedItemAuthor
import app.islet.client.core.model.video.VideoItem
import app.islet.client.core.model.video.VideoItemExtras
import org.junit.Assert.assertEquals
import org.junit.Test

class ChargeVideoFilterTest {
    private fun video(bvid: String, charge: Boolean) = VideoItem(
        bvid = bvid, aid = 0, title = bvid, cover = "", ownerName = "", ownerFace = "",
        ownerMid = 0, play = 0, danmaku = 0, duration = 0, pubdate = 0,
        extras = VideoItemExtras(isCharge = charge),
    )

    private fun feed(id: String, charge: Boolean) = FeedItem(
        id = id, author = FeedItemAuthor("", "", 0), time = "", text = "", images = emptyList(),
        video = null, counts = FeedCounts(0, 0, 0), attachments = FeedAttachments(isCharge = charge),
    )

    @Test fun removesChargeVideoItemsOnlyWhenBlocked() {
        val items = listOf(video("a", false), video("b", true), video("c", false))
        assertEquals(items, items.withoutChargeVideos(blocked = false))
        assertEquals(listOf("a", "c"), items.withoutChargeVideos(blocked = true).map { it.bvid })
    }

    @Test fun removesChargeFeedItemsOnlyWhenBlocked() {
        val items = listOf(feed("a", false), feed("b", true))
        assertEquals(items, items.withoutChargeVideos(blocked = false))
        assertEquals(listOf("a"), items.withoutChargeVideos(blocked = true).map { it.id })
    }
}
