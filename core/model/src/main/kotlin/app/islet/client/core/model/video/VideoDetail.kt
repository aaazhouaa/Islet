package app.islet.client.core.model.video

data class VideoDetail(
    val bvid: String,
    val aid: Long,
    val title: String,
    val cover: String,
    val desc: String,
    val owner: VideoDetailOwner,
    val counts: VideoDetailCounts,
    val info: VideoDetailInfo,
    val interaction: VideoDetailInteraction = VideoDetailInteraction(),
) {
    val ownerName get() = owner.ownerName
    val ownerFace get() = owner.ownerFace
    val ownerMid get() = owner.ownerMid
    val ownerSign get() = owner.ownerSign
    val play get() = counts.play
    val danmaku get() = counts.danmaku
    val like get() = counts.like
    val coin get() = counts.coin
    val favorite get() = counts.favorite
    val share get() = counts.share
    val reply get() = counts.reply
    val pubdate get() = info.pubdate
    val duration get() = info.duration
    val cid get() = info.cid
    val tname get() = info.tname
    val pages get() = info.pages
    val episodes get() = info.episodes
    val seasonTitle get() = info.seasonTitle
    /** 1 = 原创，2 = 转载；接口缺失时为 0。 */
    val copyright get() = info.copyright
    /** PGC 当前集 ID；普通稿件为 0。课程（PUGV）也用这个字段存课程课时 id。 */
    val epId get() = info.epId
    val seasonId get() = info.seasonId
    val isPugv get() = info.pugv
    /** 番剧/影视；课程虽然也带 epId，但详情/播放/评论接口都不同。 */
    val isPgc get() = info.epId > 0L && !info.pugv
    /**
     * UGC 合集：带 season_id 且确实有多集。
     *
     * 番剧也有 season_id，但它走追番而不是合集订阅；本地「稍后再看」拼出来的合集没有 season_id。
     */
    val hasUgcSeason get() = !isPgc && info.seasonId > 0L && info.episodes.size > 1
    val isFollowed get() = interaction.isFollowed
    val liked get() = interaction.liked
    val coined get() = interaction.coined
    val favorited get() = interaction.favorited
}

data class VideoDetailOwner(
    val ownerName: String,
    val ownerFace: String,
    val ownerMid: Long,
    val ownerSign: String,
)

data class VideoDetailCounts(
    val play: Long,
    val danmaku: Long,
    val like: Long,
    val coin: Long,
    val favorite: Long,
    val share: Long,
    val reply: Long,
)

data class VideoDetailInfo(
    val pubdate: Long,
    val duration: Int,
    val cid: Long,
    val tname: String,
    val pages: List<VideoPage>,
    /** 该视频所属 UGC 合集的全部单集（没有合集时为空）。 */
    val episodes: List<VideoEpisode> = emptyList(),
    /** UGC 合集标题（没有合集时为空）。 */
    val seasonTitle: String = "",
    /** 1 = 原创，2 = 转载；老缓存/缺失时为 0。 */
    val copyright: Int = 0,
    /** PGC 当前集 ID；普通稿件为 0。课程（PUGV）也用这个字段存课程课时 id。 */
    val epId: Long = 0L,
    /** PGC 所属 season_id；普通稿件为 0。 */
    val seasonId: Long = 0L,
    /** 课程（PUGV）：详情与播放走 `/pugv`、评论 type=33，不能按番剧处理。 */
    val pugv: Boolean = false,
)

data class VideoDetailInteraction(
    val isFollowed: Boolean = false,
    val liked: Boolean = false,
    val coined: Boolean = false,
    val favorited: Boolean = false,
)
