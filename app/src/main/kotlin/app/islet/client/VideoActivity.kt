package app.islet.client
import app.islet.client.navigation.readRouteIntent
import app.islet.client.navigation.finishForMissingRoute
import app.islet.client.navigateToVideo
import app.islet.client.playback.pictureInPictureParamsFor
import app.islet.client.playback.toSourceRectHint
import app.islet.client.playback.applyVideoExitPlayback
import app.islet.client.playback.tryEnterBackgroundPip
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import app.islet.client.ui.LocalVideoPageState
import app.islet.client.ui.showToast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** 视频详情：独立 Activity；评论页留在本 Activity 内，避免播放器被销毁。 */
class VideoActivity : IsletActivity() {
    private val pageState by lazy { AppGraph.videoPageState(lifecycleScope) }
    private val VideoPageBus get() = pageState
    private val PlayerUiState get() = pageState.playerUi
    private val VideoOrientationLock get() = pageState.orientation


    // ---- 自己监听传感器决定横竖屏 ----
    /** 状态栏下面是否就是播放画面：决定状态栏图标用浅色还是跟页面深浅。 */
    private var statusBarOnVideo = true
    private val windowState = app.islet.client.ui.VideoActivityWindowStateHolder()
    private var pipMode by windowState.pipMode
    /** 进入小窗前播放器是否处于全屏态：展开小窗时按它恢复原状态。 */
    private var pipOriginFullscreen = false
    /** 首次进入按入口参数决定全屏；之后每次回到本页才套用跳转链上的状态。 */
    private var resumedOnce = false
    /** 打开本页的那个视频页；本页套完自己的交接后把它还给上一步，链式返回才能逐级跟随。 */
    private var openedBy: Any? = null
    /**
     * 进入小窗那一刻的视频矩形（窗口坐标）。
     *
     * 小窗期间布局变成了小窗自己的尺寸，实时量到的矩形是「小窗内的坐标」，
     * 拿它当 sourceRectHint 会把退出转场的起点挪到小窗左上角，
     * 看起来就是「没从小窗当前位置展开」。所以小窗里刷新参数时一律用进入时的矩形。
     */
    private var pipSourceRect: android.graphics.Rect? = null
    /** 小窗在屏幕上的矩形：展开补间以小窗当前所在位置为起点，拖动过也要跟着变。 */
    private var pipWindowBounds: List<Int> = emptyList()
    /** 小窗位置采样：小窗可以被用户拖动，只能在期间低频率轮询。 */
    private var pipBoundsJob: kotlinx.coroutines.Job? = null
    /** 小窗里的按钮跟着播放状态走；退出小窗就停。 */
    private var pipParamsJob: kotlinx.coroutines.Job? = null


    /**
     * 小窗期间只刷新参数（按钮图标 + 宽高比），不改渲染树。
     * 状态里其它字段每帧都在动，只按这三个字段去重，避免高频 setPictureInPictureParams。
     */
    private fun followPictureInPictureParams() {
        pipParamsJob?.cancel()
        pipParamsJob = lifecycleScope.launch {
            var last: Triple<Boolean, Int, Int>? = null
            AppGraph.backgroundPlayback.state.collect { state ->
                val snapshot = state.playback
                val key = Triple(
                    app.islet.client.core.domain.playbackIntentIsPlaying(snapshot.ended, snapshot.playWhenReady),
                    snapshot.videoWidth,
                    snapshot.videoHeight,
                )
                if (key == last) return@collect
                last = key
                runCatching { setPictureInPictureParams(pictureInPictureParamsFor(snapshot, pipSourceRect)) }
            }
        }
    }

    /** 小窗期间 Activity 窗口就是小窗本身：轮询它的屏幕矩形，展开补间从这里起步。 */
    private fun followPictureInPictureWindowBounds() {
        pipBoundsJob?.cancel()
        pipBoundsJob = lifecycleScope.launch {
            while (true) {
                val bounds = runCatching {
                    windowManager.currentWindowMetrics.bounds
                }.getOrNull()
                if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                    pipWindowBounds = listOf(bounds.left, bounds.top, bounds.right, bounds.bottom)
                }
                kotlinx.coroutines.delay(200)
            }
        }
    }

    private fun syncVideoSystemBars(onVideo: Boolean = statusBarOnVideo) {
        statusBarOnVideo = onVideo
        val dark = when (AppGraph.settings.darkMode) {
            1 -> false
            2 -> true
            else -> resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        // 画面铺在状态栏下（播放器展开/全屏）时用浅色图标；上滑收起后状态栏下是页面底色，
        // 图标跟着页面深浅走。
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = !onVideo && !dark
    }

    private var orientationListener: android.view.OrientationEventListener? = null
    private var pendingLandscape: Boolean? = null
    private var pendingSince = 0L

    /**
     * 系统方向锁的缓存值。
     *
     * 传感器回调一秒十几次，每次都 `Settings.System.getInt` 是一次跨进程查询，
     * 这个开销**不能忽略**；所以改成 ContentObserver：值变化时才重新读，
     * 回调里只做一次布尔读取。
     */
    private var rotationLockedCached = false
    private var rotationLockObserver: android.database.ContentObserver? = null

    private fun readSystemRotationLocked(): Boolean = runCatching {
        Settings.System.getInt(
            contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            1,
        ) == 0
    }.getOrDefault(false)

    private fun startRotationLockObserver() {
        if (rotationLockObserver != null) return
        val observer = object : android.database.ContentObserver(
            android.os.Handler(android.os.Looper.getMainLooper()),
        ) {
            override fun onChange(selfChange: Boolean) {
                rotationLockedCached = readSystemRotationLocked()
            }
        }
        rotationLockObserver = observer
        runCatching {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
                false,
                observer,
            )
        }
    }

    private fun stopRotationLockObserver() {
        rotationLockObserver?.let { runCatching { contentResolver.unregisterContentObserver(it) } }
        rotationLockObserver = null
    }

    /** 系统是否锁定了方向（下拉快捷开关里的「方向锁定」/ 设置里的「自动旋转屏幕」关闭）。 */
    private fun systemRotationLocked(): Boolean = rotationLockedCached

    private fun autoRotateAllowed(): Boolean =
        AppGraph.settings.autoRotate && !systemRotationLocked()

    /** 上一次真正生效的设备姿态（0 竖屏 / 1 横屏）：只有姿态真的翻转才驱动转屏。 */
    private var lastQuadrant: Int = -1

    /** 是不是我们刚为了「转屏进全屏」写下的横屏朝向：Compose 置上 fullscreen 之前不要被 idle 锁回去。 */
    private fun autoLandscapePending(): Boolean =
        !PlayerUiState.fullscreen &&
            requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

    private fun startOrientationTracking() {
        if (orientationListener != null) return
        startRotationLockObserver()
        lastQuadrant = if (
            resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        ) 1 else 0
        orientationListener = object : android.view.OrientationEventListener(
            this,
            android.hardware.SensorManager.SENSOR_DELAY_UI,
        ) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                // 判定：横屏要转到离水平 12° 以内（比上一版 18° 更严格）
                val landscape = orientation in 78..102 || orientation in 258..282
                val portrait =
                    orientation in 0..24 || orientation in 156..204 || orientation in 336..359
                val quadrant = when {
                    landscape -> 1
                    portrait -> 0
                    else -> return
                }
                // 姿态没变就不动：这样「竖屏时点全屏按钮」不会被传感器立刻扳回竖屏，
                // 也避免每次回调都去读设置 / 方向锁。
                if (quadrant == lastQuadrant) {
                    pendingLandscape = null
                    return
                }
                // 每次真正翻姿态都重新读设置：用户可能中途打开 / 关闭了自动旋转或方向锁定。
                val wanted = app.islet.client.core.domain.rotationTargetForPose(
                    landscape = quadrant == 1,
                    fullscreen = PlayerUiState.fullscreen,
                    smallestWidthDp = resources.configuration.smallestScreenWidthDp,
                    autoRotate = autoRotateAllowed(),
                    orientationLocked = VideoOrientationLock.locked,
                    portraitVideo = PlayerUiState.portraitVideo,
                )
                if (wanted == null) {
                    pendingLandscape = null
                    return
                }
                val target = quadrant == 1
                if (pendingLandscape != target) {
                    pendingLandscape = target
                    pendingSince = System.currentTimeMillis()
                    return
                }
                // 姿态稳定保持 220ms 就转屏：再长会让「手机转过去 App 半天不跟」
                if (System.currentTimeMillis() - pendingSince < 220) return
                lastQuadrant = quadrant
                val requested = when (wanted) {
                    app.islet.client.core.domain.VideoRotationTarget.Landscape ->
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    app.islet.client.core.domain.VideoRotationTarget.Portrait ->
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                if (requestedOrientation != requested) {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "ROTDBG",
                            "apply requestedOrientation=$requested (angle=$orientation)",
                        )
                    }
                    requestedOrientation = requested
                }
            }
        }.also { it.enable() }
        if (BuildConfig.DEBUG) {
            android.util.Log.d("ROTDBG", "orientation listener enabled")
        }
    }

    private fun stopOrientationTracking() {
        orientationListener?.disable()
        orientationListener = null
        pendingLandscape = null
        stopRotationLockObserver()
    }

    override fun onResume() {
        super.onResume()
        // 续播不能在这里做：离开时解码已挂起（player 已 stop），此处 play() 无源可播，
        // 还会提前消费 pendingResume；等 ON_RESUME（onActivityPostResumed 晚于 onResume）
        // 里 resumeDecoding() 按原位重新 prepare 后，再由 resumeIfPending() 起播。
        app.islet.client.ui.BackgroundPlayback.stopKeepAlive()
        // 状态栏图标明暗跟状态栏下面的实际底色走：分屏/收起态是页面底色，展开时是画面。
        runCatching {
            syncVideoSystemBars()
        }
        // 回前台重新读一次系统方向锁（用户可能刚在快捷开关里改过）；之后交给 ContentObserver。
        rotationLockedCached = readSystemRotationLocked()
        if (!pipMode && !PlayerUiState.fullscreen && !autoLandscapePending()) applyIdleOrientation()
        if (autoRotateAllowed()) {
            startOrientationTracking()
        } else {
            stopOrientationTracking()

        }
        if (resumedOnce) adoptFullscreenHandoff()
        resumedOnce = true
    }

    /**
     * 从另一个视频页返回时套用它留下的全屏状态：在推荐视频里切回半屏，返回后这里也回到半屏。
     *
     * 只改页面状态还不够：窗口方向也要跟着变，否则页面已经算半屏、窗口还停在横屏分栏。
     */
    private fun adoptFullscreenHandoff() {
        // 小窗里的 onResume 不改页面态：展开时的恢复请求由 onPictureInPictureModeChanged 负责。
        if (pipMode) return
        val handoff = VideoPageBus.dependencies.fullscreenHandoff
        // 只套用自己直接打开的下一个视频页留下的状态；隔了空间页等中间页回来时不跟随。
        if (handoff.openedFrom !== VideoPageBus) return
        // 本页消费完后把交接还给上一步：多级推荐一路返回时，每一级都能跟随下一级的最终状态。
        handoff.openedFrom = openedBy
        val fullscreen = handoff.last ?: return
        if (fullscreen == PlayerUiState.fullscreen) return
        PlayerUiState.fullscreenRestore = app.islet.client.core.application.FullscreenRestore(
            fullscreen = fullscreen,
            nonce = (PlayerUiState.fullscreenRestore?.nonce ?: 0) + 1,
        )
        if (!fullscreen) applyIdleOrientation()
    }

    override fun onPause() {
        // 在窗口仍可见的 onPause 启动，避免等 onStop 后触发后台启动限制。
        val background = app.islet.client.ui.BackgroundPlayback
        val playback = background.state.value
        if (app.islet.client.core.domain.shouldKeepPlaybackAlive(
                AppGraph.settings.backgroundPlay, playback.active, playback.playback.playWhenReady)) {
            background.startKeepAlive(this)
        }
        super.onPause()
        stopOrientationTracking()
    }

    /** 退出视频：若设置选择「画中画」，先进入系统画中画；否则正常关闭并交给唱片。 */
    private fun exitVideoPage() =
        applyVideoExitPlayback(VideoPageBus.playerRect.toSourceRectHint()) { VideoPageBus.pauseFor(this) }

    /** 后台播放开启「默认画中画」时，用户离开 App 自动进画中画；退出视频页不触发。 */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        tryEnterBackgroundPip(VideoPageBus.playerRect.toSourceRectHint())
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipMode = isInPictureInPictureMode
        val pages = AppGraph.pictureInPicturePages
        if (isInPictureInPictureMode) {
            // 记住从小窗进入时的播放器状态：手动入口与自动 PiP（onUserLeaveHint）都汇聚到这里。
            pipOriginFullscreen = PlayerUiState.fullscreen
            pipSourceRect = VideoPageBus.playerRect.toSourceRectHint()
            // 小窗位置由轮询窗口矩形得到：刚进小窗时窗口还没缩，先置空。
            pipWindowBounds = emptyList()
            followPictureInPictureParams()
            followPictureInPictureWindowBounds()
            pages.enter(this) { closePictureInPicturePage(removeTask = false) }
            return
        }
        pipParamsJob?.cancel()
        pipParamsJob = null
        pipBoundsJob?.cancel()
        pipBoundsJob = null
        // 展开小窗（页面仍 STARTED，区别于点关闭时的 CREATED）：交回进入前的半屏/全屏。
        // 页面级 fullscreen 要当场写回：展开后的生命周期回调仍按它判断要不要锁竖屏；
        // 只靠页面重组不够，那之前 onConfigurationChanged 会把窗口锁回竖屏。
        PlayerUiState.fullscreen = pipOriginFullscreen
        // 恢复请求交给页面侧执行：退出后配置还是竖屏，按配置重算会把它压回半屏。
        PlayerUiState.fullscreenRestore = app.islet.client.core.application.FullscreenRestore(
            fullscreen = pipOriginFullscreen,
            nonce = (PlayerUiState.fullscreenRestore?.nonce ?: 0) + 1,
        )
        // 写进跳转链：展开小窗也算一次状态变化，返回上一个视频页时跟随同一个值。
        VideoPageBus.dependencies.fullscreenHandoff.last = pipOriginFullscreen
        // 展开补间以「小窗现在所在的位置」为起点：用户拖动过小窗也要对得上。
        PlayerUiState.pipExpandFrom = pipWindowBounds
        pipWindowBounds = emptyList()
        pipSourceRect = null
        pages.exit(this)
        // 离开画中画时页面已 stop：用户点了小窗的关闭（展开回全屏时页面仍是 STARTED）。
        // 关闭小窗应当停止播放并移除小窗所在的独立任务，而不是让它在后台继续响。
        if (lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) {
            closePictureInPicturePage(removeTask = true)
        }
    }

    /**
     * 关闭画中画页面：先取消离开时登记的唱片交接并暂停，再结束页面。
     * 不取消交接的话，页面销毁时播放器会被交给唱片，声音继续（关闭小窗后仍在播 / 与新视频叠在一起）。
     * 被新视频页替换时只 finish：新页面可能与它同任务，不能连任务一起移除。
     */
    private fun closePictureInPicturePage(removeTask: Boolean) {
        if (isFinishing || isDestroyed) return
        app.islet.client.ui.BackgroundPlayback.cancelHandOff()
        VideoPageBus.pauseFor(this)
        if (removeTask) finishAndRemoveTask() else finish()
    }

    override fun onStop() {
        // 不可见不等于退出视频页；Home、锁屏与隐藏画中画由后台播放设置控制。
        if (app.islet.client.core.domain.shouldPauseForVideoPageExit(
                !AppGraph.settings.continueAfterVideoExit,
                isFinishing, isChangingConfigurations)) {
            app.islet.client.ui.BackgroundPlayback.cancelHandOff()
            VideoPageBus.pauseFor(this)
        }
        super.onStop()
    }

    override fun onDestroy() {
        AppGraph.pictureInPicturePages.exit(this)
        // 只有真正退出这个视频页才清相关推荐；从相关推荐进另一个视频时
        // 这个 Activity 只是 stop、不会 finish，所以返回时不会重载。
        pageState.readCache.close(if (isFinishing) VideoPageBus.currentBvid else null)
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            // 从评论/空间等页面返回或转场结束时，补一次图标明暗同步。
            runCatching {
                syncVideoSystemBars()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // 刚为「转屏进全屏」请求的横屏：Compose 侧会在这一帧把 fullscreen 置上，
        // 不能在这里又用 idle 竖屏把它锁回去（否则转过去立刻弹回，看起来就是"转不动"）。
        // 小窗期间不要再写朝向：与窗口宽高比打架，展开时系统还得补一次尺寸变化。
        if (!pipMode && !PlayerUiState.fullscreen && !autoLandscapePending()) applyIdleOrientation()
        if (BuildConfig.DEBUG) {
            android.util.Log.d(
                "ROTDBG",
                "onConfigChanged orientation=${newConfig.orientation} rotation=${display?.rotation} " +
                    "size=${resources.displayMetrics.widthPixels}x${resources.displayMetrics.heightPixels} " +
                    "reqOri=$requestedOrientation",
            )
        }
    }

    /**
     * 视频页的状态栏样式：
     * - 沉浸：状态栏透明，视频才真正铺到状态栏下面
     * - 非沉浸：状态栏保持黑色（与旧版一致）
     */
    private fun applyStatusBarStyle(immersive: Boolean) {
        applyEdgeToEdge(
            // Content paints each pane to the window edges; system bars must not add a solid strip.
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
    }

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 任何方式新开视频页，都先停掉后台播放器，避免两路声音。
        app.islet.client.ui.BackgroundPlayback.stopDetached()
        // 同理：旧视频页若还在画中画小窗里，新视频页打开时把它关掉。
        AppGraph.pictureInPicturePages.closeOthers(this)
        applyStatusBarStyle(AppGraph.settings.videoImmersiveStatusBar)
        // enableEdgeToEdge 的 SystemBarStyle.dark 会把状态栏图标固定成浅色；
        // 首帧前先按「非沉浸 → 跟页面深浅」纠正一次，不等页面上报。
        runCatching { syncVideoSystemBars() }
        // 进小窗时窗口会重建一帧：底色必须一直是黑，否则会先露一帧浅色页面底。
        applyVideoWindowBackground()
        if (android.os.Build.VERSION.SDK_INT >= 33 && !AppGraph.settings.notifAsked) {
            val granted = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                AppGraph.settings.notifAsked = true
                runCatching {
                    requestPermissions(
                        arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                        1001,
                    )
                }
            }
        }
        val isLoggedIn = AppGraph.loginStatus::isLoggedIn
        val settings = AppGraph.settings
        val route = readRouteIntent(intent) as? app.islet.client.core.navigation.Route.Video
        val requestedBvid = route?.bvid?.takeIf { it.isNotBlank() } ?: intent?.getStringExtra("bvid")
        val requestedAid = route?.aid ?: intent?.getLongExtra("aid", 0L) ?: 0L
        if (route?.snapshot == null && requestedBvid.isNullOrBlank() && requestedAid <= 0L) {
            finishForMissingRoute("视频标识")
            return
        }
        // 全屏推荐跳转：新页直接从全屏起步，页面与窗口朝向都以这个初始值为准。
        if (route?.fullscreen == true) PlayerUiState.fullscreen = true
        openedBy = VideoPageBus.dependencies.fullscreenHandoff.openedFrom
        setContent {
            app.islet.client.ui.PhotoViewerRoot(animationsEnabled = settings.animationsEnabled) {
            val morphMenu = androidx.compose.runtime.remember {
                com.aritxonly.teak.common.navigation.TeakMorphMenuController()
            }
            // 相关推荐复用搜索结果的视频行，也走同一套省略号/长按形变菜单。
            // 处理器必须在 LocalTeakMorphMenu 提供之后创建，否则读不到宿主、省略号不会出现。
            androidx.compose.runtime.CompositionLocalProvider(LocalVideoPageState provides pageState,
                app.islet.client.feature.settings.presentation.LocalSettingsBindings provides settings,
                com.aritxonly.teak.common.navigation.LocalTeakMorphMenu provides morphMenu,
                app.islet.client.ui.LocalRichTextDependencies provides AppGraph.richTextDependencies) {
            val videoMorph = app.islet.client.ui.rememberVideoCardMorphMenuHandler(
                app.islet.client.ui.rememberRelatedVideoMorphItems(),
            )
            androidx.compose.runtime.CompositionLocalProvider(
                app.islet.client.ui.LocalVideoCardMorphMenu provides videoMorph,
            ) {
            androidx.compose.foundation.layout.Box {
            app.islet.client.ui.VideoActivityContent(isLoggedIn, settings, route, requestedBvid, requestedAid, pipMode,
                app.islet.client.feature.video.presentation.VideoActivityHostActions(
                    onBack = ::exitVideoPage,
                    finish = ::finish,
                    applyStatusBarStyle = ::applyStatusBarStyle,
                    resyncSystemBars = { syncVideoSystemBars() },
                    syncSystemBars = { syncVideoSystemBars(it) },
                    openVideo = { navigateToVideo(this@VideoActivity, it) },
                    openedFromVideoPage = { intent?.getBooleanExtra("fromVideoPage", false) == true },
                    hasWindow = { window != null },
                    isCellular = { AppGraph.networkSource.isCellular() },
                    toast = { showToast(it) },
                ))
            }
            }
            }
            }
        }
    }
}
