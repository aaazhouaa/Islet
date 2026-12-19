package app.islet.client.infra.bili

import app.islet.client.core.model.vote.VoteInfo
import app.islet.client.infra.bili.mapper.mapVoteInfo
import app.islet.client.infra.bili.BILI_API as API
import app.islet.client.infra.bili.BILI_UA as UA
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val voteReferer = "https://t.bilibili.com/"

/** 投票详情：未登录也能看选项，`my_votes` 为空。 */
internal suspend fun BiliApiContext.voteDetail(voteId: Long): VoteInfo = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/vote/vote_info",
        mapOf("vote_id" to voteId.toString()),
        referer = voteReferer,
    )
    mapVoteInfo(data)
}

/**
 * 参与投票：csrf 放 URL、正文是 JSON（form 会失败）。
 * status=0 为公开投票；只提交选中的 opt_idx。
 */
internal suspend fun BiliApiContext.submitVote(voteId: Long, votes: List<Int>): VoteInfo = withContext(Dispatchers.IO) {
    ensureBuvid()
    val csrf = csrf
    val body = JSONObject()
        .put("vote_id", voteId)
        .put("voter_uid", mid)
        .put("votes", JSONArray(votes))
        .put("status", 0)
        .put("op_bit", 0)
        .put("dynamic_id", 0)
        .put("csrf", csrf)
        .put("csrf_token", csrf)
        .toString()
    val request = Request.Builder()
        .url("$API/x/vote/do_vote?csrf=$csrf")
        .header("User-Agent", UA)
        .header("Referer", voteReferer)
        .header("Origin", "https://t.bilibili.com")
        .header("Content-Type", "application/json")
        .post(body.toRequestBody("application/json".toMediaTypeOrNull()))
        .build()
    http.await(request).use { response ->
        val text = response.body?.string().orEmpty()
        if (text.isBlank()) throw BiliException(-1, "服务器返回为空")
        val json = JSONObject(text)
        val code = json.optInt("code", 0)
        if (code != 0) throw BiliException(code, apiMessage(code, json.optString("message")))
        val data = json.optJSONObject("data") ?: JSONObject()
        mapVoteInfo(data)
    }
}