package app.islet.client.infra.bili

import app.islet.client.infra.bili.mapper.readVideoDetail
import app.islet.client.infra.bili.mapper.mapVideoDetail
import app.islet.client.core.domain.playbackCodecPriority
import app.islet.client.core.domain.playbackCodecMatches
import app.islet.client.core.domain.choosePlaybackVideo
import app.islet.client.core.domain.choosePlaybackAudio
import app.islet.client.core.model.video.VideoItemExtras
import android.content.Context
import android.net.Uri
import android.text.Html
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream
import kotlin.math.roundToInt
import app.islet.client.core.domain.*
import app.islet.client.core.model.video.*
import app.islet.client.core.model.comment.*
import app.islet.client.core.model.user.*
import app.islet.client.core.model.feed.*
import app.islet.client.core.model.message.*
import app.islet.client.core.model.library.*
import app.islet.client.infra.bili.mapper.*
import app.islet.client.infra.bili.BILI_API as API
import app.islet.client.infra.bili.BILI_APP_API as APP_API
import app.islet.client.infra.bili.BILI_APP_UA as APP_UA
import app.islet.client.infra.bili.BILI_APP as APP
import app.islet.client.infra.bili.BILI_APP_KEY as APP_KEY
import app.islet.client.infra.bili.BILI_APP_SEC as APP_SEC
import app.islet.client.infra.bili.BILI_TV_APP_KEY as TV_APP_KEY
import app.islet.client.infra.bili.BILI_TV_APP_SEC as TV_APP_SEC
import app.islet.client.infra.bili.BILI_APP_HEADERS as APP_HEADERS
import app.islet.client.infra.bili.BILI_PASSPORT as PASSPORT
import app.islet.client.infra.bili.BILI_VC as VC
import app.islet.client.infra.bili.BILI_UA as UA
import app.islet.client.infra.bili.encodeBiliParameter as encode
import app.islet.client.infra.bili.biliMd5 as md5
import app.islet.client.infra.bili.biliImage as image
import app.islet.client.infra.bili.biliAvatar as avatar
import app.islet.client.infra.bili.cleanBiliHtml as cleanHtml
import app.islet.client.infra.bili.biliAidToBvid as aidToBvid
import app.islet.client.infra.bili.parseBiliCountText as parseCountText
import app.islet.client.infra.bili.parseBiliDurationText as parseDurationText
import app.islet.client.infra.bili.biliQualityLabel as qualityLabel

internal suspend fun BiliApiContext.coinVideo(aid: Long, count: Int, alsoLike: Boolean): Boolean =
    withContext(Dispatchers.IO) {
        postRequest(
            "/x/web-interface/coin/add",
            mapOf(
                "aid" to aid.toString(),
                "multiply" to count.coerceIn(1, 2).toString(),
                "select_like" to if (alsoLike) "1" else "0",
                "csrf" to csrf,
            ),
        )
        true
    }

/**
 * 一键三连。UGC 走 `/x/web-interface/archive/like/triple`，PGC 剧集走 `/pgc/season/episode/like/triple`；
 * 两个接口都由服务端一次性完成赞/币/藏，并回传各项是否真的成功，
 * 比客户端连发三个请求可靠（转载稿件只能投 1 币、已投过币等情况不会再误报失败）。
 */
internal suspend fun BiliApiContext.triple(aid: Long, epId: Long = 0L): VideoTripleResult =
    withContext(Dispatchers.IO) {
        if (epId > 0L) {
            val data = postRequest(
                "/pgc/season/episode/like/triple",
                mapOf("ep_id" to epId.toString(), "csrf" to csrf),
            )
            VideoTripleResult(
                liked = data.optInt("like", 0) == 1,
                coinCount = if (data.optInt("coin", 0) == 1) 2 else 0,
                favorited = data.optInt("favorite", 0) == 1,
            )
        } else {
            val data = postRequest(
                "/x/web-interface/archive/like/triple",
                mapOf("aid" to aid.toString(), "csrf" to csrf),
            )
            VideoTripleResult(
                liked = data.optBoolean("like", false),
                coinCount = if (data.optBoolean("coin", false)) {
                    data.optInt("multiply", 2).coerceIn(0, 2)
                } else 0,
                favorited = data.optBoolean("fav", false),
            )
        }
    }

/** 该视频已收藏在哪些收藏夹里（用于判断取消）。接口异常时返回空集合。 */

internal suspend fun BiliApiContext.onlineTotal(aid: Long, cid: Long): Pair<Long, String> =
    withContext(Dispatchers.IO) {
        cancellableCatching {
            val data = dataRequest(
                "/x/player/online/total",
                mapOf("aid" to aid.toString(), "cid" to cid.toString()),
            )
            mapVideoOnline(data)
        }.getOrDefault(0L to "")
    }

/** 视频标签：话题/BGM/普通标签，接口与 PiliPlus 的 videoTags 相同。 */
internal suspend fun BiliApiContext.videoTags(bvid: String): List<VideoTag> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val root = rawRequest(
            "/x/web-interface/view/detail/tag",
            mapOf("bvid" to bvid),
        )
        mapVideoTags(root.optJSONArray("data"))
    }.getOrDefault(emptyList())
}

internal suspend fun BiliApiContext.subtitles(aid: Long, cid: Long): List<SubtitleTrack> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/player/v2",
            mapOf("aid" to aid.toString(), "cid" to cid.toString()),
        )
        mapSubtitleTracks(data)
    }.getOrDefault(emptyList())
}

/** 下载并解析字幕 JSON（B 站字幕是 `body[]` 的 from/to/content）。 */

internal suspend fun BiliApiContext.subtitleCues(url: String): List<SubtitleCue> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val request = Request.Builder()
            .url(if (url.startsWith("//")) "https:$url" else url)
            .header("User-Agent", UA)
            .header("Referer", "https://www.bilibili.com/")
            .get()
            .build()
        val text = http.await(request).use { response ->
            if (!response.isSuccessful) return@cancellableCatching emptyList()
            response.body?.string().orEmpty()
        }
        mapSubtitleCues(text)
    }.getOrDefault(emptyList())
}

internal fun BiliApiContext.parseSpaceVideo(item: JSONObject): VideoItem? = mapSpaceVideo(item, ::cleanHtml)

internal fun BiliApiContext.parseVideoDetail(data: JSONObject): VideoDetail =
    mapVideoDetail(readVideoDetail(data), ::cleanHtml)

/** 网络类型、VPN、系统代理：用来判断是不是代理/VPN 把 playurl 换成了空内容。 */

internal fun BiliApiContext.netInfo(): String {
    val cm = appContext.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
        as? android.net.ConnectivityManager
    val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
    val transports = buildList {
        if (caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true) add("wifi")
        if (caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true) add("cell")
        if (caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) == true) add("ethernet")
        if (caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true) add("vpn")
    }.joinToString("+").ifBlank { "none" }
    val proxy = cancellableCatching {
        java.net.ProxySelector.getDefault()
            ?.select(java.net.URI("https://api.bilibili.com"))
            ?.firstOrNull()
            ?.toString()
    }.getOrNull()
    return "net=$transports vpn=${caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)} " +
        "proxy=$proxy"
}

internal fun BiliApiContext.parsePlayInfo(
    data: JSONObject, preferred: Int, detail: VideoDetail, durationSec: Int = detail.duration,
    codecPreference: String = "auto", cdnService: String = "base",
): PlayInfo {
    val cdn = cdnServiceById(cdnService)
    return mapPlayInfo(readPlayInfo(data), durationSec, codecPreference) { url, backups -> cdn.rewrite(url, backups) }
}
