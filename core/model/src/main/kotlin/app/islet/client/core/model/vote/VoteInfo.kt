package app.islet.client.core.model.vote

/** 动态/评论里的投票。 */
data class VoteInfo(
    val voteId: Long,
    val title: String,
    val desc: String = "",
    val choiceCnt: Int = 1,
    val endTime: Long = 0L,
    val status: Int = 0,
    val joinNum: Long = 0L,
    val publisherName: String = "",
    val publisherFace: String = "",
    val options: List<VoteOption> = emptyList(),
    /** 当前账号已选的 opt_idx；空表示未投票。 */
    val myVotes: Set<Int> = emptySet(),
)

data class VoteOption(
    val optIdx: Int,
    val desc: String,
    val count: Long = 0L,
    val image: String = "",
)