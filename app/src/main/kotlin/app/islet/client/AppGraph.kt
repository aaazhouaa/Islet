package app.islet.client
import android.content.Context
import app.islet.client.data.BiliApi
import app.islet.client.data.SentHistoryStore
import app.islet.client.data.SettingsStore
import app.islet.client.data.UserProfile
import app.islet.client.data.VideoItem

/**
 * 进程级单例：多 Activity 共用同一套 api / settings / 登录态 / 待打开的视频。
 */
object AppGraph {
    private var container: app.islet.client.di.AppContainer? = null

    internal val themePalette get() = container?.themePalette

    internal val liveReads get() = checkNotNull(container) { "AppGraph 尚未初始化" }.liveReads
    internal fun liveDanmakuConnection(scope: kotlinx.coroutines.CoroutineScope) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.liveDanmakuConnection(scope)
    internal fun createLivePlayback(context: android.content.Context) = checkNotNull(container).createLivePlayback(context)
    internal fun liveRoomState(id: Long, scope: kotlinx.coroutines.CoroutineScope,
        connection: app.islet.client.core.domain.LiveDanmakuConnection, playback: app.islet.client.core.domain.LivePlayback) =
        checkNotNull(container).liveRoomState(id, scope, connection, playback)
    val api: BiliApi get() = checkNotNull(container) { "AppGraph 尚未初始化" }.api
    val settings: SettingsStore get() = checkNotNull(container) { "AppGraph 尚未初始化" }.settings
    val sentHistory: app.islet.client.core.domain.SentHistoryRepository
        get() = checkNotNull(container?.sentHistory) { "AppGraph 尚未使用 Context 初始化" }

    val dynamicFeedState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.dynamicFeedState
    internal fun dynamicFeedStateFor(type: String) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.dynamicFeedStateFor(type)
    internal val bangumiRankState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.bangumiRankState
    internal fun bangumiRankBoardState(rankId: Long, oid: String, title: String) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.bangumiRankBoardState(rankId, oid, title)
    internal fun onboardingStateHolder() =
        checkNotNull(container) { "AppGraph 尚未初始化" }.onboardingStateHolder()
    internal fun inlineVideoStateHolder(bvid: String, quality: Int) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.inlineVideoStateHolder(bvid, quality)
    internal fun inlinePlayback(context: Context, bvid: String, muted: Boolean) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.createInlinePlayback(context, bvid, muted)
    internal fun dynamicDetailStateHolder(initial: app.islet.client.data.FeedItem) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.dynamicDetailStateHolder(initial)
    /** 评论/正文里的动态链接只给 id：先用详情接口换成可打开的 FeedItem。 */
    internal suspend fun dynamicDetail(id: String): app.islet.client.data.FeedItem? {
        val result = checkNotNull(container) { "AppGraph 尚未初始化" }.dynamicDetailForLink(id)
        return if (result is app.islet.client.core.common.Outcome.Success) result.value else null
    }
    internal fun articleStateHolder(cvid: Long) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.articleStateHolder(cvid)
    internal fun courseStateHolder(seasonId: Long, epId: Long) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.courseStateHolder(seasonId, epId)
    internal fun collectionStateHolder(mid: Long, seasonId: Long) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.collectionStateHolder(mid, seasonId)
    internal fun voteStateHolder(voteId: Long) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.voteStateHolder(voteId)
    internal fun privateChatStateHolder(session: app.islet.client.data.MessageSession) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.privateChatStateHolder(session)
    internal fun searchStateHolder() = checkNotNull(container) { "AppGraph 尚未初始化" }.searchStateHolder()
    internal fun messageSessionsStateHolder(pageType: Int = 1) = checkNotNull(container) { "AppGraph 尚未初始化" }.messageSessionsStateHolder(pageType)
    internal fun messageBadgeStateHolder(owner: Long?) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.messageBadgeStateHolder(owner)
    internal fun messageToolsStateHolder(tool: app.islet.client.feature.message.application.MessageTool) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.messageToolsStateHolder(tool)
    internal fun messageFeedStateHolder(kind: app.islet.client.feature.message.application.MessageFeedKind) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.messageFeedStateHolder(kind)
    internal fun settingsCdnStateHolder() = checkNotNull(container) { "AppGraph 尚未初始化" }.settingsCdnStateHolder()
    internal val recommendationOptimizer get() = checkNotNull(container).recommendationOptimizer
    internal val mineLayout get() = checkNotNull(container) { "AppGraph 尚未初始化" }.mineLayout
    internal val mineDependencies get() = checkNotNull(container) { "AppGraph 尚未初始化" }.mineDependencies
    internal val libraryDependencies get() = checkNotNull(container) { "AppGraph 尚未初始化" }.libraryDependencies
    internal fun subscribedSeasonsStateHolder() =
        checkNotNull(container) { "AppGraph 尚未初始化" }.subscribedSeasonsStateHolder()
    internal fun spacePageResources(mid: Long) = checkNotNull(container) { "AppGraph 尚未初始化" }.spacePageResources(mid)
    internal fun currentAutomaticCdn() = checkNotNull(container) { "AppGraph 尚未初始化" }.automaticCdn.currentService()
    internal val networkSource get() = checkNotNull(container) { "AppGraph 尚未初始化" }.networkBandwidthSource
    internal suspend fun refreshAutomaticCdn() = checkNotNull(container) { "AppGraph 尚未初始化" }.automaticCdn.refreshSelection()
    internal fun relationFeedStateHolder(mid: Long, fans: Boolean, frequent: Boolean) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.relationFeedStateHolder(mid, fans, frequent)
    internal val videoCache get() = checkNotNull(container?.videoCache) { "AppGraph 尚未使用 Context 初始化" }
    internal val loginStatus get() = checkNotNull(container) { "AppGraph 尚未初始化" }.loginStatus
    internal fun incomingVideoLinks() = app.islet.client.core.application.IncomingVideoLinkStateHolder(
        checkNotNull(container) { "AppGraph 尚未初始化" }.videoLinkResolver)
    /** 正文链接点击：av 号与 b23.tv 短链需要一次网络交换才能换成 BV。 */
    internal suspend fun resolveVideoLink(text: String): app.islet.client.core.domain.VideoLinkResolution =
        checkNotNull(container) { "AppGraph 尚未初始化" }.videoLinkResolver.resolve(text)
    internal fun createQrLogin() = checkNotNull(container) { "AppGraph 尚未初始化" }.createQrLogin()
    internal fun createPasswordLogin() = checkNotNull(container) { "AppGraph 尚未初始化" }.createPasswordLogin()
    internal fun createSmsLogin() = checkNotNull(container) { "AppGraph 尚未初始化" }.createSmsLogin()
    internal val richTextDependencies get() = checkNotNull(container) { "AppGraph 尚未初始化" }.richTextDependencies
    internal val mediaControls get() = checkNotNull(container) { "AppGraph 尚未初始化" }.mediaControls
    internal val videoActions get() = checkNotNull(container) { "AppGraph 尚未初始化" }.videoActionsRepository
    internal val recommendationActions
        get() = checkNotNull(container) { "AppGraph 尚未初始化" }.recommendationActions
    internal suspend fun blockUser(mid: Long) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.commentContentRepository.block(mid)
    internal val discDependencies get() = checkNotNull(container) { "AppGraph 尚未初始化" }.discDependencies
    internal val backgroundPlayback get() = checkNotNull(container) { "AppGraph 尚未初始化" }.backgroundPlayback
    internal val pictureInPicturePages get() = checkNotNull(container) { "AppGraph 尚未初始化" }.pictureInPicturePages
    internal fun videoPageState(scope: kotlinx.coroutines.CoroutineScope) =
        checkNotNull(container) { "AppGraph 尚未初始化" }.let {
            app.islet.client.ui.VideoPagePresentationState(scope, it.playbackPauses,
                it.videoReadCache.scope(), it.automaticVideoQuality, it.settings, it.videoPageDependencies)
        }
    val homeFeedState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.homeFeedState
    internal val livePageState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.livePageState
    internal val bangumiPageState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.bangumiPageState
    internal val popularPageState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.popularPageState
    internal val cinemaPageState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.cinemaPageState
    internal val cinemaRankState get() = checkNotNull(container) { "AppGraph 尚未初始化" }.cinemaRankState

    /** 登录态：MainActivity 与 LoginActivity 共享，登录成功直接写这里。 */
    internal val mainTabRequests get() = checkNotNull(container) { "AppGraph 尚未初始化" }.mainTabRequests
    val session get() = checkNotNull(container) { "AppGraph 尚未初始化" }.session
    internal val accountRepository get() = checkNotNull(container) { "AppGraph 尚未初始化" }.accountRepository
    internal suspend fun refreshSession() = checkNotNull(container) { "AppGraph 尚未初始化" }.sessionController.refresh()
    /** 编辑资料成功：刷新会话（「我的」/顶栏）并通知空间页重拉资料。 */
    internal fun notifyProfileChanged() = checkNotNull(container) { "AppGraph 尚未初始化" }.notifyProfileChanged()
    internal val profileChanges get() = checkNotNull(container) { "AppGraph 尚未初始化" }.profileChanges
    internal fun logout() = checkNotNull(container) { "AppGraph 尚未初始化" }.sessionController.logout()

    @Synchronized
    fun ensure(context: Context) {
        app.islet.client.di.installAppImageLoader(context)
        if (container == null) container = app.islet.client.di.AppContainer.create(context)
    }
}
