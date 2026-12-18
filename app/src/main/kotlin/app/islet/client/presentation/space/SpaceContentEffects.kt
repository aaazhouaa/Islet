package app.islet.client
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun SpaceContentEffects(
    runtime: SpaceScreenRuntime, actions: SpaceContentActions,
    onTitleChange: (String) -> Unit, onBannerDarkChange: (Boolean) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val content = runtime.content
    val controller = runtime.controller
    val isSelf = content.isSelf
    val loggedIn = content.loggedIn
    val snapshot = content.snapshot
    val ui = content.ui
    val banner = content.banner
    val profile = content.snapshot.profile.space?.profile
    LaunchedEffect(controller, isSelf) {
        controller.load(isSelf, loggedIn)
        if (BuildConfig.DEBUG) {
            val dynamics = controller.state.value.dynamics
            app.islet.client.data.LogCollector.record("SPACE",
                "dynamics mid=${content.mid} count=${dynamics.items.size} end=${dynamics.end} error=${dynamics.error}")
        }
    }
    // 编辑资料成功后会递增信号：自己的主页立即重拉资料，不再需要退出重进。
    if (isSelf) {
        val revision by app.islet.client.AppGraph.profileChanges.collectAsState()
        LaunchedEffect(controller, revision) {
            if (revision <= 0L) return@LaunchedEffect
            controller.load(isSelf, loggedIn, force = true)
        }
    }
    // 上次落盘的头图不等资料请求，先直接上屏：返回看过的空间页时头图区不会空一块，
    // 网络头图随后照常拉取并覆盖。
    LaunchedEffect(content.mid, banner) {
        if (banner.bitmap != null || content.mid <= 0L) return@LaunchedEffect
        val cached = app.islet.client.ui.ProfileImageCache(context).loadBanner(content.mid)
        // 资料请求可能已经先把网络头图放上去了，不要用旧缓存把它盖掉。
        if (cached != null && banner.bitmap == null) {
            banner.bitmap = cached
            banner.ready = true
        }
    }
    LaunchedEffect(controller, snapshot.profile.settled, profile) {
        if (!snapshot.profile.settled && profile == null) return@LaunchedEffect
        val urls = (listOf(profile?.banner.orEmpty()) + profile?.bannerFallbacks.orEmpty() + DEFAULT_SPACE_BANNER)
            .filter { it.isNotBlank() }.distinct()
        val imageCache = app.islet.client.ui.ProfileImageCache(context)
        val mid = content.mid
        var bitmap: android.graphics.Bitmap? = null
        for (url in urls) {
            val isDefault = app.islet.client.ui.isDefaultSpaceBanner(url)
            // 已有缓存（多半是自己的头图）时不再拉默认图，避免先闪默认再换自定义。
            if (isDefault && banner.bitmap != null) continue
            bitmap = loadSpaceBannerBitmap(context, url)
            if (bitmap != null) {
                if (mid > 0L && !isDefault) imageCache.saveBanner(mid, bitmap)
                break
            }
        }
        banner.bitmap = bitmap ?: banner.bitmap
        if (bitmap != null && !bitmap.isRecycled) onBannerDarkChange(bitmapLuminance(bitmap) < 0.5f)
        banner.ready = true
    }

    LaunchedEffect(profile?.name) {
        onTitleChange(profile?.name.orEmpty().ifBlank { "个人主页" })
    }

    // 切到对应 tab 时补拉数据。
    LaunchedEffect(controller, ui.selectedTab, ui.submissionMode) {
        val current = controller.state.value
        when {
            ui.selectedTab == 2 && ui.submissionMode == 0 && current.videos.items.isEmpty() -> actions.loadVideos(1)
            ui.selectedTab == 2 && ui.submissionMode == 1 && current.articles.items.isEmpty() -> actions.loadArticles(1)
            ui.selectedTab == 3 && current.shop.items.isEmpty() -> actions.loadShop()
        }
    }

}
