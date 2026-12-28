package app.islet.client.infra.bili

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

internal suspend fun BiliApiContext.comments(
    aid: Long,
    page: Int,
    upMid: Long = 0,
    sort: Int = 2,
): CommentPage = commentsByOid(aid.toString(), 1, page, upMid, sort)

/**
 * 通用评论区：视频用 type=1 + aid，动态用 type=17 + id_str。
 * 两条路只是 oid/type 不同，解析和分页完全一致。
 */

internal suspend fun BiliApiContext.commentsByOid(
    oid: String,
    type: Int,
    page: Int,
    upMid: Long = 0,
    sort: Int = 2,
): CommentPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v2/reply",
        mapOf(
            "type" to type.toString(),
            "oid" to oid,
            "pn" to page.toString(),
            "ps" to "20",
            "sort" to sort.toString(),
        ),
    )
    mapCommentPage(data, page, upMid)
}

/**
 * 主评论列表（网页新版接口）：旧 `/x/v2/reply` 的 sort=0（按时间）已经返回空列表，
 * 且不包含刚发的/仅自己可见的评论；改用 wbi 签名的 `/x/v2/reply/wbi/main`。
 * mode：2=按时间（最新在前），3=按热度；分页靠 pagination_str 的 offset。
 */
internal suspend fun BiliApiContext.commentsMainByOid(
    oid: String,
    type: Int,
    page: Int,
    upMid: Long = 0,
    mode: Int = 3,
    offset: String = "",
): CommentPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v2/reply/wbi/main",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "mode" to mode.toString(),
            "pagination_str" to "{\"offset\":\"$offset\"}",
            "plat" to "1",
            "web_location" to "1315875",
        ),
        signed = true,
    )
    mapCommentMainPage(data, page, upMid)
}

internal suspend fun BiliApiContext.replies(aid: Long, root: Long, page: Int = 1, upMid: Long = 0): CommentPage =
    repliesByOid(aid.toString(), 1, root, page, upMid)

internal suspend fun BiliApiContext.repliesByOid(
    oid: String,
    type: Int,
    root: Long,
    page: Int = 1,
    upMid: Long = 0,
    sortTime: Boolean = false,
): CommentPage = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/v2/reply/reply",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "root" to root.toString(),
            "pn" to page.toString(),
            "ps" to "20",
            "nohot" to if (sortTime) "1" else "0",
        ),
    )
    mapCommentPage(data, page, upMid, includeTop = false)
}

internal suspend fun BiliApiContext.addComment(
    aid: Long,
    message: String,
    root: Long = 0,
    parent: Long = 0,
    pictures: String? = null,
    atNameToMid: Map<String, Long> = emptyMap(),
    syncToDynamic: Boolean = false,
    upMid: Long = 0,
): CommentPostResult? = addCommentByOid(aid.toString(), 1, message, root, parent, pictures, atNameToMid, syncToDynamic, upMid)

internal suspend fun BiliApiContext.addCommentByOid(
    oid: String,
    type: Int,
    message: String,
    root: Long = 0,
    parent: Long = 0,
    pictures: String? = null,
    atNameToMid: Map<String, Long> = emptyMap(),
    syncToDynamic: Boolean = false,
    upMid: Long = 0,
): CommentPostResult? = withContext(Dispatchers.IO) {
    val params = mutableMapOf(
        "oid" to oid,
        "type" to type.toString(),
        "message" to message,
        "plat" to "1",
        "csrf" to csrf,
    )
    if (syncToDynamic) params["sync_to_dynamic"] = "1"
    if (root > 0) params["root"] = root.toString()
    if (parent > 0) params["parent"] = parent.toString()
    if (!pictures.isNullOrBlank()) params["pictures"] = pictures
    // 回复楼里的某个人时，让正文里的「@某人」变成真正的提及：对方会收到 @ 通知，
    // 客户端里这段文字也能点进对方主页。官方网页和 PiliPlus 都带这个字段。
    if (atNameToMid.isNotEmpty()) {
        params["at_name_to_mid"] = JSONObject(atNameToMid.filterValues { it > 0L }).toString()
    }
    val data = postRequest("/x/v2/reply/add", params, tolerateEmptyBody = false)
    // 对齐 PiliPlus：接口会带回刚发出的完整 reply（含 pictures/emotes/ctime 等），
    // 直接解析后交给列表当本地条目，不再自己拼一份可能缺字段的评论。
    val reply = data.optJSONObject("reply")
    val parsed = reply?.let { parseComment(it, upMid, top = false) }?.takeIf { it.rpid > 0L }
    val rpid = parsed?.rpid
        ?: data.l("rpid").takeIf { it > 0L }
        ?: reply?.l("rpid")?.takeIf { it > 0L }
        ?: return@withContext null
    CommentPostResult(rpid, parsed)
}

/** 上传评论图片，返回可直接塞进 `pictures` 的 JSON 数组；失败返回 null。 */

internal suspend fun BiliApiContext.uploadCommentImage(uri: android.net.Uri): String? = withContext(Dispatchers.IO) {
    cancellableCatching {
        ensureBuvid()
        val resolver = appContext.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@cancellableCatching null
        val mime = resolver.getType(uri) ?: "image/jpeg"
        // 只读图片头拿宽高：整张解码一张几十兆的照片只为两个数字，很容易 OOM。
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        // 评论带图与网页版同一条上传链路：upload_bfs + file_up/category/biz/csrf。
        val body = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart(
                "file_up",
                // 对齐 PiliPlus/私信上传：文件名带上扩展名，接口会按扩展名判类型。
                "image.${mime.substringAfter('/')}",
                bytes.toRequestBody(mime.toMediaTypeOrNull()),
            )
            .addFormDataPart("category", "daily")
            .addFormDataPart("biz", "new_dyn")
            .addFormDataPart("csrf", csrf)
            .build()
        val request = Request.Builder()
            .url("$API/x/dynamic/feed/draw/upload_bfs")
            .header("User-Agent", UA)
            .header("Referer", "https://www.bilibili.com/")
            .header("Origin", "https://www.bilibili.com")
            .post(body)
            .build()
        val json = http.await(request).use { response ->
            val text = response.body?.string().orEmpty()
            if (text.isBlank()) return@use null
            JSONObject(text)
        } ?: return@cancellableCatching null
        if (json.optInt("code", 0) != 0) {
            log("API", "uploadCommentImage fail code=${json.optInt("code")} message=${json.optString("message")}")
            return@cancellableCatching null
        }
        val data = json.optJSONObject("data") ?: return@cancellableCatching null
        commentPicturePayload(data, bounds.outWidth, bounds.outHeight)
    }.getOrNull()
}

/**
 * 把 upload_bfs 返回的 data 节点转成评论 pictures 字段的 JSON 数组。
 * 接口要求的 `pictures` 是数组（单个对象会被当成无效参数），元素字段为 img_src/img_width/img_height/img_size。
 */
internal fun commentPicturePayload(data: JSONObject, fallbackWidth: Int, fallbackHeight: Int): String? {
    val url = data.s("image_url").ifBlank { data.s("url") }
    if (url.isBlank()) return null
    val width = data.optInt("image_width").takeIf { it > 0 } ?: fallbackWidth.coerceAtLeast(0)
    val height = data.optInt("image_height").takeIf { it > 0 } ?: fallbackHeight.coerceAtLeast(0)
    val size = data.optDouble("img_size", 0.0).takeIf { it > 0.0 }
    return JSONArray().apply {
        put(JSONObject().apply {
            put("img_src", url)
            put("img_width", width)
            put("img_height", height)
            if (size != null) put("img_size", size)
        })
    }.toString()
}

/** 发送弹幕（videoup 的普通滚动弹幕）。 */

internal suspend fun BiliApiContext.likeComment(aid: Long, rpid: Long, like: Boolean): Boolean =
    likeCommentByOid(aid.toString(), 1, rpid, like)

internal suspend fun BiliApiContext.likeCommentByOid(
    oid: String,
    type: Int,
    rpid: Long,
    like: Boolean,
): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/action",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "action" to if (like) "1" else "0",
            "csrf" to csrf,
        ),
    )
    true
}

internal suspend fun BiliApiContext.reportComment(aid: Long, rpid: Long, reason: Int = 1): Boolean =
    reportCommentByOid(aid.toString(), 1, rpid, reason)

internal suspend fun BiliApiContext.reportCommentByOid(
    oid: String,
    type: Int,
    rpid: Long,
    reason: Int = 1,
): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/report",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "reason" to reason.toString(),
            "csrf" to csrf,
        ),
    )
    true
}

/** 删除自己发出的评论。 */

internal suspend fun BiliApiContext.deleteComment(aid: Long, rpid: Long): Boolean =
    deleteCommentByOid(aid.toString(), 1, rpid)

internal suspend fun BiliApiContext.deleteCommentByOid(oid: String, type: Int, rpid: Long): Boolean =
    withContext(Dispatchers.IO) {
    postRequest(
        "/x/v2/reply/del",
        mapOf(
            "oid" to oid,
            "type" to type.toString(),
            "rpid" to rpid.toString(),
            "csrf" to csrf,
        ),
    )
    true
}

/** 拉黑（加入黑名单）。 */

internal suspend fun BiliApiContext.blockUser(mid: Long): Boolean = withContext(Dispatchers.IO) {
    postRequest(
        "/x/relation/modify",
        mapOf(
            "fid" to mid.toString(),
            "act" to "5",
            "re_src" to "11",
            "csrf" to csrf,
        ),
    )
    true
}

/** 评论表情面板（需要登录；失败时返回空列表，界面回退到系统 emoji）。 */

internal suspend fun BiliApiContext.replyEmotes(): List<EmoteItem> = withContext(Dispatchers.IO) {
    cancellableCatching {
        val data = dataRequest(
            "/x/emote/user/panel/web",
            mapOf("business" to "reply"),
        )
        mapReplyEmotes(data)
    }.getOrDefault(emptyList())
}
