package app.islet.client.infra.bili

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CommentPicturePayloadTest {
    @Test fun uploadBfsDataBecomesPicturesArrayWithResponseSize() {
        val data = JSONObject(
            """{"image_url":"http://i0.hdslb.com/bfs/new_dyn/abc.png","image_width":96,"image_height":80,"img_size":3.875}""",
        )
        val array = JSONArray(commentPicturePayload(data, fallbackWidth = 10, fallbackHeight = 20))
        assertEquals(1, array.length())
        val picture = array.getJSONObject(0)
        assertEquals("http://i0.hdslb.com/bfs/new_dyn/abc.png", picture.getString("img_src"))
        assertEquals(96, picture.getInt("img_width"))
        assertEquals(80, picture.getInt("img_height"))
        assertEquals(3.875, picture.getDouble("img_size"), 0.0)
    }

    @Test fun missingDimensionsFallBackToLocalImageHeader() {
        val data = JSONObject("""{"image_url":"https://image"}""")
        val picture = JSONArray(commentPicturePayload(data, fallbackWidth = 120, fallbackHeight = 90)).getJSONObject(0)
        assertEquals(120, picture.getInt("img_width"))
        assertEquals(90, picture.getInt("img_height"))
        assertFalse(picture.has("img_size"))
    }

    @Test fun blankImageUrlHasNoPayload() {
        for (raw in listOf("""{}""", """{"image_url":" "}""")) {
            assertNull(commentPicturePayload(JSONObject(raw), 10, 20))
        }
    }
}
