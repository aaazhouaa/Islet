package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.comment.*
import app.islet.client.infra.bili.biliImage as image
import app.islet.client.infra.bili.biliAvatar as avatar
import org.json.JSONObject

internal fun mapCommentPage(data: JSONObject, page: Int, upMid: Long, includeTop: Boolean = true): CommentPage {
    val list = mutableListOf<CommentItem>()
    if (includeTop) data.optJSONArray("top")?.objects()?.forEach { list += parseComment(it, upMid, true) }
    data.optJSONArray("replies")?.objects()?.forEach { list += parseComment(it, upMid, false) }
    val pageData = data.optJSONObject("page")
    val count = pageData?.optInt("count") ?: 0
    return CommentPage(
        items = list.distinctBy { it.rpid },
        page = page,
        isEnd = page >= count,
        total = pageData?.optInt("acount") ?: 0,
    )
}

/** 新版主评论列表（`/x/v2/reply/wbi/main`）：top 是对象（admin/upper），分页靠 cursor.next_offset。 */
internal fun mapCommentMainPage(data: JSONObject, page: Int, upMid: Long): CommentPage {
    val list = mutableListOf<CommentItem>()
    val top = data.optJSONObject("top")
    top?.optJSONObject("admin")?.let { list += parseComment(it, upMid, true) }
    top?.optJSONObject("upper")?.let { list += parseComment(it, upMid, true) }
    data.optJSONArray("top_replies")?.objects()?.forEach { list += parseComment(it, upMid, true) }
    data.optJSONArray("replies")?.objects()?.forEach { list += parseComment(it, upMid, false) }
    val cursor = data.optJSONObject("cursor")
    return CommentPage(
        items = list.distinctBy { it.rpid },
        page = page,
        isEnd = cursor?.optBoolean("is_end", false) ?: true,
        total = cursor?.optInt("all_count") ?: 0,
        nextOffset = cursor?.optJSONObject("pagination_reply")?.optString("next_offset").orEmpty(),
    )
}
