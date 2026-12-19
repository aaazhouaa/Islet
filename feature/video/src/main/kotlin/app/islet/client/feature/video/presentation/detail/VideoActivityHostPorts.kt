package app.islet.client.feature.video.presentation

import app.islet.client.core.model.video.VideoItem

/** Activity 只暴露原生窗口/导航动作，Compose 内容不持有生命周期实现。 */
class VideoActivityHostActions(
    val onBack: () -> Unit, val finish: () -> Unit,
    val applyStatusBarStyle: (Boolean) -> Unit, val resyncSystemBars: () -> Unit,
    /** 参数：状态栏下面是否就是播放画面，决定状态栏图标用浅色还是跟页面深浅。 */
    val syncSystemBars: (Boolean) -> Unit, val openVideo: (VideoItem) -> Unit,
    val openedFromVideoPage: () -> Boolean, val hasWindow: () -> Boolean,
    /** 当前是否蜂窝网络：默认清晰度按网络类型二选一，由 Activity 层注入系统读取。 */
    val isCellular: () -> Boolean = { false },
    /** 页面级提示：连播目标不可见时提示并停在当前页。 */
    val toast: (String) -> Unit = {},
)
