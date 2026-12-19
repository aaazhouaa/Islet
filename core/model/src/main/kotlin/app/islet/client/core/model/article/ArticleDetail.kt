package app.islet.client.core.model.article

/** 专栏/图文详情：标题、作者、统计与按顺序渲染的正文块。 */
data class ArticleDetail(
    val id: Long,
    val title: String,
    val authorMid: Long = 0L,
    val authorName: String = "",
    val authorFace: String = "",
    val publishTime: Long = 0L,
    val summary: String = "",
    val banner: String = "",
    val view: Long = 0L,
    val reply: Long = 0L,
    val like: Long = 0L,
    val coin: Long = 0L,
    val favorite: Long = 0L,
    /** 与专栏绑定的动态 id：评论区与分享用；没有时为空串。 */
    val dynId: String = "",
    val blocks: List<ArticleBlock> = emptyList(),
)

sealed interface ArticleBlock {
    /** heading=0 是正文；1..3 是标题级别；quote 表示引用块。 */
    data class Paragraph(
        val runs: List<ArticleRun>, val heading: Int = 0, val quote: Boolean = false,
    ) : ArticleBlock

    /** 一组图片：style=1 是轮播，0 是普通插图。 */
    data class Images(val images: List<ArticleImage>, val style: Int = 0) : ArticleBlock
    data class Video(val bvid: String) : ArticleBlock
    /** 正文里插入的动态（opus）卡片：id 需要详情请求才能打开。 */
    data class Dynamic(val id: String) : ArticleBlock
    data class Article(val cvid: Long) : ArticleBlock
    data class Vote(val voteId: Long) : ArticleBlock
    data class Code(val text: String, val lang: String = "") : ArticleBlock
    data object Divider : ArticleBlock
}

data class ArticleImage(
    val url: String, val width: Double = 0.0, val height: Double = 0.0, val caption: String = "",
)

/** 行内片段：链接、加粗、斜体；同一样式的相邻片段在解析时已合并。 */
data class ArticleRun(
    val text: String, val link: String = "", val bold: Boolean = false, val italic: Boolean = false,
)