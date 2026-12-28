package app.islet.client.infra.bili

import app.islet.client.core.common.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class BiliCommentImageRepositoryTest {
    @Test fun uploadForwardsReferencesInOrderAndMergesPicturesArray() = runBlocking {
        val received = mutableListOf<String>()
        val repository = BiliCommentImageRepository { reference ->
            received += reference
            """[{"img_src":"https://img/$reference","img_width":1,"img_height":1}]"""
        }
        val result = repository.upload(listOf("content://picker/图片%20a", "content://picker/b"))
        val array = JSONArray((result as Outcome.Success).value)
        assertEquals(setOf("content://picker/图片%20a", "content://picker/b"), received.toSet())
        assertEquals(2, array.length())
        assertEquals("https://img/content://picker/图片%20a", array.getJSONObject(0).getString("img_src"))
        assertEquals("https://img/content://picker/b", array.getJSONObject(1).getString("img_src"))
    }

    @Test fun emptyReferencesHaveNoPayloadAndAnyFailureFailsWholeBatch() = runBlocking {
        assertEquals(Outcome.Success(null), BiliCommentImageRepository { "[]" }.upload(emptyList()))
        val nullPart = BiliCommentImageRepository { reference -> if (reference == "two") null else "[]" }
        assertEquals(Outcome.Success(null), nullPart.upload(listOf("one", "two")))
        assertTrue(BiliCommentImageRepository { error("offline") }.upload(listOf("one")) is Outcome.Failure)
    }

    @Test fun cancellationPropagates() = runBlocking {
        try {
            BiliCommentImageRepository { throw CancellationException("leave") }.upload(listOf("one"))
            fail("取消必须传播")
        } catch (cancel: CancellationException) { assertEquals("leave", cancel.message) }
    }
}
