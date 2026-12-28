package app.islet.client.ui
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Checkbox

/** 编辑面板底部工具行：转到动态 / 表情 / @ / 图片 / 发布。 */
@Composable
internal fun CommentComposerToolbar(
    content: CommentComposerContent, actions: CommentComposerActions, showSyncToDynamic: Boolean,
    toggleEmoji: () -> Unit = actions::toggleEmoji,
) {
    val foreground = Color(0xFF666666)
    val enabled = (content.snapshot.draft.isNotBlank() || content.snapshot.pendingImages.isNotEmpty()) &&
        !content.snapshot.sending && !content.snapshot.uploading
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showSyncToDynamic) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.toggleable(
                    value = content.snapshot.syncToDynamic,
                    role = Role.Checkbox,
                    interactionSource = null,
                    indication = null,
                    onValueChange = { actions.toggleSyncToDynamic() },
                ),
            ) {
                Checkbox(
                    state = if (content.snapshot.syncToDynamic) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                    enabled = true,
                    modifier = Modifier.graphicsLayer { scaleX = 0.6f; scaleY = 0.6f }.clearAndSetSemantics {},
                )
                Text("转到动态", color = foreground, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        ComposerIconButton(ComposerIcon.Emoji, foreground, toggleEmoji)
        ComposerIconButton(ComposerIcon.Mention, foreground, actions::insertMention)
        // 楼中楼回复不支持带图（对齐 PiliPlus：只有根评论的输入栏显示图片入口）。
        if (content.replyName == null) {
            ComposerIconButton(ComposerIcon.Image, foreground, actions.pickImage)
        }
        Spacer(Modifier.width(4.dp))
        ComposerPublishButton("发布", enabled, actions::send)
    }
}