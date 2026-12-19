package app.islet.client.di
import app.islet.client.navigateToVideoByBvid
import android.content.Context
import app.islet.client.feature.feed.application.FeedStateHolder
import app.islet.client.feature.feed.presentation.FeedState
import app.islet.client.infra.bili.BiliFeedPageRepository
import app.islet.client.infra.bili.BiliRecommendationActionsRepository
import app.islet.client.feature.home.presentation.HomeFeedState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map
import app.islet.client.core.domain.*
import app.islet.client.core.application.SessionResourceSlot
import app.islet.client.core.application.identity
import app.islet.client.infra.bili.BiliAccountRepository
import app.islet.client.infra.bili.BiliCommentRepository
import app.islet.client.infra.bili.BiliFeedRepository
import app.islet.client.infra.bili.BiliVideoRepository
import app.islet.client.BuildConfig
import app.islet.client.AppThemePalette
import app.islet.client.data.*
import com.aritxonly.teak.common.settings.TeakDebugLog

/** 使用 applicationContext，避免进程级依赖持有 Activity。 */
internal class AppContainer(
    val api: BiliApi,
    val settings: SettingsStore,
    context: Context?,
) {
    val themePalette = AppThemePalette({ settings.customColor })
    private var closed = false
    private val presentationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val videoCache = context?.let { ctx ->
        app.islet.client.core.application.DownloadQueueStateHolder(
            app.islet.client.infra.storage.AndroidVideoCacheStorage(ctx),
            app.islet.client.infra.bili.BiliVideoCacheTransfer(),
            CoroutineScope(SupervisorJob() + Dispatchers.IO), Dispatchers.Main.immediate,
            { CacheService.start(ctx) }).also { it.initialize() }
    }
    val loginStatus: LoginStatus = LoginStatus { api.isLoggedIn }
    /** 视频页「回到首页」需要跨 Activity 通知主壳切回推荐页。 */
    val mainTabRequests = app.islet.client.MainTabRequestStateHolder()
    val videoLinkResolver: VideoLinkResolver = app.islet.client.infra.bili.BiliVideoLinkResolver()
    val liveReads by lazy {
        app.islet.client.feature.live.application.LiveReadAccess(
            app.islet.client.infra.bili.BiliLiveRepository(api), loginStatus,
            app.islet.client.infra.bili.mapper.BiliLiveMessageDecoder())
    }
    fun liveDanmakuConnection(scope: CoroutineScope): LiveDanmakuConnection =
        app.islet.client.infra.bili.live.BiliLiveConnection(
            app.islet.client.infra.bili.live.LiveDanmakuClient(scope, webSocketFactory = api.webSocketClient))
    fun createLivePlayback(context: Context): app.islet.client.feature.live.presentation.LivePlaybackRuntime =
        app.islet.client.playback.AndroidLivePlaybackRuntime(
            app.islet.client.infra.playback.Media3LivePlayback(
                context.applicationContext,
                app.islet.client.R.layout.teak_player_view,
                // 直播 CDN 要 Cookie/Referer，否则有地址也黑屏。
                api.cookieHeader(),
            ))
    fun liveRoomState(id: Long, scope: CoroutineScope, connection: LiveDanmakuConnection, playback: LivePlayback) =
        app.islet.client.feature.live.application.LiveRoomStateHolder(id, liveFallbackRoom(),
            liveReads, connection, playback, scope,
            { if (loginStatus.isLoggedIn()) session.value?.mid ?: 0L else 0L }, log = { LogCollector.record("LIVE", it) })
    val accountRepository: AccountRepository = BiliAccountRepository(
        api::nav, api::qrGenerate, api::qrPoll, api::logout,
        api::myInfo, api::updateProfile,
        // 头像上传需要 Uri，仓储契约用 String（避免 domain 层依赖 Android Uri）。
        { uri -> api.updateAvatar(android.net.Uri.parse(uri)) },
    )
    fun relationFeedStateHolder(mid: Long, fans: Boolean, frequent: Boolean): app.islet.client.feature.relations.application.RelationFeedStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.relations.application.RelationFeedStateHolder(
            app.islet.client.infra.bili.BiliRelationRepository(api), mid, fans, frequent,
            identity.mid, { sessionController.state.value.user?.mid }, { api.isLoggedIn },
            { !closed && sessionController.identity == identity })
    }
    fun createQrLogin() = app.islet.client.feature.login.application.QrLoginStateHolder(
        app.islet.client.infra.bili.BiliQrLoginRepository(api::qrGenerate, api::qrPoll))
    fun createPasswordLogin() = app.islet.client.feature.login.application.PasswordLoginStateHolder(
        api.passwordLoginRepository())
    fun createSmsLogin() = app.islet.client.feature.login.application.SmsLoginStateHolder(
        api.smsLoginRepository())
    val sessionController = app.islet.client.core.application.SessionStateHolder(accountRepository)
    val session = app.islet.client.presentation.SessionPresentationStateHolder(sessionController, presentationScope)

    /** 「资料已变更」信号：编辑资料成功后递增，空间页据此重拉自己的资料。 */
    private val profileRevision = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val profileChanges: kotlinx.coroutines.flow.StateFlow<Long> = profileRevision
    fun notifyProfileChanged() {
        profileRevision.value += 1
        presentationScope.launch { runCatching { sessionController.refresh() } }
    }
    val videoReadCache = app.islet.client.feature.video.application.VideoReadCache {
        sessionController.state.value.let {
            app.islet.client.feature.video.application.VideoReadCacheOwner(it.user?.mid, it.revision)
        }
    }
    // 同一实例供自动选档与「默认清晰度按网络类型二选一」复用，避免两处各造一份网络读取逻辑。
    val networkBandwidthSource = app.islet.client.infra.playback.AndroidNetworkBandwidthSource(context)
    val automaticVideoQuality = AutomaticVideoQualitySelector(networkBandwidthSource, networkBandwidthSource)
    val playbackProgress: PlaybackProgressRepository = app.islet.client.infra.storage.AndroidPlaybackProgressRepository(context)
    val playbackTrackingRepository = app.islet.client.infra.bili.BiliPlaybackTrackingRepository(api)
    val videoEntryRepository: VideoEntryRepository = app.islet.client.infra.bili.BiliVideoEntryRepository(api::view, api::viewByAid)
    val videoRepository: VideoRepository = BiliVideoRepository(
        api::view, api::related, api::pgcVideoDetail, api::pugvVideoDetail, api::seasonFavState, api::setSeasonFav,
        // 带默认参数的函数引用无法适配二参回调，显式用 lambda 绑定 pageSize。
        { mid, page -> api.subscribedSeasons(mid, page) },
        { seasonId, page -> api.subscribedSeasonVideos(seasonId, page) },
    )
    val videoMetadataRepository: VideoMetadataRepository = app.islet.client.infra.bili.BiliVideoMetadataRepository(api)
    val videoActionsRepository: VideoActionsRepository = app.islet.client.infra.bili.BiliVideoActionsRepository(api)
    val videoPlaybackRepository: VideoPlaybackRepository = app.islet.client.infra.bili.BiliVideoPlaybackRepository(
        { request -> api.playInfo(request.detail, request.quality, request.cid, request.durationSec,
            request.codecPreference, request.cdnService) },
        api::danmaku,
        { detail -> api.cloudResumePositionMs(detail.aid, detail.cid, detail.duration) },
    )
    private val bufferHistory by lazy {
        app.islet.client.infra.storage.AndroidBufferHistoryStore(requireNotNull(context))
    }
    fun createPlaybackController(context: Context, decoderMode: Int): app.islet.client.feature.video.presentation.VideoPlaybackPlatform =
        app.islet.client.playback.AndroidVideoPlaybackPlatform(
            app.islet.client.infra.playback.Media3PlaybackController(context.applicationContext, decoderMode,
                app.islet.client.core.domain.buffering.BufferSession(bufferHistory),
                { (sessionController.identity.mid?.takeIf { it > 0 }?.toString().orEmpty()) to settings.adaptiveBuffering },
                settings.loudnessEq,
                if (BuildConfig.DEBUG) { message -> LogCollector.record("PLAYBACK_TRACE", message) } else null), mediaControls)
    val recommendationOptimizer = createRecommendationOptimizer(context, presentationScope) {
        val identity = sessionController.identity
        (identity.mid?.takeIf { it > 0 }?.toString().orEmpty()) to identity.revision
    }
    private val playbackSession = app.islet.client.core.application.PlaybackSessionStateHolder(presentationScope)
    val backgroundPlayback by lazy {
        app.islet.client.ui.BackgroundPlaybackStateHolder(playbackSession, presentationScope,
            app.islet.client.core.application.BackgroundQueueLoader(videoRepository, videoPlaybackRepository),
            app.islet.client.playback.backgroundPlaybackPorts { settings })
    }
    val discDependencies by lazy {
        app.islet.client.ui.DiscDependencies(backgroundPlayback, app.islet.client.ui.DiscDiagnostics(
            { if (BuildConfig.DEBUG) LiveCounters.discInstances++ },
            { if (BuildConfig.DEBUG) LiveCounters.discInstances-- },
            { message -> FreezeWatchdog.log("DISC", message) },
        ))
    }
    val playbackQueue = app.islet.client.core.application.PlaybackQueueStateHolder()
    val localVideoCollection = app.islet.client.core.application.LocalVideoCollectionStateHolder()
    val mediaControls = app.islet.client.core.application.MediaControlsRegistry()
    val playbackPauses = app.islet.client.core.application.PlaybackPauseRegistry()
    val pictureInPicturePages = app.islet.client.core.application.PictureInPicturePageRegistry()
    private val emoteImages by lazy { context?.let(::createEmoteImageLoader) }
    private val emoteStore = app.islet.client.core.application.EmoteStore(
        app.islet.client.infra.bili.BiliEmoteRepository(api),
        context?.let { app.islet.client.infra.storage.FileEmoteCache(java.io.File(it.filesDir, "emote_panels")) },
        { sessionController.state.value.user?.mid ?: 0L })
    val emotes = app.islet.client.presentation.EmotePresentationState(emoteStore, presentationScope)
    private val linkTitles = app.islet.client.core.application.VideoLinkTitleStore(
        app.islet.client.infra.bili.BiliVideoLinkTitleRepository({ api.view(it).title }, { api.viewByAid(it).bvid }),
    )
    val richTextDependencies by lazy {
        app.islet.client.ui.RichTextDependencies(emotes, linkTitles,
            { scope -> app.islet.client.core.application.EmojiPanelStateHolder(emoteStore, scope) },
            { context, bvid -> navigateToVideoByBvid(context, bvid) }, emoteImages)
    }
    val commentLikesStore = app.islet.client.core.application.CommentLikeStore()
    val commentLikes = app.islet.client.presentation.CommentLikePresentationState(commentLikesStore, presentationScope)
    val commentContentRepository: CommentContentRepository = app.islet.client.infra.bili.BiliCommentContentRepository(api)
    val commentRepository: CommentRepository = BiliCommentRepository(
        { oid, type, page -> api.commentsByOid(oid, type, page) },
        { oid, type, root, page -> api.repliesByOid(oid, type, root, page) },
    )
    val feedRepository: FeedRepository = BiliFeedRepository(
        { page -> api.recommend(page, settings.recommendWeb) },
        { offset -> api.dynamicPage("all", offset) },
    )
    private data class HomeSlot(val job: Job, val view: HomeFeedState)
    /** 首页推荐与视频页「相关推荐」共用同一份反馈实现。 */
    val recommendationActions: app.islet.client.core.domain.RecommendationActionsRepository =
        BiliRecommendationActionsRepository(
        api::addWatchLater, api::dislikeRecommendation, api::cancelDislikeRecommendation,
    )
    private val homeSlot = SessionResourceSlot({ sessionController.identity }, {
        val job = SupervisorJob(presentationScope.coroutineContext[Job])
        val scope = CoroutineScope(presentationScope.coroutineContext + job)
        val view = app.islet.client.feature.home.presentation.createHomeFeedState(
            feedRepository, videoRepository,
            recommendationActions, scope,
            optimizer = recommendationOptimizer,
            cache = context?.let { createHomeRecommendationCache(it, sessionController.state.value.user?.mid ?: 0L,
                settings.recommendWeb, recommendationOptimizer) },
            blockUser = { mid -> commentContentRepository.block(mid) },
            chargeVideoBlocked = { settings.repository.general.blockChargeVideo })
        HomeSlot(job, view)
    }, { it.view.close(); it.job.cancel() })
    val homeFeedState: HomeFeedState get() = homeSlot.get().view
    // 首页「直播」「番剧」两段：与推荐页同一套壳，状态在各自 feature 下，接口走 infra 仓储。
    val livePageState by lazy {
        app.islet.client.presentation.live.LivePageStateHolder(
            app.islet.client.infra.bili.BiliLiveDiscoverRepository(api))
    }
    val bangumiPageState by lazy {
        app.islet.client.presentation.pgc.BangumiPageStateHolder(
            app.islet.client.infra.bili.BiliPgcDiscoverRepository(api))
    }
    // 首页「热门」段：单列表分页，接口与 PiliPlus 热门页一致。
    val popularPageState by lazy {
        app.islet.client.presentation.popular.PopularPageStateHolder(
            app.islet.client.infra.bili.BiliPopularRepository(api),
            chargeVideoBlocked = { settings.repository.general.blockChargeVideo })
    }
    val bangumiRankState by lazy {
        app.islet.client.feature.pgc.application.BangumiRankStateHolder(
            app.islet.client.infra.bili.BiliPgcRankRepository(api))
    }
    // 首页「影视」段：界面与番剧页完全同构，只是数据换成电影/电视剧/纪录片/综艺。
    val cinemaPageState by lazy {
        app.islet.client.presentation.pgc.BangumiPageStateHolder(
            app.islet.client.infra.bili.BiliCinemaDiscoverRepository(api))
    }
    val cinemaRankState by lazy {
        app.islet.client.feature.pgc.application.BangumiRankStateHolder(
            app.islet.client.infra.bili.BiliPgcRankRepository(api),
            indexIds = listOf(2, 5, 3, 7),
            seasonTypes = listOf(2, 5, 3, 7),
            mergedTitle = "热门影视榜",
            sectionSpecs = listOf(
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("电影榜", 2),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("动画榜", 2, "动画"),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("喜剧榜", 2, "喜剧"),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("动作榜", 2, "动作"),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("电视剧榜", 5),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("纪录片榜", 3),
                app.islet.client.feature.pgc.application.BangumiRankSectionSpec("综艺榜", 7),
            ),
        )
    }
    /** 单榜全量页用：每次进页面建一个，退出即丢，不占进程缓存。 */
    fun bangumiRankBoardState(rankId: Long, oid: String, title: String) =
        app.islet.client.feature.pgc.application.BangumiRankBoardStateHolder(
            app.islet.client.infra.bili.BiliPgcRankRepository(api),
            app.islet.client.core.model.pgc.BangumiRankTab(rankId, title, oid))

    private val dynamicRepository by lazy {
        BiliFeedPageRepository({ type, offset, mid -> api.dynamicPage(type, offset, mid) }, api::dynamicPortal, api::dynamicUpList, api::likeFeed, api::reportDynamic)
    }
    private val dynamicFeedSlots by lazy {
        DynamicFeedSlots(
            dynamicRepository,
            { sessionController.identity },
            { sessionController.identity.mid != null },
            presentationScope,
            chargeVideoBlocked = { settings.repository.general.blockChargeVideo },
        )
    }
    /** 动态页每个 Tab 独立列表状态；UP/直播 portal 只在「全部」加载后共享。 */
    fun dynamicFeedStateFor(type: String): FeedState = dynamicFeedSlots.stateFor(type)
    val dynamicFeedState: FeedState get() = dynamicFeedSlots.stateFor("all")
    private val commentImageRepository by lazy { app.islet.client.infra.bili.BiliCommentImageRepository(api) }
    private val inlineVideoRepository by lazy {
        app.islet.client.infra.bili.BiliInlineVideoRepository(api::view) { detail, preferences ->
            api.playInfo(detail, preferences.quality, codecPreference = preferences.codecPreference,
                cdnService = preferences.cdnService)
        }
    }
    fun inlineVideoStateHolder(bvid: String, quality: Int = settings.dynamicAutoPlayQuality) =
        app.islet.client.feature.feed.application.InlineVideoStateHolder(inlineVideoRepository, bvid) {
            InlineVideoPreferences(quality, settings.codecPreference, settings.cdnService)
        }
    fun createInlinePlayback(context: Context, bvid: String, muted: Boolean): app.islet.client.ui.InlinePlaybackRuntime {
        val controller = app.islet.client.infra.playback.Media3InlinePlaybackController(context, muted, BiliApi.UA,
            mapOf("Referer" to "https://www.bilibili.com/video/$bvid/"))
        return app.islet.client.ui.InlinePlaybackRuntime(controller, controller::bindSurface)
    }
    private val dynamicDetailRepository by lazy {
        app.islet.client.infra.bili.BiliFeedDetailRepository(api::dynamicDetail, api::userIpLocation, api::likeFeed)
    }
    fun dynamicDetailStateHolder(initial: app.islet.client.data.FeedItem) =
        app.islet.client.feature.feed.application.FeedDetailStateHolder(dynamicDetailRepository, initial)
    /** 站内动态链接只带 id：先向详情接口要一条 FeedItem，再交给详情页。 */
    suspend fun dynamicDetailForLink(id: String) = dynamicDetailRepository.detail(id)
    private val articleRepository = app.islet.client.infra.bili.BiliArticleRepository(api::articleDetail)
    fun articleStateHolder(cvid: Long) = app.islet.client.feature.article.application.ArticleStateHolder(articleRepository, cvid)
    private val courseRepository = app.islet.client.infra.bili.BiliCourseRepository(api::pugvSeason, api::pugvSeasonByEpisode)
    fun courseStateHolder(seasonId: Long, epId: Long) =
        app.islet.client.feature.course.application.CourseStateHolder(courseRepository, seasonId, epId)
    private val spaceCollectionRepository =
        app.islet.client.infra.bili.BiliSpaceCollectionRepository(api::spaceCollectionPage)
    fun collectionStateHolder(mid: Long, seasonId: Long) =
        app.islet.client.feature.collection.application.CollectionStateHolder(spaceCollectionRepository, mid, seasonId)
    private val voteRepository = app.islet.client.infra.bili.BiliVoteRepository(api::voteDetail, api::submitVote)
    fun voteStateHolder(voteId: Long) = app.islet.client.feature.vote.application.VoteStateHolder(voteRepository, voteId)
    private val privateChatRepository = app.islet.client.infra.bili.BiliPrivateChatRepository(api)
    fun privateChatStateHolder(session: MessageSession): app.islet.client.feature.message.application.PrivateChatStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.message.application.PrivateChatStateHolder(privateChatRepository, session,
            isCurrentOwner = { !closed && sessionController.identity == identity })
    }
    private val searchRepository = app.islet.client.infra.bili.BiliSearchRepository(api)
    fun searchStateHolder() = app.islet.client.feature.search.application.SearchStateHolder(
        searchRepository, chargeVideoBlocked = { settings.repository.general.blockChargeVideo })
    fun messageSessionsStateHolder(pageType: Int = 1): app.islet.client.feature.message.application.MessageSessionsStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.message.application.MessageSessionsStateHolder(
            app.islet.client.infra.bili.BiliMessageSessionsRepository(api),
            { !closed && sessionController.identity == identity }, pageType)
    }
    fun messageToolsStateHolder(tool: app.islet.client.feature.message.application.MessageTool):
        app.islet.client.feature.message.application.MessageToolsStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.message.application.MessageToolsStateHolder(
            app.islet.client.infra.bili.BiliMessageManagementRepository(api), tool,
            { !closed && sessionController.identity == identity })
    }
    private val messageBadgeRepository = app.islet.client.infra.bili.BiliMessageBadgeRepository(api::messageUnreadCount)
    fun messageBadgeStateHolder(owner: Long?) = app.islet.client.feature.message.application.MessageBadgeStateHolder(
        messageBadgeRepository, owner,
    )
    fun messageFeedStateHolder(kind: app.islet.client.feature.message.application.MessageFeedKind):
        app.islet.client.feature.message.application.MessageFeedStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.message.application.MessageFeedStateHolder(
            app.islet.client.infra.bili.BiliMessageFeedRepository(api), kind,
            { !closed && sessionController.identity == identity })
    }
    val automaticCdn = app.islet.client.infra.bili.AutoCdnSelector(api::cdnSampleUrl,
        context?.let { app.islet.client.infra.storage.AndroidAutoCdnCache(it) }, LogCollector::record)
    fun settingsCdnStateHolder() = app.islet.client.feature.settings.application.CdnSettingsStateHolder(automaticCdn)
    val mineLayout = app.islet.client.core.application.MineLayoutStateHolder(
        context?.let { app.islet.client.infra.storage.AndroidMineLayoutPreferences(it) }
            ?: object : MineLayoutPreferences {
                private var layout = app.islet.client.core.model.settings.MineLayout()
                override fun read() = layout
                override fun write(layout: app.islet.client.core.model.settings.MineLayout) { this.layout = layout }
            })
    private val mineProfileStore = app.islet.client.feature.mine.application.MineProfileStore(System::currentTimeMillis)
    private val mineRepository = app.islet.client.infra.bili.BiliMineRepository(api)
    val mineDependencies by lazy {
        app.islet.client.ui.MineDependencies({ profile ->
            val identity = sessionController.identity
            app.islet.client.feature.mine.application.MineStateHolder(profile, mineRepository, mineProfileStore,
                { sessionController.identity == identity && identity.mid == profile?.mid })
        }, { sentHistory?.all()?.take(3).orEmpty() }, mineLayout, { profile ->
            val identity = sessionController.identity
            app.islet.client.feature.mine.application.MinePreviewStateHolder(
                app.islet.client.infra.bili.BiliLibraryRepository(api),
                { !closed && sessionController.identity == identity && identity.mid == profile?.mid })
        }, playbackQueue)
    }
    val libraryDependencies by lazy {
        app.islet.client.ui.LibraryDependencies(::libraryStateHolder, { scope, historyScope ->
            app.islet.client.feature.library.application.LibraryInteractionStateHolder(
                settings.repository.general, settings.state.map { Unit }, scope, historyScope,
            )
        }, playbackQueue, localVideoCollection)
    }
    fun libraryStateHolder(): app.islet.client.feature.library.application.LibraryStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.library.application.LibraryStateHolder(
            app.islet.client.infra.bili.BiliLibraryRepository(api), { sessionController.identity == identity },
        )
    }
    /** 「我的订阅」页：跟账号身份绑定，切号后旧请求结果不再发布。 */
    fun subscribedSeasonsStateHolder(): app.islet.client.feature.mine.application.SubscribedSeasonsStateHolder {
        val identity = sessionController.identity
        return app.islet.client.feature.mine.application.SubscribedSeasonsStateHolder(
            videoRepository, { !closed && sessionController.identity == identity },
        )
    }
    fun spacePageResources(mid: Long) = SessionResourceSlot({ sessionController.identity }, {
        val identity = sessionController.identity
        app.islet.client.feature.space.application.SpaceStateHolder(
            mid, app.islet.client.infra.bili.BiliSpaceRepository(api),
            { !closed && sessionController.identity == identity },
            chargeVideoBlocked = { settings.repository.general.blockChargeVideo })
    }, { it.close() })
    fun onboardingStateHolder() =
        app.islet.client.feature.onboarding.application.OnboardingStateHolder(settings.repository.general)
    val videoStateFactory by lazy {
        app.islet.client.feature.video.application.VideoStateFactory(
            videoEntryRepository, videoRepository, videoPlaybackRepository, videoMetadataRepository,
            videoActionsRepository, playbackTrackingRepository, playbackTrackingRepository,
            chargeVideoBlocked = { settings.repository.general.blockChargeVideo })
    }
    val danmakuSegmentFeed by lazy {
        app.islet.client.core.application.DanmakuSegmentFeed { cid, index -> api.danmakuSegment(cid, index) }
    }
    val videoPageDependencies by lazy {
        app.islet.client.ui.VideoPageDependencies(videoStateFactory, playbackProgress,
            { checkNotNull(videoCache) { "视频下载存储尚未初始化" } },
            { checkNotNull(sentHistory) { "发送记录存储尚未初始化" } },
            backgroundPlayback, playbackQueue, localVideoCollection, ::createPlaybackController, LogCollector::record,
            app.islet.client.ui.CommentDependencies(
                app.islet.client.feature.comment.application.CommentStateFactory(
                    commentContentRepository, commentImageRepository, commentLikesStore, ::commentAiBlockConfig),
                session, commentLikes, commentLikesStore.generationState),
            danmakuSegmentFeed)
    }
    fun close() { closed = true; homeSlot.close(); dynamicFeedSlots.close(); videoReadCache.close(); settings.close(); presentationScope.cancel() }
    /** 评论屏蔽设置每次拉取时现读，用户改完下一次刷新/翻页就生效。 */
    private fun commentAiBlockConfig() = app.islet.client.core.domain.CommentAiBlockConfig(
        enabled = settings.repository.message.commentAiBlockEnabled,
        strength = settings.repository.message.commentAiBlockStrength,
        replyMode = settings.repository.message.commentAiBlockReplyMode,
    )
    val sentHistory: SentHistoryStore? = context?.let { SentHistoryStore(it.applicationContext) }

    init {
        app.islet.client.core.application.observeRecommendationPlayback(
            recommendationOptimizer, playbackSession, presentationScope, android.os.SystemClock::elapsedRealtime)
        presentationScope.launch {
            var previousIdentity = sessionController.identity
            sessionController.state.collect { state ->
                if (state.identity != previousIdentity) {
                    recommendationOptimizer.accountChanged()
                    mineProfileStore.clear()
                    commentLikesStore.clear()
                    emoteStore.clear()
                    linkTitles.clear()
                    playbackQueue.clear()
                    dynamicFeedSlots.clearStale()
                    homeSlot.clearStale()
                    previousIdentity = state.identity
                }
            }
        }
        TeakDebugLog.enabled = BuildConfig.DEBUG
        TeakDebugLog.sink = if (BuildConfig.DEBUG) { tag, message ->
            LogCollector.record(tag, message)
            if (tag == "MENU") LogCollector.flushSync()
        } else null
        context?.applicationContext?.let { app ->
            if (BuildConfig.DEBUG) FreezeWatchdog.start(app)
        }
    }

    companion object {
        fun create(context: Context): AppContainer {
            val app = context.applicationContext
            return AppContainer(BiliApi(app), SettingsStore(app), app)
        }
    }
}
