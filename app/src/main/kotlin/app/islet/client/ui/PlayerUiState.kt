package app.islet.client.ui
import androidx.compose.runtime.*
import app.islet.client.core.application.VideoPageStateHolder
import app.islet.client.core.application.PlaybackPauseRegistry
import kotlinx.coroutines.*
import app.islet.client.feature.video.presentation.PlayerPageHost
import app.islet.client.feature.video.presentation.StyledDanmakuSender
import app.islet.client.feature.video.presentation.VideoDetailDanmakuHost
import app.islet.client.feature.video.presentation.VideoPageOverlayHost

internal val LocalVideoPageState = staticCompositionLocalOf<VideoPagePresentationState> {
    error("视频与评论页面必须提供自己的 VideoPagePresentationState")
}

/** Compose 只投影页面 StateFlow；图片与短生命周期回调留在表现层。 */
internal class VideoPagePresentationState(
    scope: CoroutineScope,
    private val pauses: PlaybackPauseRegistry,
    val readCache: app.islet.client.feature.video.application.VideoReadCacheScope,
    val automaticQuality: app.islet.client.core.domain.AutomaticVideoQualitySelector,
    val settings: app.islet.client.core.domain.SettingsRepository,
    val dependencies: VideoPageDependencies,
    private val holder: VideoPageStateHolder = VideoPageStateHolder().also {
        it.danmakuFeed = dependencies.danmakuFeed
    },
) : PlayerPageHost, VideoDetailDanmakuHost, VideoPageOverlayHost {
    /** 分段弹幕窗口：播放到新的一段时由播放器补齐。 */
    val danmakuFeed: app.islet.client.core.application.DanmakuSegmentFeed?
        get() = holder.danmakuFeed
    private var snapshot by mutableStateOf(holder.state.value)
    init { scope.launch(start = CoroutineStart.UNDISPATCHED) { holder.state.collect { snapshot = holder.state.value } } }
    private fun update(transform: (app.islet.client.core.application.VideoPageState) -> app.islet.client.core.application.VideoPageState) {
        holder.update(transform)
        snapshot = holder.state.value
    }
    override var aid: Long
        get() = snapshot.aid
        set(value) = update { it.copy(
            identity = it.identity.copy(
                aid = value,
            ),
        ) }
    override var cid: Long
        get() = snapshot.cid
        set(value) = update { it.copy(
            identity = it.identity.copy(
                cid = value,
            ),
        ) }
    var currentBvid: String
        get() = snapshot.currentBvid
        set(value) = update { it.copy(
            identity = it.identity.copy(
                currentBvid = value,
            ),
        ) }
    var autoNextRequest: Int
        get() = snapshot.autoNextRequest
        set(value) = update { it.copy(
            requests = it.requests.copy(
                autoNextRequest = value,
            ),
        ) }
    var danmakuOn: Boolean
        get() = snapshot.danmakuOn
        set(value) = update { it.copy(
            player = it.player.copy(
                danmakuOn = value,
            ),
        ) }
    var playerLiftPx: Float
        get() = snapshot.playerLiftPx
        set(value) = update { it.copy(
            player = it.player.copy(
                playerLiftPx = value,
            ),
        ) }
    var playerBottomPx: Float
        get() = snapshot.playerBottomPx
        set(value) = update { it.copy(
            player = it.player.copy(
                playerBottomPx = value,
            ),
        ) }
    /** 视频画面在窗口坐标系下的矩形（left, top, right, bottom）；空列表 = 尚未量到。 */
    var playerRect: List<Int>
        get() = snapshot.playerRect
        set(value) {
            // 布局每帧都可能回调：值没变就不写状态，避免整页跟着重组。
            if (snapshot.playerRect == value) return
            update { it.copy(player = it.player.copy(playerRect = value)) }
        }
    override var pipExpandFrom: List<Int>
        get() = snapshot.pipExpandFrom
        set(value) {
            // 布局回调与动画结束都会写它，值没变就不落状态。
            if (snapshot.pipExpandFrom == value) return
            update { it.copy(player = it.player.copy(pipExpandFrom = value)) }
        }
    override fun clearPipExpand() { pipExpandFrom = emptyList() }
    override var danmakuInputClose: Int
        get() = snapshot.danmakuInputClose
        set(value) = update { it.copy(
            requests = it.requests.copy(
                danmakuInputClose = value,
            ),
        ) }
    override var danmakuProgressMs: Long
        get() = snapshot.danmakuProgressMs
        set(value) = update { it.copy(
            player = it.player.copy(
                danmakuProgressMs = value,
            ),
        ) }
    override var replyEditing: Boolean
        get() = snapshot.replyEditing
        set(value) = update { it.copy(
            reply = it.reply.copy(
                replyEditing = value,
            ),
        ) }
    var requestReplyFocus: Int
        get() = snapshot.requestReplyFocus
        set(value) = update { it.copy(
            requests = it.requests.copy(
                requestReplyFocus = value,
            ),
        ) }
    var consumedReplyFocus: Int
        get() = snapshot.consumedReplyFocus
        set(value) = update { it.copy(
            requests = it.requests.copy(
                consumedReplyFocus = value,
            ),
        ) }
    override var dismissReply: Int
        get() = snapshot.dismissReply
        set(value) = update { it.copy(
            requests = it.requests.copy(
                dismissReply = value,
            ),
        ) }
    var consumedDismissReply: Int
        get() = snapshot.consumedDismissReply
        set(value) = update { it.copy(
            requests = it.requests.copy(
                consumedDismissReply = value,
            ),
        ) }
    override var commentThreadVisible: Boolean
        get() = snapshot.commentThreadVisible
        set(value) = update { it.copy(
            reply = it.reply.copy(
                commentThreadVisible = value,
            ),
        ) }
    var fullscreen: Boolean
        get() = snapshot.fullscreen
        set(value) = update { it.copy(
            player = it.player.copy(
                fullscreen = value,
            ),
        ) }
    /** 从画中画展开时要恢复的全屏态。 */
    var fullscreenRestore: app.islet.client.core.application.FullscreenRestore?
        get() = snapshot.fullscreenRestore
        set(value) = update { it.copy(
            player = it.player.copy(
                fullscreenRestore = value,
            ),
        ) }
    /** 已经执行过的恢复请求编号；画中画会重建页面子树，消费记录不能放在 remember 里。 */
    var consumedFullscreenRestore: Int
        get() = snapshot.consumedFullscreenRestore
        set(value) = update { it.copy(
            player = it.player.copy(
                consumedFullscreenRestore = value,
            ),
        ) }
    override var controlsVisible: Boolean
        get() = snapshot.controlsVisible
        set(value) = update { it.copy(
            player = it.player.copy(
                controlsVisible = value,
            ),
        ) }
    override var orientationLocked: Boolean
        get() = snapshot.orientationLocked
        set(value) = update { it.copy(
            player = it.player.copy(
                orientationLocked = value,
            ),
        ) }
    override var portraitVideo: Boolean
        get() = snapshot.portraitVideo
        set(value) {
            if (snapshot.portraitVideo == value) return
            update { it.copy(player = it.player.copy(portraitVideo = value)) }
        }
    /** 当前播放器注册的 seek；评论时间点等页面级控件只读这个端口。 */
    override var seekAction: ((Long) -> Unit)? by mutableStateOf(null)
    var replyName: String?
        get() = snapshot.replyName
        set(value) = update { it.copy(
            reply = it.reply.copy(
                replyName = value,
            ),
        ) }
    var replyMid: Long
        get() = snapshot.replyMid
        set(value) = update { it.copy(
            reply = it.reply.copy(
                replyMid = value,
            ),
        ) }
    var replyRoot: Long
        get() = snapshot.replyRoot
        set(value) = update { it.copy(
            reply = it.reply.copy(
                replyRoot = value,
            ),
        ) }
    var replyParent: Long
        get() = snapshot.replyParent
        set(value) = update { it.copy(
            reply = it.reply.copy(
                replyParent = value,
            ),
        ) }
    var commentSender: (suspend (String, String?, Boolean, Map<String, Long>) -> Boolean)? = null
    var pendingDanmakuAction by mutableStateOf<DanmakuActionRequest?>(null)
    override var danmakuOwnerMid by mutableLongStateOf(0L)
    override var styledDanmakuSender: StyledDanmakuSender? = null
    override var danmakuModeration: app.islet.client.feature.video.application.DanmakuModerationStateHolder? by mutableStateOf(null)
    override var danmakuReporter: (suspend (Long, app.islet.client.core.domain.DanmakuReportReason, String) -> app.islet.client.core.common.Outcome<Unit>)? = null
    override var danmakuVoteLoader: (suspend (List<Long>) -> Unit)? = null
    override var danmakuVotes: kotlinx.coroutines.flow.StateFlow<Map<Pair<Long, Long>, app.islet.client.core.domain.DanmakuVote>>? by mutableStateOf(null)
    override var danmakuLiker: (suspend (Long) -> app.islet.client.core.common.Outcome<Boolean>)? = null
    override var danmakuSender: (suspend (String, Int, Int, Int) -> Boolean)? = null
    var playerCollapseScroll: ((Float) -> Float)? = null
    val playerUi get() = this
    val orientation get() = Orientation(this)
    val replyTarget get() = Reply(this)
    override fun requestAutoNext() { autoNextRequest++ }
    override fun registerPause(owner: Any?, hook: (Boolean) -> Unit) = pauses.register(owner, hook)
    override fun unregisterPause(hook: (Boolean) -> Unit) = pauses.unregister(hook)
    fun pauseFor(owner: Any) = pauses.pauseFor(owner)
    fun pauseAll(allowResume: Boolean = true) = pauses.pauseAll(allowResume)
    private var pendingResume: (() -> Unit)? = null
    override fun setPendingResume(action: (() -> Unit)?) { pendingResume = action }
    override fun resumeIfPending() {
        val action = pendingResume ?: return
        pendingResume = null
        // 播完撤销由动作里对本页播放器的 ended 复核；共享播放会话的快照在返回瞬间还绑在
        // 刚退出的上一页上，拿它判断会把本页的续播一起挡掉。
        runCatching { action() }
    }

    class Orientation(private val page: VideoPagePresentationState) {
        var locked: Boolean
            get() = page.orientationLocked
            set(value) { page.orientationLocked = value }
    }
    class Reply(private val page: VideoPagePresentationState) {
        var name: String?
            get() = page.replyName
            set(value) { page.replyName = value }
        var mid: Long
            get() = page.replyMid
            set(value) { page.replyMid = value }
        var root: Long
            get() = page.replyRoot
            set(value) { page.replyRoot = value }
        var parent: Long
            get() = page.replyParent
            set(value) { page.replyParent = value }
        fun set(name: String, mid: Long, root: Long, parent: Long) {
            page.update { it.copy(
                reply = it.reply.copy(
                    replyName = name,
                    replyMid = mid,
                    replyRoot = root,
                    replyParent = parent,
                ),
            ) }
        }
        fun clear() { page.update { it.copy(
            reply = it.reply.copy(
                replyName = null,
                replyMid = 0L,
                replyRoot = 0L,
                replyParent = 0L,
            ),
        ) } }
    }
}
