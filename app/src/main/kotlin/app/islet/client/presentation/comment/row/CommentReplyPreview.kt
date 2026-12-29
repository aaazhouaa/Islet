package app.islet.client.ui
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.islet.client.core.model.comment.CommentItem
import app.islet.client.feature.settings.presentation.LocalSettingsBindings
import com.aritxonly.teak.common.interaction.blockTouches
import com.aritxonly.teak.common.theme.LocalTeakContentColors

private const val CommentReplyFoldDurationMs = 240

@Composable
internal fun ReplyBlock(item: CommentItem, actions: CommentPreviewActions) {
    if (item.replyCount <= 0) return
    val animate = LocalSettingsBindings.current.animationsEnabled
    val transition = updateTransition(!actions.repliesCollapsed, label = "comment-reply-preview")
    val progress = transition.animateFloat(
        transitionSpec = { if (animate) tween(CommentReplyFoldDurationMs) else snap() },
        label = "comment-reply-fold-progress",
    ) { if (it) 1f else 0f }
    // 全屏面板没有内容页的分组底色：浅色主题的 groupedBackground 是近白色，会在黑面板上糊成一块白斑。
    // 面板里改用和倍速/画质面板相同的半透明灰，和下面的输入框保持一致。
    val replyBackground = if (LocalFullscreenCommentPanel.current) {
        FullscreenCommentPanelFill
    } else {
        LocalTeakContentColors.current.groupedBackground
    }
    // 楼中楼预览块是实心色块，块底边就是这一项视觉上的末梢；
    // 普通评论的末梢是点赞/点踩图标（footer），图标下还有行间距撑着。
    // 所以下边要补在块外面，而不是块内：加在块内只会把灰框拍高，
    // 框底边到下一条评论的距离一点不变。块内仍保持原值（上下 8dp）。
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // 非面板入口沿用分组底色，和详情合集保持一致，避免透明叠色随父背景变化。
            .background(replyBackground)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        val shownPreviews = item.previewReplies.take(2)
        if (shownPreviews.isNotEmpty()) {
            transition.AnimatedVisibility(
                visible = { it },
                modifier = Modifier.blockTouches(actions.repliesCollapsed),
                enter = if (animate) expandVertically(tween(CommentReplyFoldDurationMs), expandFrom = Alignment.Top) else EnterTransition.None,
                exit = if (animate) shrinkVertically(tween(CommentReplyFoldDurationMs), shrinkTowards = Alignment.Top) else ExitTransition.None,
            ) {
                Column {
                    shownPreviews.forEachIndexed { index, reply ->
                        if (index > 0) Spacer(Modifier.height(2.dp))
                        CommentPreviewRow(reply, actions)
                    }
                }
            }
        }
        // 回复全部已经在预览里（≤ 2 条）：展开态不再显示「共 N 条回复 / 收起」；折叠态仍留入口。
        if (actions.repliesCollapsed || item.replyCount > shownPreviews.size) {
            CommentPreviewLinks(item.replyCount, item.upReplied, actions) { progress.value }
        }
    }
    // 框外补的下边距。普通评论的 34dp 里包含 16dp 的点赞/点踩图标（视觉上算内容），
    // 纯空白只有 6+6=12dp；而灰框底边是硬边，下面的每一分都算空白。
    // 所以这里要给到 30dp：30+6+6 = 42dp，比普通评论多 8dp，填上图标占掉的那一截。
    Spacer(Modifier.height(30.dp))
}
