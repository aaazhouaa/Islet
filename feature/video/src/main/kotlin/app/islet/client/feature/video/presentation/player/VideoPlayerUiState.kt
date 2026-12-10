package app.islet.client.feature.video.presentation

import android.content.pm.ActivityInfo
import app.islet.client.core.application.ForegroundMediaSession
import app.islet.client.feature.video.presentation.VideoOutput
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Job

/** 原 remember(Unit) 的瞬时 UI/资源引用；状态对象与播放器组合同生命周期。 */
class VideoPlayerUiStateHolder(
    initialSpeed: Float, initialAutoPlayNext: Boolean, initialLoopMode: Int, initialFullscreen: Boolean,
) {
    val danmakuHit = PlayerDanmakuHit()

    /** 播放器已彻底失败（内部重试与换源都已用尽），等待用户点重试。 */
    val playbackFailed = mutableStateOf(false)
    /** 失败面板上的一句话原因；随失败一起写入，恢复播放时清空。 */
    val playbackFailureReason = mutableStateOf<String?>(null)
    /** 覆盖层当前要显示哪种状态：首帧加载、播放中缓冲、播放失败。 */
    val loadState = mutableStateOf(PlayerLoadState.Idle)
    /** 失败态里「重试」按钮的动作；null 表示当前没有可重试的播放器。 */
    val retryPlayback = mutableStateOf<(() -> Unit)?>(null)
    /** 重试要求跳过同地址短路，强制重建播放源一次。 */
    val forceReprepare = mutableStateOf(false)
    val usingFallback = mutableStateOf(false)
    val usingOriginal = mutableStateOf(false)
    val lastProgressSaveAt = mutableLongStateOf(0L)
    val controlsVisible = mutableStateOf(false)
    internal val recommendationDrawer = mutableStateOf(RecommendationDrawerMotion())
    val speed = mutableFloatStateOf(initialSpeed)
    val speedMenu = mutableStateOf(false)
    val qualityMenu = mutableStateOf(false)
    val fsPanel = mutableStateOf(FullscreenPanel.None)
    val fsInputOpen = mutableStateOf(false)
    val fsLocked = mutableStateOf(false)
    val fsLockHint = mutableStateOf(false)
    val fsAudioOnly = mutableStateOf(false)
    val halfMoreOpen = mutableStateOf(false)
    val fsAutoPlayNext = mutableStateOf(initialAutoPlayNext)
    val fsLoopMode = mutableIntStateOf(initialLoopMode.coerceIn(0, 2))
    val fsMirror = mutableStateOf(false)
    val fsResizeMode = mutableIntStateOf(0)
    val fsColorAssist = mutableIntStateOf(0)
    val fsSubtitlesOn = mutableStateOf(true)
    val fsSleepAt = mutableLongStateOf(0L)
    val fsSeekLook = mutableFloatStateOf(0f)
    val fsScrubbing = mutableStateOf(false)
    val fsBarPreviewMs = mutableLongStateOf(-1L)
    val boosting = mutableStateOf(false)
    val boostSpeed = mutableFloatStateOf(2.5f)
    val videoScale = mutableFloatStateOf(1f)
    val videoRotation = mutableFloatStateOf(0f)
    val videoOffset = mutableStateOf(Offset.Zero)
    val frameMs = mutableLongStateOf(0L)
    /** 常显进度条用的位置/总长：每秒采一次，只在绘制阶段读取，不触发播放器重组。 */
    val progressPositionMs = mutableLongStateOf(0L)
    val progressDurationMs = mutableLongStateOf(0L)
    val preparedMediaKey = mutableStateOf<String?>(null)
    /** 上一次起播用的画面地址：退出听视频后靠它判断要不要按当前档位重新 prepare。 */
    val preparedVideoUrl = mutableStateOf<String?>(null)
    /** 上一次起播用的音轨地址：听视频里档位来回换不影响音轨，靠它判断能不能不重新起播。 */
    val preparedAudioUrl = mutableStateOf<String?>(null)
    val renderedMediaKey = mutableStateOf<String?>(null)
    val interactionTick = mutableIntStateOf(0)
    val volumeTip = mutableStateOf<Float?>(null)
    val brightnessTip = mutableStateOf<Float?>(null)
    val dragBase = mutableFloatStateOf(0.5f)
    val seekPreviewMs = mutableLongStateOf(-1L)
    /** 双击左右区域快进/快退的瞬时提示；seq 让连续同一秒数也能重新计时消失。 */
    val tapSeekTip = mutableStateOf<TapSeekTip?>(null)
    /**
     * 双击连击快进的基准/上次目标/到达片尾时刻。
     *
     * 播放时 position 每帧刷新会不断重组，若放在手势绑定对象里会被反复重置成 -1，
     * 导致连击从片头重新累加；放在这里随视频会话长存，连击基准才稳定。
     */
    val tapSeekBaseMs = mutableLongStateOf(-1L)
    val tapSeekLastTargetMs = mutableLongStateOf(-1L)
    val tapSeekReachedEndAtMs = mutableLongStateOf(0L)
    /** 进度条拖动已上滑越过取消阈值：居中时间浮层加一行「松手取消」。 */
    val seekCancelArmed = mutableStateOf(false)
    val seekBaseMs = mutableLongStateOf(0L)
    val playerViewRef = mutableStateOf<VideoOutput?>(null)
    /** 视频画面在窗口坐标系下的矩形（left, top, right, bottom）；空列表 = 尚未量到。 */
    val playerWindowRect = mutableStateOf<List<Int>>(emptyList())
    val mediaSession = mutableStateOf<ForegroundMediaSession?>(null)
    val lastFullscreenForControls = mutableStateOf(initialFullscreen)
    val hotDanmaku = mutableStateOf(app.islet.client.core.domain.HotDanmakuWindow())
    val inlineOrientation = mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
}

enum class PlayerLoadState { Idle, Loading, Buffering, Failed }

data class TapSeekTip(
    val forward: Boolean, val seconds: Int, val seq: Int,
    val reachedEnd: Boolean = false, val reachedStart: Boolean = false,
)
