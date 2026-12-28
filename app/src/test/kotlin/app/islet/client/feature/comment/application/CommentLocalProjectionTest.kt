package app.islet.client.feature.comment.application

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentLocalProjectionTest {
    @Test fun localCommentKeepsUploadedPictures() {
        val item = localCommentItem(
            rpid = 1L,
            text = "看这张图",
            profile = null,
            oid = 2L,
            root = 0L,
            parent = 0L,
            nowMs = 1000L,
            pictures = listOf("https://i0.hdslb.com/a.jpg"),
        )
        assertEquals(listOf("https://i0.hdslb.com/a.jpg"), item.pictures)
    }

    @Test fun pictureUrlsAreParsedFromPayload() {
        val payload = """[{"img_src":"https://i0.hdslb.com/a.jpg","img_width":100,"img_height":80},""" +
            """{"url":"https://i0.hdslb.com/b.jpg"},{"img_src":""}]"""
        assertEquals(
            listOf("https://i0.hdslb.com/a.jpg", "https://i0.hdslb.com/b.jpg"),
            commentPictureUrls(payload),
        )
        assertTrue(commentPictureUrls(null).isEmpty())
        assertTrue(commentPictureUrls("not json").isEmpty())
    }
}
