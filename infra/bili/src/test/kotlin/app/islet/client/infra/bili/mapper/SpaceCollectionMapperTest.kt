package app.islet.client.infra.bili.mapper

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceCollectionMapperTest {
    private val json = JSONObject(
        """
        {"archives":[
          {"aid":311606079,"bvid":"BV1XN411K7g9","duration":261,"pic":"http://i2.hdslb.com/a.jpg",
           "pubdate":1679651747,"title":"合集第一集","stat":{"view":15319,"danmaku":23}},
          {"aid":311606080,"bvid":"BV1XN411K7g8","duration":120,"pic":"http://i2.hdslb.com/b.jpg",
           "pubdate":1679651748,"title":"合集第二集","stat":{"view":100,"danmaku":2}}
        ],
         "meta":{"season_id":1227671,"mid":37737161,"name":"合集标题","cover":"cover.jpg","description":"简介","total":3},
         "page":{"page_num":1,"page_size":2,"total":3}}
        """.trimIndent(),
    )

    @Test
    fun mapsMetaAndArchives() {
        val page = mapSpaceCollectionPage(json, pageSize = 2)
        assertEquals(1227671L, page.meta.seasonId)
        assertEquals(37737161L, page.meta.mid)
        assertEquals("合集标题", page.meta.title)
        assertEquals("简介", page.meta.description)
        assertEquals(3, page.meta.total)
        assertEquals(2, page.videos.size)
        assertEquals("BV1XN411K7g9", page.videos[0].bvid)
        assertEquals(15319L, page.videos[0].play)
        assertEquals(261, page.videos[0].duration)
        assertTrue(page.hasMore)
    }

    @Test
    fun lastPageStopsLoading() {
        val page = mapSpaceCollectionPage(json, pageSize = 10)
        assertFalse(page.hasMore)
    }
}