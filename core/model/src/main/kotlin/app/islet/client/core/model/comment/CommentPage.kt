package app.islet.client.core.model.comment

data class CommentPage(
    val items: List<CommentItem>,
    val page: Int,
    val isEnd: Boolean,
    val total: Int,
    /** 下一页的分页游标（wbi/main 的 pagination_reply.next_offset）；空串表示无。 */
    val nextOffset: String = "",
)
