package app.islet.client.infra.bili

import android.net.Uri
import app.islet.client.core.domain.CommentImageRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray

class BiliCommentImageRepository(private val uploadImage: suspend (String) -> String?) : CommentImageRepository {
    constructor(backend: BiliBackend) : this({ reference -> backend.uploadCommentImage(Uri.parse(reference)) })

    override suspend fun upload(references: List<String>) = biliOutcome {
        if (references.isEmpty()) return@biliOutcome null
        // 和 PiliPlus 一样并行上传；任一张失败整批作废，不发半截带图评论。
        val parts = coroutineScope { references.map { async { uploadImage(it) } }.awaitAll() }
        val array = JSONArray()
        for (part in parts) {
            if (part == null) return@biliOutcome null
            val single = JSONArray(part)
            for (i in 0 until single.length()) array.put(single.get(i))
        }
        array.toString()
    }
}
