package app.islet.client.navigation
import android.content.Context
import android.content.Intent
import app.islet.client.VideoActivity
import app.islet.client.SpaceActivity
import app.islet.client.FeedDetailActivity
import app.islet.client.core.navigation.Route
import app.islet.client.infra.storage.RouteJsonCodec
import app.islet.client.ui.showToast

/** Activity 自己持有 Intent 快照，叠开页面与进程重建不共享传参槽。 */
private const val EXTRA_ROUTE = "app.islet.client.ROUTE"

internal fun createRouteIntent(context: Context, route: Route): Intent {
    val codec = RouteJsonCodec()
    val target = when (route) {
        is Route.MessageInbox -> app.islet.client.MessageInboxActivity::class.java
        is Route.MessageTools -> app.islet.client.MessageToolsActivity::class.java
        is Route.Video -> VideoActivity::class.java
        is Route.Space -> SpaceActivity::class.java
        is Route.Feed -> FeedDetailActivity::class.java
        is Route.PrivateChat -> app.islet.client.PrivateChatActivity::class.java
    }
    return Intent(context, target).putExtra(EXTRA_ROUTE, codec.encode(route)).apply {
        if (route is Route.Video) {
            putExtra("fromVideoPage", route.fromVideoPage)
            if (route.bvid.isNotBlank()) putExtra("bvid", route.bvid)
            putExtra("aid", route.aid)
        }
        if (route is Route.PrivateChat) {
            putExtra("talker_id", route.talkerId); putExtra("session_type", route.sessionType)
            putExtra("name", route.name); putExtra("avatar", route.avatar)
            putExtra("unread", route.unread); putExtra("max_seqno", route.maxSeqno)
        }
    }
}

internal fun readRouteIntent(intent: Intent): Route? = intent.getStringExtra(EXTRA_ROUTE)?.let(RouteJsonCodec()::decode)

/** 非法入口保留原关闭行为，同时让用户知道原因，而不是看到页面一闪而过。 */
internal fun android.app.Activity.finishForMissingRoute(argument: String) {
    showToast("缺少$argument，无法打开页面", android.widget.Toast.LENGTH_LONG)
    finish()
}
