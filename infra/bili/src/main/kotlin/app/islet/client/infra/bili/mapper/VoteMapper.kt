package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.vote.VoteInfo
import app.islet.client.core.model.vote.VoteOption
import org.json.JSONObject

/** `/x/vote/vote_info`：正文在 `data.vote_info`，本人选择在 `data.my_votes`。 */
internal fun mapVoteInfo(data: JSONObject): VoteInfo {
    val info = data.optJSONObject("vote_info") ?: data
    val myVotes = (data.optJSONArray("my_votes") ?: info.optJSONArray("my_votes"))?.let { array ->
        (0 until array.length()).mapNotNull { index -> array.optInt(index, 0).takeIf { it > 0 } }
    }.orEmpty().toSet()
    val options = info.optJSONArray("options")?.objects().orEmpty().map { option ->
        VoteOption(
            optIdx = option.optInt("opt_idx", 0),
            desc = option.s("opt_desc"),
            count = option.l("cnt"),
            image = option.s("img_url"),
        )
    }
    return VoteInfo(
        voteId = info.l("vote_id"),
        title = info.s("title"),
        desc = info.s("desc"),
        choiceCnt = info.optInt("choice_cnt", 1).coerceAtLeast(1),
        endTime = info.l("end_time"),
        status = info.optInt("status", 0),
        joinNum = info.l("join_num").takeIf { it > 0L } ?: options.sumOf { it.count },
        publisherName = info.s("name"),
        publisherFace = info.s("face"),
        options = options,
        myVotes = myVotes,
    )
}