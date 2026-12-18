package app.islet.client.ui
import app.islet.client.core.model.comment.CommentItem

/**
 * 楼中楼展示顺序：服务端回复保持原顺序，本地刚发出的回复插到它回复的那条下面。
 * 回复根评论时父级不在回复列表里，追加到列表末尾。
 */
internal fun mergeThreadReplies(
    server: List<CommentItem>,
    local: List<CommentItem>,
    deleted: Set<Long>,
): List<CommentItem> {
    if (local.isEmpty()) return if (deleted.isEmpty()) server else server.filterNot { it.rpid in deleted }
    val localIds = local.mapTo(HashSet()) { it.rpid }
    val merged = server.filterNot { it.rpid in deleted || it.rpid in localIds }.toMutableList()
    local.filterNot { it.rpid in deleted }.forEach { reply ->
        if (merged.any { it.rpid == reply.rpid }) return@forEach
        val parentIndex = merged.indexOfFirst { it.rpid == reply.parent }
        if (parentIndex >= 0) merged.add(parentIndex + 1, reply) else merged.add(reply)
    }
    return merged
}

/**
 * 「查看对话」只留目标回复所在的那条对话链。
 *
 * 接口给的是整楼平铺回复，按 parent 逆推祖先链时，只要链上中间某条回复没被当前分页
 * 加载到（byId 查不到），逆推就会断掉、退化成只剩目标一条——线上「查看对话只显示一条回复」的根因。
 * dialog 是同一对话链共享的锚点，按它聚合兄弟/后代不依赖链是否完整，缺中间那条也不影响。
 */
internal fun dialogueReplies(replies: List<CommentItem>, target: CommentItem): List<CommentItem> {
    val byId = replies.associateBy { it.rpid }
    val targetAnchor = anchorOf(byId[target.rpid] ?: target, byId)
    // 保持服务端原顺序（本地回复已在 mergeThreadReplies 里插好位置），只按锚点过滤。
    val result = LinkedHashMap<Long, CommentItem>()
    replies.forEach { reply ->
        if (anchorOf(reply, byId) == targetAnchor) result[reply.rpid] = reply
    }
    // 分页截断时同锚点回复可能一条都没加载到，至少保留目标，避免抽屉空白。
    result.putIfAbsent(target.rpid, byId[target.rpid] ?: target)
    return result.values.toList()
}

/**
 * 对话链锚点：dialog > 0 时直接可用；否则沿 parent 上溯到直接回复楼主的那条。
 * 本地刚发出的回复、旧缓存等来源没有 dialog，只能这样推算；
 * 上溯途中父级不在本页时，把该父级当作锚点（它才是这条链的起点，只是没加载到）。
 */
private fun anchorOf(reply: CommentItem, byId: Map<Long, CommentItem>): Long {
    if (reply.dialog > 0L) return reply.dialog
    val seen = HashSet<Long>()
    var current = reply
    while (seen.add(current.rpid)) {
        val parent = current.parent
        if (parent <= 0L || parent == current.root) return current.rpid
        current = byId[parent] ?: return parent
    }
    // parent 成环（脏数据）时兜底成当前这条，避免死循环。
    return current.rpid
}
