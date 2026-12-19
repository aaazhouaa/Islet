package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp

data class VideoActionIcons(
    /** 点赞/点踩/收藏同时提供空心与实心两套：未操作时空心，激活后换实心。 */
    val like: (Boolean) -> Int, val dislike: (Boolean) -> Int,
    val coin: Int, val favorite: (Boolean) -> Int, val share: Int,
    /** 下载（缓存）与稍后再看从播放器「更多」面板搬到互动栏，图标由装配层提供。 */
    val download: Int, val watchLater: Int,
)
data class VideoMetadataAppearance(val accentColor: Color, val icons: VideoActionIcons)

/** 缓存键沿用原标题映射，保留原remember失效边界，注解与导航策略由app装配。 */
class VideoDescriptionLinks(val cacheKey: Any?, val annotate: (String) -> AnnotatedString)

/** 只提供既有图片/图标/链接策略，不持有业务状态或另一个 Activity 实例。 */
class VideoMetadataSlots(
    val avatar: @Composable (String, Modifier) -> Unit,
    val metric: @Composable (Boolean, Color, Dp) -> Unit,
    val links: @Composable (String, Color) -> VideoDescriptionLinks,
    val copyDescription: (String) -> Unit,
    /** 长按 BV 号等短文本：直接整段复制，不进入文字选择模式。 */
    val copyText: (String) -> Unit = copyDescription,
)
