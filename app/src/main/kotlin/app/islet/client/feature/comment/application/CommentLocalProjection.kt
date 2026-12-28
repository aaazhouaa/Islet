package app.islet.client.feature.comment.application
import app.islet.client.core.model.comment.CommentExtras
import app.islet.client.core.model.comment.CommentItem
import app.islet.client.core.model.comment.CommentMention
import app.islet.client.core.model.user.UserProfile
import org.json.JSONArray

/**
 * 本地乐观评论/回复的唯一构造点。
 *
 * 主评论区和楼中楼在发送成功后都要先显示一条本地条目；字段一旦两边各写一份，
 * 迟早会出现头像、父级或 rpid 兜底规则不一致，所以统一放在这里。
 */
internal fun localCommentItem(
    rpid: Long,
    text: String,
    profile: UserProfile?,
    oid: Long,
    root: Long,
    parent: Long,
    nowMs: Long,
    /** 回复楼里某人时，本地条目也要带上提及，否则刚发出去的 @ 点不开。 */
    mentions: List<CommentMention> = emptyList(),
    /** 刚发出的带图评论：上传得到的图片地址，本地条目也要带上，否则发完看不到图。 */
    pictures: List<String> = emptyList(),
): CommentItem = CommentItem(
    rpid = if (rpid > 0) rpid else nowMs,
    uname = profile?.name ?: "我",
    avatar = profile?.face.orEmpty(),
    message = text,
    like = 0,
    ctime = nowMs / 1000,
    level = profile?.level ?: 0,
    replyCount = 0,
    isUp = false,
    isTop = false,
    extras = CommentExtras(
        mid = profile?.mid ?: 0L,
        oid = oid,
        root = root,
        parent = parent,
        pictures = pictures,
        mentions = mentions,
    ),
)

/** 把发送评论的 pictures JSON 数组（img_src/img_width/...）还原成图片地址列表。 */
internal fun commentPictureUrls(payload: String?): List<String> {
    if (payload.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(payload)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            item.optString("img_src").ifBlank { item.optString("url") }.takeIf { it.isNotBlank() }
        }
    }.getOrDefault(emptyList())
}

/** 本地回复追加在已有预览之后，重复 rpid 只显示一次。 */
internal fun mergePreviewReplies(
    server: List<CommentItem>,
    local: List<CommentItem>,
): List<CommentItem> = (server + local).distinctBy { it.rpid }
