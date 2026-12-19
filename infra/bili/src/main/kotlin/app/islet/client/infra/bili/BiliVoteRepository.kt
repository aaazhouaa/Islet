package app.islet.client.infra.bili

import app.islet.client.core.domain.VoteRepository
import app.islet.client.core.model.vote.VoteInfo

class BiliVoteRepository(
    private val loadDetail: suspend (Long) -> VoteInfo,
    private val sendVote: suspend (Long, List<Int>) -> VoteInfo,
) : VoteRepository {
    override suspend fun detail(voteId: Long) = biliOutcome { loadDetail(voteId) }
    override suspend fun submit(voteId: Long, votes: List<Int>) = biliOutcome { sendVote(voteId, votes) }
}