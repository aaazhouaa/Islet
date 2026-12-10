package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.islet.client.core.model.video.VideoItem

class PlayerGestureOptions(
    val verticalGesturesEnabled: () -> Boolean,
    val boostDefaultSpeed: () -> Float,
    val centerSwipeEnabled: () -> Boolean,
    val boostSwipeEnabled: () -> Boolean,
    /** 全局震动开关：关闭后长按加速等手势不再触发触感。 */
    val hapticsEnabled: () -> Boolean = { true },
)
class PlayerFullscreenVisuals(
    val appearance: FullscreenAppearance, val slots: FullscreenChromeSlots,
    val danmakuOn: Boolean, val backgroundPlay: Boolean,
)

typealias StyledDanmakuSender = suspend (String, Int, Int, Int, app.islet.client.core.domain.DanmakuSendAppearance) -> Boolean

class PlayerDanmakuComposePorts(
    val sender: () -> StyledDanmakuSender?,
    val allowVipColor: Boolean,
    val allowUpIdentity: Boolean,
)

/** app提供原平台动作/资源/共用弹幕适配；模块拥有原绘制与指针树。 */
class PlayerRenderPorts(
    val page: PlayerPageHost,
    val gestures: PlayerGestureOptions,
    val fullscreenActions: FullscreenActions,
    val picture: VideoPictureSettings,
    val surface: PlayerSurfaceSlots,
    val buffering: @Composable (Modifier, String) -> Unit,
    val seekThumbnail: @Composable (Long, Modifier) -> Boolean,
    /** 全屏推荐抽屉里的视频卡：由 app 层提供，模块只管布局。 */
    val relatedCard: @Composable (VideoItem, Modifier, () -> Unit) -> Unit,
    val showFullscreenRecommendations: () -> Boolean,
    val cover: @Composable (String, Modifier) -> Unit,
    val inlineAppearance: () -> InlinePlayerAppearance,
    val fullscreenVisuals: @Composable () -> PlayerFullscreenVisuals,
    val danmakuComposer: PlayerDanmakuComposePorts,
    val danmakuOverlays: @Composable androidx.compose.foundation.layout.BoxScope.(Boolean) -> Unit,
    val inlineMore: @Composable () -> Unit,
)
