package app.islet.client.feature.video.presentation

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface VideoPageOverlayHost {
    val replyEditing: Boolean
    /** 楼中楼是否展开：展开时输入框要画在楼中楼之上，而不是被主评论区盖住。 */
    val commentThreadVisible: Boolean
    var dismissReply: Int
    var danmakuInputClose: Int
}

class VideoPageOverlaySlots(
    val tabs: @Composable BoxScope.() -> Unit,
    /** 楼中楼覆盖层：画在回复条 / 弹幕输入层之下，输入框始终压在最上层。 */
    val thread: @Composable BoxScope.() -> Unit = {},
    val replyBar: @Composable (Modifier) -> Unit,
    /** [visible] 是打开意图：输入面板常驻组合，用展开态驱动，不在点击那一帧才首次构建。 */
    val inputBar: @Composable (Boolean, () -> Unit, Modifier) -> Unit,
)
