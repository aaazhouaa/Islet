package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.islet.client.BrandPink
import app.islet.client.ui.TeakIcon
import app.islet.client.cast.CastDialog
import app.islet.client.cast.CastRequestState
import app.islet.client.feature.video.presentation.VideoPlaybackPlatform
import app.islet.client.feature.video.presentation.PlayerDanmakuComposePorts
import app.islet.client.feature.video.presentation.PlayerFullscreenVisuals
import app.islet.client.feature.video.presentation.PlayerGestureOptions
import app.islet.client.feature.video.presentation.PlayerRenderPorts
import app.islet.client.feature.video.presentation.VideoMediaInput
import app.islet.client.feature.video.presentation.VideoPictureSettings
import app.islet.client.feature.video.presentation.VideoPlayerActions
import app.islet.client.feature.video.presentation.VideoPlayerPresentation
import app.islet.client.feature.video.presentation.VideoPlayerUiStateHolder

/** 平台动作/资源按原页面装配；各getter与slot保留原条件分支中的读取时机。 */
@Composable
internal fun rememberPlayerRenderPorts(
    playback: VideoPlaybackPlatform, media: VideoMediaInput, presentation: VideoPlayerPresentation,
    actions: VideoPlayerActions, ui: VideoPlayerUiStateHolder,
): PlayerRenderPorts {
    val context = LocalContext.current
    val page = LocalVideoPageState.current
    val settings = page.settings
    // 小窗入口有两处拿不到播放器状态（退出视频页、自动进小窗），矩形只能经页面总线传出去。
    val playerWindowRect by ui.playerWindowRect
    androidx.compose.runtime.SideEffect {
        if (page.playerRect != playerWindowRect) page.playerRect = playerWindowRect
    }
    // 全屏播放 60 / 全屏操作 120；半屏不锁，避免评论列表被压到 60。
    BindPlayerWindowRefreshRate(playback, ui, presentation.fullscreen)
    val viewer = app.islet.client.AppGraph.session.value
    // 全屏 chrome 与互动弹幕共用同一份头像 slot，关注弹幕直接复用它。
    val fullscreenChrome = rememberFullscreenChromeAssembly()
    val fsActions = VideoFullscreenActionBindings(
        context, playback, presentation.fullscreenInfo, actions, ui, page,
        dolbyVision = {
            playback.videoOutputTarget.value?.mode == app.islet.client.core.application.PlaybackVideoOutputMode.DolbyVision
        },
    ).create()
    // 全屏/半屏共用 onCast 写请求状态，这里统一挂一个投屏面板，避免复制第二份入口。
    val castUrl = CastRequestState.url
    // 半屏时投屏面板从播放器下边界开始，避免盖住正在看的画面；全屏仍用原高度。
    val castMaxHeight = rememberVideoSheetMaxHeight(
        playerBottomPx = if (presentation.fullscreen) 0f else page.playerBottomPx,
        fullscreen = presentation.fullscreen,
    )
    CastDialog(
        visible = castUrl != null,
        url = castUrl,
        onDismiss = CastRequestState::clear,
        maxBodyHeight = castMaxHeight,
    )
    // CDN 选择器按页面持有：装配层创建、离开页面关闭；展示层只拿实例，不直接查全局容器。
    val cdnSettings = androidx.compose.runtime.remember {
        app.islet.client.AppGraph.settingsCdnStateHolder()
    }
    androidx.compose.runtime.DisposableEffect(cdnSettings) {
        onDispose { cdnSettings.close() }
    }
    return PlayerRenderPorts(
        page = page,
        gestures = PlayerGestureOptions({ settings.gestureBrightnessVolume }, { settings.boostDefaultSpeed },
            { settings.gestureCenterFullscreen }, { settings.gestureBoostSwipe },
            { settings.vibrationEnabled }),
        fullscreenActions = fsActions,
        picture = VideoPictureSettings(
            settings.progressBarMode,
            settings.hotDanmakuEnabled,
            BrandPink,
            settings.danmakuStroke,
            hotDanmakuTextScale = if (presentation.fullscreen) settings.danmakuScaleFullscreen else settings.danmakuScaleInline,
            danmakuOpacity = settings.danmakuOpacity,
            playIcon = TeakIcon.PlayerPlay,
        ),
        surface = rememberPlayerSurfaceSlots(),
        buffering = { modifier, text -> TvBuffering(modifier = modifier, tvSize = 26.4.dp, text = text) },
        seekThumbnail = { position, modifier ->
            PlayerSeekThumbnail(media.bvid, presentation.fullscreenInfo.currentCid, position, modifier)
        },
        relatedCard = { video, modifier, onClick ->
            VideoGridCard(video, onClick = onClick, modifier = modifier)
        },
        showFullscreenRecommendations = { settings.showFullscreenRecommendations },
        cover = { cover, modifier -> InlinePlayerCover(cover, modifier) },
        inlineAppearance = ::inlinePlayerAppearance,
        fullscreenVisuals = {
            PlayerFullscreenVisuals(fullscreenChrome.appearance, fullscreenChrome.slots, settings.danmakuOn, settings.backgroundPlay)
        },
        danmakuComposer = PlayerDanmakuComposePorts(
            { page.styledDanmakuSender },
            allowVipColor = viewer?.vip == true,
            allowUpIdentity = viewer != null && viewer.mid > 0 && viewer.mid == page.danmakuOwnerMid,
        ),
        danmakuOverlays = { visible ->
            if (visible && !settings.danmakuBlockAdvanced && !ui.fsAudioOnly.value) {
                SpecialVideoDanmakuOverlay(media.danmaku, playback, ui, page.aid, presentation.fullscreenInfo.currentCid)
                if (settings.videoInteraction) {
                    DanmakuCommandOverlay(playback, page.aid, presentation.fullscreenInfo.currentCid,
                        actions.interaction, presentation.fullscreenInfo.liked,
                        authorFace = presentation.fullscreenInfo.authorFace,
                        followed = presentation.fullscreenInfo.followed,
                        avatar = fullscreenChrome.slots.avatar)
                }
            }
            DanmakuSelectionActions(playback, presentation.fullscreenInfo.currentCid)
        },
        inlineMore = { PlayerInlineMore(playback, media, presentation, ui, cdnSettings) { id ->
            actions.transport.onQualitySelected(id)
        } },
    )
}
