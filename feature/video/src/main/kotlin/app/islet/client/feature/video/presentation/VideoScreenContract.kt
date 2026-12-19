package app.islet.client.feature.video.presentation

import androidx.compose.ui.unit.Dp
import app.islet.client.core.model.video.VideoDetail
import app.islet.client.core.model.video.VideoItem

data class VideoScreenRequest(
    val video: VideoItem,
    val defaultQuality: Int = 80,
    val openedFromVideoPage: Boolean = false,
    val initialCommentRoot: Long = 0L,
    val initialCommentTarget: Long = 0L,
    val initialSeekMs: Long = 0L,
    /** PGC 入口：直接按 ep_id 取详情/播放源，评论也用 ep_id。普通稿件为 0。 */
    val epId: Long = 0L,
    val seasonId: Long = 0L,
    /** 课程（PUGV）：详情/播放/评论走课程接口。 */
    val pugv: Boolean = false,
)

data class VideoScreenPresentation(
    val paneLayout: VideoPaneLayout,
    val statusBarTop: Dp,
    val pictureInPicture: Boolean = false,
    val immersiveStatusBar: Boolean = false,
    val autoRotate: Boolean = true,
    /** 当前是否全屏：半屏播放把清晰度压到 720P，全屏后恢复。 */
    val fullscreen: Boolean = false,
)

class VideoScreenEvents(
    val onOpenComments: (VideoDetail) -> Unit = {},
    val onBack: () -> Unit,
    /** 详情接口的 stat.reply 变化时上报，供覆盖层的 Tab 显示评论数。 */
    val onCommentCount: (Long) -> Unit = {},
    /** 播放器全屏推荐里点开相关视频（与详情页尾部推荐同一入口）。 */
    val onOpenRelated: (VideoItem) -> Unit = {},
    /**
     * 状态栏下面是否就是播放画面。
     *
     * 沉浸展开时画面铺到状态栏下，需要浅色图标；非沉浸、分屏、上滑收起后
     * 状态栏下是页面底色，图标明暗要跟页面深浅走。
     */
    val onStatusBarOnVideo: (Boolean) -> Unit = {},
)
