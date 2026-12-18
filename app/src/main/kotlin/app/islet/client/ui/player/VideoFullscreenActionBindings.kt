package app.islet.client.ui
import app.islet.client.feature.video.presentation.FullscreenTransportActions

import app.islet.client.feature.video.presentation.FullscreenSocialActions

import app.islet.client.feature.video.presentation.FullscreenPreferenceActions

import app.islet.client.feature.video.presentation.FullscreenNavigationActions

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.islet.client.cast.CastRequestState
import app.islet.client.core.application.PlaybackController
import app.islet.client.core.domain.FullscreenCommentPresentation
import app.islet.client.core.domain.fullscreenCommentPresentation
import app.islet.client.data.Quality
import app.islet.client.data.VideoPage
import app.islet.client.data.SubtitleTrack
import app.islet.client.playback.enterPictureInPictureAloneInTask
import app.islet.client.playback.pictureInPictureParamsFor
import app.islet.client.playback.toSourceRectHint
import app.islet.client.feature.video.presentation.FullscreenActions
import app.islet.client.feature.video.presentation.FullscreenPanel
import app.islet.client.feature.video.presentation.FullscreenPlayerInfo
import app.islet.client.feature.video.presentation.VideoPlayerActions
import app.islet.client.feature.video.presentation.VideoPlayerUiStateHolder
import app.islet.client.feature.video.presentation.togglePlay

/** 每次组合投影当前页面动作；状态委托保持事件触发时读取最新值。 */
internal class VideoFullscreenActionBindings(
    private val context: Context,
    private val playback: PlaybackController,
    private val fullscreenInfo: FullscreenPlayerInfo,
    private val actions: VideoPlayerActions,
    private val ui: VideoPlayerUiStateHolder,
    private val VideoPageBus: VideoPagePresentationState,
    /** 杜比视界走直通表面，缩放/镜像/色觉辅助都作用不到画面，需要挡一下并提示。 */
    private val dolbyVision: () -> Boolean = { false },
) {
    private val settings get() = VideoPageBus.settings
    private val activity = context as? Activity
    private val PlayerUiState get() = VideoPageBus.playerUi
    private val playing get() = playback.state.value.playing
    private var fsPanel by ui.fsPanel
    private var fsInputOpen by ui.fsInputOpen
    private var speed by ui.speed
    private var fsAudioOnly by ui.fsAudioOnly
    private var controlsVisible by ui.controlsVisible
    private var fsAutoPlayNext by ui.fsAutoPlayNext
    private var fsLoopMode by ui.fsLoopMode
    private var fsMirror by ui.fsMirror
    private var fsResizeMode by ui.fsResizeMode
    private var fsColorAssist by ui.fsColorAssist
    private var fsSleepAt by ui.fsSleepAt

    private fun touch() { ui.interactionTick.intValue++ }

    /** 窗口是否横着：决定点评论是就地开面板还是回详情页评论 tab。 */
    private fun landscape(): Boolean =
        context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    private val onBack: () -> Unit = {
        if (fsPanel != FullscreenPanel.None) {
            fsPanel = FullscreenPanel.None
        } else {
            actions.navigation.onToggleFullscreen()
        }
    }

    private val onPlayPause: () -> Unit = {
        touch()
        togglePlay(playback, playing)
    }

    private val onNext: () -> Unit = {
        touch()
        val pages = fullscreenInfo.pages
        val index = pages.indexOfFirst { it.cid == fullscreenInfo.currentCid }
        val next = pages.getOrNull(index + 1)
        if (next == null) {
            context.showToast(
                if (pages.size <= 1) "下一集不存在" else "已经是最后一集",
            )
        } else {
            actions.transport.onPageSelected(next)
        }
    }

    private val onEpisodes: () -> Unit = {
        touch()
        if (fullscreenInfo.pages.size <= 1) {
            context.showToast("无合集")
        } else {
            fsPanel = FullscreenPanel.Episodes
        }
    }

    private val onLike: () -> Unit = {
        touch()
        actions.interaction.onLikeClick()
    }

    private val onComment: () -> Unit = {
        touch()
        // 横屏就地开面板：退出全屏会把窗口朝向交还给传感器，手机没横着拿就会当场被甩成竖屏。
        if (fullscreenCommentPresentation(landscape()) == FullscreenCommentPresentation.InlinePanel) {
            fsPanel = FullscreenPanel.Comments
        } else {
            actions.interaction.onCommentClick()
        }
    }

    private val onShare: () -> Unit = {
        touch()
        actions.interaction.onShareClick()
    }

    private val onOpenSpace: () -> Unit = {
        touch()
        actions.interaction.onOpenSpaceClick()
    }

    private val onToggleFolder: (Long) -> Unit = actions.interaction.onToggleFolder

    private val onRequestFavorites: () -> Unit = actions.interaction.onRequestFavorites

    private val onSeek: (Long) -> Unit = { target ->
        touch()
        playback.seekTo(target)

    }

    private val onQualitySelected: (Int) -> Unit = { id ->
        touch()
        actions.transport.onQualitySelected(id)
    }

    private val onOpenCachePanel: () -> Unit = {
        touch()
        fsPanel = FullscreenPanel.Cache
    }

    private val onCacheSelected: (Quality) -> Unit = { quality ->
        touch()
        actions.transport.onCacheVideo(quality)
    }

    private val onSpeedSelected: (Float) -> Unit = { value ->
        touch()
        speed = value
        playback.setSpeed(value)
    }

    private val onPageSelected: (VideoPage) -> Unit = { page ->
        touch()
        actions.transport.onPageSelected(page)
    }

    private val onSubtitleSelected: (SubtitleTrack?) -> Unit = actions.transport.onSubtitleSelected

    private val onSendDanmaku: () -> Unit = {
        touch()
        fsInputOpen = true
    }

    private val onToggleDanmaku: () -> Unit = {
        touch()
        settings.danmakuOn = !settings.danmakuOn
        VideoPageBus.danmakuOn = settings.danmakuOn
    }

    private val onAddWatchLater: () -> Unit = {
        touch()
        actions.interaction.onAddWatchLater()
    }

    /** 合集订阅：状态与失败回滚都在详情控制器里，这里只转发点击。 */
    private val onToggleSeasonFav: () -> Unit = {
        touch()
        actions.interaction.onToggleSeasonFav()
    }

    private val onPictureInPicture: () -> Unit = {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                activity?.enterPictureInPictureAloneInTask(
                    context.pictureInPictureParamsFor(
                        // 必须现场读一次：state 是上一次发布的值，刚出第一帧时可能还没带上解码尺寸，
                        // 拿它算宽高比会把竖屏视频开成 16:9 横窗，进小窗后才改回来。
                        playback.refresh(),
                        // 优先用播放器刚量到的窗口矩形；view 在窗口内时两者一致。
                        VideoPageBus.playerRect.toSourceRectHint() ?: ui.playerWindowRect.value.toSourceRectHint(),
                    ),
                )
            }
        }
    }

    private val onCast: () -> Unit = {
        val mediaUrl = playback.currentMediaUrl
        if (mediaUrl.isNullOrBlank()) {
            context.showToast("当前没有可投屏的视频")
        } else {
            CastRequestState.request(mediaUrl)
        }
    }

    private val onAudioOnlyChanged: (Boolean) -> Unit = { enabled ->
        fsAudioOnly = enabled
        if (enabled) {
            fsPanel = FullscreenPanel.None
            controlsVisible = true
            PlayerUiState.controlsVisible = true
        }
    }

    private val onAutoPlayNextChanged: (Boolean) -> Unit = { fsAutoPlayNext = it }

    private val onLoopModeChanged: (Int) -> Unit = { fsLoopMode = it }

    private val onMirrorChanged: (Boolean) -> Unit = {
        if (dolbyVision()) context.showToast("杜比视界播放时暂不支持镜像翻转") else fsMirror = it
    }

    private val onResizeModeChanged: (Int) -> Unit = { fsResizeMode = it }

    private val onColorAssistChanged: (Int) -> Unit = {
        if (dolbyVision()) context.showToast("杜比视界播放时暂不支持色觉辅助") else fsColorAssist = it
    }

    private val onSleepAtChanged: (Long) -> Unit = { fsSleepAt = it }

    private val onBackgroundPlayChanged: (Boolean) -> Unit = { enabled ->
        settings.backgroundPlay = enabled
        context.showToast(if (enabled) "已开启后台听视频" else "已关闭后台听视频")
    }

    private val onSeekRelative: (Long) -> Unit = { delta ->
        val target = (playback.refresh().positionMs + delta)
            .coerceIn(0L, playback.refresh().durationMs.coerceAtLeast(0L))
        playback.seekTo(target)

    }

    fun create(): FullscreenActions = FullscreenActions(
        navigation = FullscreenNavigationActions(
            onBack = onBack,
            onNext = onNext,
            onEpisodes = onEpisodes,
            onComment = onComment,
            onOpenSpace = onOpenSpace,
            onOpenCachePanel = onOpenCachePanel,
            onPageSelected = onPageSelected,
            onPictureInPicture = onPictureInPicture,
            onCast = onCast,
        ),
        playback = FullscreenTransportActions(
            onPlayPause = onPlayPause,
            onSeek = onSeek,
            onQualitySelected = onQualitySelected,
            onCacheSelected = onCacheSelected,
            onSpeedSelected = onSpeedSelected,
            onSubtitleSelected = onSubtitleSelected,
            onToggleDanmaku = onToggleDanmaku,
            onSeekRelative = onSeekRelative,
        ),
        social = FullscreenSocialActions(
            onLike = onLike,
            onShare = onShare,
            onToggleFolder = onToggleFolder,
            onRequestFavorites = onRequestFavorites,
            onSendDanmaku = onSendDanmaku,
            onAddWatchLater = onAddWatchLater,
            onToggleSeasonFav = onToggleSeasonFav,
        ),
        preferences = FullscreenPreferenceActions(
            onAudioOnlyChanged = onAudioOnlyChanged,
            onAutoPlayNextChanged = onAutoPlayNextChanged,
            onLoopModeChanged = onLoopModeChanged,
            onMirrorChanged = onMirrorChanged,
            onResizeModeChanged = onResizeModeChanged,
            onColorAssistChanged = onColorAssistChanged,
            onSleepAtChanged = onSleepAtChanged,
            onBackgroundPlayChanged = onBackgroundPlayChanged,
        ),
    )
}
