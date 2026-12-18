package app.islet.client
import app.islet.client.navigation.createRouteIntent
import app.islet.client.core.model.video.VideoItemExtras
import android.content.Context
import android.content.Intent
import app.islet.client.core.navigation.Route
import app.islet.client.data.VideoItem
import app.islet.client.ui.showToast
import app.islet.client.ui.teakTapHaptic

/** 页面跳转集中在这里：全部走独立 Activity（系统过渡 + 系统返回栈）。 */
fun navigateToSettings(context: Context) {
    context.startActivity(Intent(context, SettingsActivity::class.java))
}

fun navigateToLibrary(context: Context) {
    context.startActivity(Intent(context, LibraryActivity::class.java))
}

fun navigateToHistory(context: Context) {
    context.startActivity(Intent(context, HistoryActivity::class.java))
}

fun navigateToWatchLater(context: Context) {
    context.startActivity(Intent(context, WatchLaterActivity::class.java))
}

fun navigateToCache(context: Context) {
    context.startActivity(Intent(context, CacheActivity::class.java))
}

/**
 * 从评论等页面带着关键词打开独立搜索页。
 *
 * 不清理当前 Activity 栈，返回时自然回到跳转前的页面（含楼中楼）。
 */
fun openSearch(context: Context, keyword: String) {
    val word = keyword.trim()
    if (word.isEmpty()) return
    context.startActivity(
        Intent(context, SearchActivity::class.java).putExtra(SearchActivity.EXTRA_KEYWORD, word),
    )
}

/** 不带关键词打开搜索页：首页顶栏和宽屏底栏的搜索入口走这里。 */
fun openSearchPage(context: Context) {
    context.startActivity(Intent(context, SearchActivity::class.java))
}

fun navigateToSubscribedSeasons(context: Context) {
    context.startActivity(Intent(context, SubscribedSeasonsActivity::class.java))
}

fun navigateToMessages(context: Context) {
    context.startActivity(Intent(context, MessageActivity::class.java))
}

fun navigateToMessageFeed(context: Context, kind: String) {
    context.startActivity(
        Intent(context, MessageDetailActivity::class.java).putExtra("kind", kind),
    )
}

fun navigateToLogin(context: Context) {
    context.startActivity(Intent(context, LoginActivity::class.java))
}

fun navigateToChangelog(context: Context) {
    context.startActivity(Intent(context, ChangelogActivity::class.java))
}

fun navigateToHelp(context: Context) {
    context.startActivity(Intent(context, HelpActivity::class.java))
}

fun navigateToCredits(context: Context) {
    context.startActivity(Intent(context, CreditsActivity::class.java))
}

fun navigateToMySent(context: Context) {
    context.startActivity(Intent(context, MySentActivity::class.java))
}

fun navigateToSpace(context: Context, mid: Long) {
    if (mid <= 0) return
    context.startActivity(createRouteIntent(context, Route.Space(mid)))
}

fun navigateToFeed(
    context: Context, dynamic: app.islet.client.data.FeedItem,
    commentRoot: Long = 0L, commentTarget: Long = 0L,
) {
    context.startActivity(createRouteIntent(
        context, Route.Feed(dynamic.id, dynamic, commentRoot, commentTarget),
    ))
}

fun navigateToVideo(context: Context, video: VideoItem, fromVideoPage: Boolean = false) {
    context.teakTapHaptic()
    context.startActivity(createRouteIntent(context,
        Route.Video(video.bvid, video.aid, video, fromVideoPage)))
}

/** 只有 BV 号时直接开播放页，由 VideoActivity 自己拉详情。 */
fun navigateToVideoByBvid(context: Context, bvid: String) {
    context.teakTapHaptic()
    context.startActivity(createRouteIntent(context, Route.Video(bvid = bvid)))
}

/**
 * 从消息页的回复 / 点赞通知回到原视频，并定位到对应评论。
 * 消息接口只给 aid 时，用本地 AV→BV 规则换算，避免再发一次网络请求。
 */
fun navigateToVideoAtComment(
    context: Context,
    aid: Long,
    bvid: String,
    title: String,
    rootRpid: Long,
    targetRpid: Long,
    seekMs: Long = 0L,
) {
    // 只用旧公式换算 32 位 av 号；64 位新 av 号（> Int.MAX_VALUE）必须让接口换 BV。
    val resolvedBvid = when {
        bvid.isNotBlank() -> bvid
        aid in 1L..Int.MAX_VALUE.toLong() ->
            app.islet.client.data.BiliApi.aidToBvid(aid)
        else -> ""
    }
    app.islet.client.data.LogCollector.record(
        "MSGVIDEO",
        "aid=$aid inBvid=$bvid resolved=$resolvedBvid root=$rootRpid target=$targetRpid",
    )
    if (aid <= 0L && resolvedBvid.isBlank()) {
        context.showToast("这条消息没有可打开的视频")
        return
    }
    val snapshot = if (resolvedBvid.isNotBlank()) VideoItem(
        bvid = resolvedBvid,
        aid = aid,
        title = title,
        cover = "",
        ownerName = "",
        ownerFace = "",
        ownerMid = 0L,
        play = 0L,
        danmaku = 0L,
        duration = 0,
        pubdate = 0L,
        extras = VideoItemExtras(
            startPositionMs = seekMs,
        ),
    ) else null
    context.teakTapHaptic()
    context.startActivity(createRouteIntent(context, Route.Video(
        resolvedBvid, aid, snapshot,
        commentRoot = rootRpid.takeIf { it > 0L } ?: targetRpid,
        commentTarget = targetRpid, seekMs = seekMs,
    )))
}
/** roomId为0时沿用main的热门房间/本地占位回退。 */
fun navigateToLiveRoom(context: Context, roomId: Long = 0L) {
    context.startActivity(Intent(context, LiveRoomActivity::class.java)
        .putExtra(LiveRoomActivity.EXTRA_ROOM_ID, roomId))
}

/**
 * 正文里点击链接的统一入口：站内链接走 App 内跳转，站外链接用外部浏览器打开。
 *
 * 之前所有链接都直接交给系统浏览器，点站内视频、主页、直播也会跳出去。
 * b23.tv 短链与 av 号没有现成 BV，需要一次网络交换；解析成功同样站内打开。
 */
suspend fun openBiliOrExternal(context: Context, url: String) {
    val target = app.islet.client.core.domain.biliInternalLink(url)
    if (target != null) {
        when (target) {
            is app.islet.client.core.domain.BiliInternalLink.Video -> navigateToVideoByBvid(context, target.bvid)
            is app.islet.client.core.domain.BiliInternalLink.Space -> navigateToSpace(context, target.mid)
            is app.islet.client.core.domain.BiliInternalLink.Live -> navigateToLiveRoom(context, target.roomId)
            is app.islet.client.core.domain.BiliInternalLink.Bangumi ->
                app.islet.client.presentation.pgc.openBangumi(context, target.seasonId, target.epId)
        }
        return
    }
    if (app.islet.client.core.domain.recognizesVideoLink(url)) {
        val resolved = AppGraph.resolveVideoLink(url)
        if (resolved is app.islet.client.core.domain.VideoLinkResolution.Resolved) {
            navigateToVideoByBvid(context, resolved.bvid)
            return
        }
    }
    runCatching {
        // 不加这个 flag 时，系统会先播一段跨应用窗口转场（白色圆角窗口从右侧滑入）。
        // 目标 App 自己的启动画面仍会出现，不属于这里能控的范围。
        context.startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
    }.onFailure { context.showToast("无法打开链接") }
}
