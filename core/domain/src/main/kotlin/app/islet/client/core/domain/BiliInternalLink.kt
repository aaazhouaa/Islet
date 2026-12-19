package app.islet.client.core.domain

/**
 * B 站站内链接 → App 内跳转目标。
 *
 * 覆盖当前 App 能凭 URL 直接打开的页面：视频（BV/av/短链由既有解析处理）、用户空间、
 * 关系页（关注/粉丝）、直播间、番剧、动态/opus、评论定位、搜索、收藏夹。
 * 动态正文与专栏正文等仍依赖接口返回的数据，只能先拿到 id 再各自打开。
 */
sealed interface BiliInternalLink {
    data class Video(val bvid: String) : BiliInternalLink
    data class Space(val mid: Long) : BiliInternalLink
    /** 关注/粉丝列表：fans=false 是关注，true 是粉丝；其它关系类型都回落到空间主页。 */
    data class Relation(val mid: Long, val fans: Boolean) : BiliInternalLink
    data class Live(val roomId: Long) : BiliInternalLink
    /** 番剧/影视：`bangumi/play/ss{seasonId}` 或 `bangumi/play/ep{epId}`；没有季号时 seasonId 为 0。 */
    data class Bangumi(val seasonId: Long, val epId: Long) : BiliInternalLink
    /** 动态：id 是动态 id 字符串（FeedItem.id），需要一次详情请求才能打开。 */
    data class Dynamic(val id: String) : BiliInternalLink
    data class Search(val keyword: String) : BiliInternalLink
    /** 收藏夹：media_id 就是收藏夹 id。 */
    data class FavFolder(val mediaId: Long) : BiliInternalLink
    /** 评论 h5 深链：pageType=1 用 aid=oid，动态用 11/17；targetRpid 为 0 表示只定位根评论。 */
    data class CommentAnchor(
        val oid: Long, val pageType: Int, val rootRpid: Long, val targetRpid: Long,
    ) : BiliInternalLink
    /** 专栏/图文：read/cv{id}、note-app?cvid= 与评论 h5 的 pageType=12。 */
    data class Article(
        val cvid: Long, val commentRoot: Long = 0L, val commentTarget: Long = 0L,
    ) : BiliInternalLink
    /** 课程（PUGV）：`cheese/play/ss{seasonId}` 或 `cheese/play/ep{epId}`。 */
    data class Course(val seasonId: Long, val epId: Long) : BiliInternalLink
    /** 空间合集（season）：`space.bilibili.com/{mid}/lists/{sid}` 或 `channel/collectiondetail?sid=`。 */
    data class SpaceCollection(val mid: Long, val seasonId: Long) : BiliInternalLink
    /** 动态/评论里的投票：`vote/h5/index?vote_id=`。 */
    data class Vote(val voteId: Long) : BiliInternalLink
}

/** 只在 B 站主域名下识别，避免把 `bilibili.com.evil.com` 之类误判成站内。 */
private val biliHostPattern = Regex(
    "(?i)^(?:https?:)?//(?:(?:www|m|space|live|t|search)\\.)?bilibili\\.com(?:/|$)",
)

private val spaceMidRegex = Regex("(?i)^https?://space\\.bilibili\\.com/(\\d+)")
private val spaceMidAltRegex = Regex("(?i)^https?://(?:www\\.)?bilibili\\.com/space/(\\d+)")
private val spaceRelationRegex = Regex("(?i)^https?://space\\.bilibili\\.com/(\\d+)/relation/([a-z]+)")
private val spaceFollowH5Regex = Regex("(?i)^https?://space\\.bilibili\\.com/h5/follow(?:[/?#]|$)")
private val liveRoomRegex = Regex("(?i)^https?://live\\.bilibili\\.com/(?:h5/)?(\\d+)")
private val bangumiSsRegex = Regex("(?i)^https?://(?:www\\.)?bilibili\\.com/bangumi/play/ss(\\d+)")
private val bangumiEpRegex = Regex("(?i)^https?://(?:www\\.)?bilibili\\.com/bangumi/play/ep(\\d+)")
private val dynamicPathRegex = Regex("(?i)^https?://t\\.bilibili\\.com/(\\d+)(?:[/?#]|$)")
private val opusPathRegex = Regex(
    "(?i)^https?://(?:(?:www|m|t)\\.)?bilibili\\.com/(?:opus|dynamic)/(\\d+)(?:[/?#]|$)",
)
private val commentH5Regex = Regex("(?i)^https?://(?:(?:www|m)\\.)?bilibili\\.com/h5/comment/sub(?:[/?#]|$)")
private val articleCvRegex = Regex("(?i)^https?://(?:(?:www|m)\\.)?bilibili\\.com/read/cv(\\d+)")
private val noteAppRegex = Regex("(?i)^https?://(?:(?:www|m)\\.)?bilibili\\.com/(?:note|note-app)/(?:view/?)?(?:[/?#]|$)")
private val cheesePlayRegex = Regex("(?i)^https?://(?:www\\.)?bilibili\\.com/cheese/play/(ss|ep)(\\d+)")
private val spaceListsRegex = Regex("(?i)^https?://space\\.bilibili\\.com/(\\d+)/lists/(\\d+)")
private val spaceCollectionDetailRegex = Regex(
    "(?i)^https?://space\\.bilibili\\.com/(\\d+)/channel/collectiondetail\\?(?:.*?&)?sid=(\\d+)",
)
private val voteH5Regex = Regex("(?i)^https?://(?:(?:t|www|m)\\.)?bilibili\\.com/(?:h5/)?vote(?:[/?#]|$)")
private val searchHostRegex = Regex("(?i)^https?://search\\.bilibili\\.com(?:[/?#]|$)")
private val favFolderRegex = Regex(
    "(?i)^https?://(?:(?:www|m)\\.)?bilibili\\.com/medialist/(?:play/|detail/)?(?:ml)?(\\d+)",
)

/**
 * 把一条 URL 解析成 App 内跳转目标；不是可打开的站内页面时返回 null（调用方改用外部浏览器）。
 *
 * 视频链接复用既有规则：[directVideoBvid] 识别 BV，`av` 号返回 null（还需一次网络换算，
 * 保留原来的外部打开行为，避免在文本渲染层引入异步请求）。
 * 动态正文与专栏正文没有只凭 URL 就能构造的页面，只能先拿到 id 再各自打开。
 */
fun biliInternalLink(url: String): BiliInternalLink? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return null

    // 视频直链（含短链）先交给既有规则；短链需要网络重定向，仍按外部打开处理。
    directVideoBvid(trimmed)?.let { return BiliInternalLink.Video(it) }

    val normalized = normalized(trimmed)
    if (!biliHostPattern.containsMatchIn(normalized)) return null

    dynamicPathRegex.find(normalized)?.groupValues?.getOrNull(1)?.let {
        return BiliInternalLink.Dynamic(it)
    }
    opusPathRegex.find(normalized)?.groupValues?.getOrNull(1)?.let {
        return BiliInternalLink.Dynamic(it)
    }
    commentH5Anchor(normalized)?.let { anchor ->
        // 专栏评论 h5 没有视频/动态页可定位，直接进专栏页并带上楼层。
        if (anchor.pageType == 12) {
            return BiliInternalLink.Article(anchor.oid, anchor.rootRpid, anchor.targetRpid)
        }
        return BiliInternalLink.CommentAnchor(anchor.oid, anchor.pageType, anchor.rootRpid, anchor.targetRpid)
    }
    articleCvRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Article(it)
    }
    if (noteAppRegex.containsMatchIn(normalized)) {
        val cvid = queryParameter(normalized, "cvid")?.toLongOrNull()
        if (cvid != null && cvid > 0L) return BiliInternalLink.Article(cvid)
    }
    // 关系页必须先于通用空间规则：后者只取 mid，会把 /relation/fans 当成主页。
    spaceRelationRegex.find(normalized)?.let { match ->
        val mid = match.groupValues[1].toLongOrNull()
        val type = match.groupValues[2].lowercase()
        // 未知类型（如 relation/xxx）与 PiliPlus 一致回落到空间主页。
        if (mid != null && (type == "follow" || type == "fans" || type == "followed")) {
            return BiliInternalLink.Relation(mid, type == "fans")
        }
    }
    if (spaceFollowH5Regex.containsMatchIn(normalized)) {
        val mid = queryParameter(normalized, "mid")?.toLongOrNull() ?: return null
        val fans = queryParameter(normalized, "type").equals("fans", ignoreCase = true)
        return BiliInternalLink.Relation(mid, fans)
    }
    // 合集（type=season）先于通用空间规则；type=series 是旧版视频列表，暂按空间主页打开。
    spaceListsRegex.find(normalized)?.let { match ->
        val mid = match.groupValues[1].toLongOrNull()
        val seasonId = match.groupValues[2].toLongOrNull()
        val series = queryParameter(normalized, "type").equals("series", ignoreCase = true)
        if (mid != null && seasonId != null && !series) {
            return BiliInternalLink.SpaceCollection(mid, seasonId)
        }
    }
    spaceCollectionDetailRegex.find(normalized)?.let { match ->
        val mid = match.groupValues[1].toLongOrNull()
        val seasonId = match.groupValues[2].toLongOrNull()
        if (mid != null && seasonId != null) {
            return BiliInternalLink.SpaceCollection(mid, seasonId)
        }
    }
    if (voteH5Regex.containsMatchIn(normalized)) {
        val voteId = queryParameter(normalized, "vote_id")?.toLongOrNull()
        if (voteId != null && voteId > 0L) return BiliInternalLink.Vote(voteId)
    }
    spaceMidRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Space(it)
    }
    spaceMidAltRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Space(it)
    }
    liveRoomRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Live(it)
    }
    // 番剧：ss 直接带季号；ep 只有集号，季号交给详情页解析（seasonId = 0）。
    bangumiSsRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Bangumi(seasonId = it, epId = 0L)
    }
    bangumiEpRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.Bangumi(seasonId = 0L, epId = it)
    }
    cheesePlayRegex.find(normalized)?.let { match ->
        val id = match.groupValues[2].toLongOrNull()
        if (id != null) {
            return if (match.groupValues[1].equals("ss", ignoreCase = true)) {
                BiliInternalLink.Course(seasonId = id, epId = 0L)
            } else {
                BiliInternalLink.Course(seasonId = 0L, epId = id)
            }
        }
    }
    if (searchHostRegex.containsMatchIn(normalized)) {
        val keyword = queryParameter(normalized, "keyword")
            ?.let(::decodeQueryComponent)?.trim().orEmpty()
        if (keyword.isNotEmpty()) return BiliInternalLink.Search(keyword)
    }
    favFolderRegex.find(normalized)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
        return BiliInternalLink.FavFolder(it)
    }
    return null
}

/** 评论 h5 深链：`/h5/comment/sub?oid=&pageType=&root=&comment_secondary_id=`。 */
private data class CommentH5Anchor(val oid: Long, val pageType: Int, val rootRpid: Long, val targetRpid: Long)

private fun commentH5Anchor(url: String): CommentH5Anchor? {
    if (!commentH5Regex.containsMatchIn(url)) return null
    val oid = queryParameter(url, "oid")?.toLongOrNull() ?: return null
    val root = queryParameter(url, "root")?.toLongOrNull() ?: return null
    if (oid <= 0L || root <= 0L) return null
    val pageType = queryParameter(url, "pageType")?.toIntOrNull() ?: 1
    val target = queryParameter(url, "comment_secondary_id")?.toLongOrNull() ?: 0L
    return CommentH5Anchor(oid, pageType, root, target)
}

private fun queryParameter(url: String, name: String): String? {
    val query = url.substringAfter('?', "").substringBefore('#')
    if (query.isEmpty()) return null
    return query.split('&').firstNotNullOfOrNull { part ->
        val key = part.substringBefore('=')
        if (key == name) part.substringAfter('=', "") else null
    }
}

private fun decodeQueryComponent(value: String): String =
    runCatching { java.net.URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

private fun normalized(url: String): String = when {
    url.startsWith("//") -> "https:$url"
    url.startsWith("http", ignoreCase = true) -> url
    else -> "https://$url"
}