package app.islet.client.infra.bili.mapper

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoteMapperTest {
    @Test
    fun mapsVoteInfoAndOptions() {
        val data = JSONObject(
            """
            {"vote_info":{"vote_id":4947171,"title":"是否自愿开学","desc":"问卷调查:自愿开学",
              "choice_cnt":1,"end_time":1675177405,"status":4,
              "options":[{"opt_idx":1,"opt_desc":"自愿"},{"opt_idx":2,"opt_desc":"不自愿"}]}}
            """.trimIndent(),
        )
        val info = mapVoteInfo(data)
        assertEquals(4947171L, info.voteId)
        assertEquals("是否自愿开学", info.title)
        assertEquals("问卷调查:自愿开学", info.desc)
        assertEquals(1, info.choiceCnt)
        assertEquals(1675177405L, info.endTime)
        assertEquals(2, info.options.size)
        assertEquals(1, info.options[0].optIdx)
        assertEquals("自愿", info.options[0].desc)
        assertTrue(info.myVotes.isEmpty())
    }

    @Test
    fun mapsMyVotesFromRootOrVoteInfo() {
        val root = JSONObject("""{"vote_info":{"vote_id":1,"title":"t","options":[{"opt_idx":1,"opt_desc":"A"}]},"my_votes":[1]}""")
        assertEquals(setOf(1), mapVoteInfo(root).myVotes)

        val nested = JSONObject("""{"vote_info":{"vote_id":1,"title":"t","options":[],"my_votes":[2]}}""")
        assertEquals(setOf(2), mapVoteInfo(nested).myVotes)
    }
}