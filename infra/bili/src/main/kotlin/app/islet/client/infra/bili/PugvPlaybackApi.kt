package app.islet.client.infra.bili

import app.islet.client.core.model.video.PlayInfo
import app.islet.client.core.model.video.VideoDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val pugvPlayReferer = "https://www.bilibili.com/cheese/play/"

/**
 * 课程播放地址：`biz_type=pugv` 的 ogv 接口（带 WBI 签名），失败再退课程专用接口。
 * 返回信封与番剧不同：ogv 把播放数据放在 `data.video_info`，pugv 接口则直接平铺在 `data`。
 */
internal suspend fun BiliApiContext.pugvPlayInfo(
    detail: VideoDetail,
    preferredQuality: Int,
    cid: Long = detail.cid,
    durationSec: Int = detail.duration,
    codecPreference: String = "auto",
    cdnService: String = "base",
): PlayInfo = withContext(Dispatchers.IO) {
    val params = mapOf(
        "avid" to detail.aid.toString(),
        "ep_id" to detail.epId.toString(),
        "season_id" to detail.seasonId.toString(),
        "cid" to cid.toString(),
        "qn" to "127",
        "fnval" to "4048",
        "fnver" to "0",
        "fourk" to "1",
        "biz_type" to "pugv",
        "scene" to "normal",
        "from_client" to "BROWSER",
        "drm_tech_type" to "0",
        "app_id" to "100",
    )
    val referer = "$pugvPlayReferer${detail.seasonId}"
    val root = pugvPlayEnvelope("/ogv/player/playview", params, referer, signed = true)
        ?: pugvPlayEnvelope("/pugv/player/web/playurl", params, referer, signed = false)
        ?: throw BiliException(-404, "课程播放地址缺失")
    val data = root.optJSONObject("data")
        ?: throw BiliException(root.optInt("code", 0), "课程播放地址缺失")
    val playData = data.optJSONObject("video_info") ?: data
    parsePlayInfo(playData, preferredQuality, detail, durationSec, codecPreference, cdnService)
}

private suspend fun BiliApiContext.pugvPlayEnvelope(
    path: String, params: Map<String, String>, referer: String, signed: Boolean,
): JSONObject? {
    val root = cancellableCatching { rawRequest(path, params, signed = signed, referer = referer) }.getOrNull()
        ?: return null
    return root.takeIf { it.optInt("code", 0) == 0 }
}