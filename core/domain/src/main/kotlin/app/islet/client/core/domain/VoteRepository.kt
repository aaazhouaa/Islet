package app.islet.client.core.domain

import app.islet.client.core.common.Outcome
import app.islet.client.core.model.vote.VoteInfo

interface VoteRepository {
    suspend fun detail(voteId: Long): Outcome<VoteInfo>
    suspend fun submit(voteId: Long, votes: List<Int>): Outcome<VoteInfo>
}