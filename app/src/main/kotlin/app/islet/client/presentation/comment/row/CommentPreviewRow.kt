package app.islet.client.ui
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.islet.client.core.model.comment.CommentItem
import androidx.compose.runtime.getValue

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun CommentPreviewRow(reply: CommentItem, actions: CommentPreviewActions) {
    val likes = LocalVideoPageState.current.dependencies.comments.likes
    val view = androidx.compose.ui.platform.LocalView.current
    val bounds = remember(view) { CardBoundsHolder(view) }
    val pointState = remember(reply.rpid) {
        com.aritxonly.teak.common.navigation.TeakMorphMenuState()
    }
    // combinedClickable 的 onLongClick 不给坐标，这里单独记下按下的位置，
    // 菜单才会从手指处展开，而不是贴在这条预览回复的左上角。
    val pressPosition = remember { CardPressPoint() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onPlaced(bounds::attach)
            .pointerInput(reply.rpid) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.pressed } ?: continue
                        pressPosition.value = change.position
                    }
                }
            }
            .clip(RoundedCornerShape(8.dp))
            .commentFlash(reply.rpid, RoundedCornerShape(8.dp))
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = { actions.onReplyToReply(reply) },
                onLongClick = {
                    val point = bounds.value.topLeft + pressPosition.value
                    actions.onLongPressReply(reply, Rect(point, point), pointState)
                },
            )
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // 同样只订阅这条折叠回复自己的值。
        val liked by remember(reply.rpid, reply.liked) {
            derivedStateOf { likes.likedMap[reply.rpid] ?: reply.liked }
        }
        val likeCount by remember(reply.rpid, reply.like) {
            derivedStateOf { likes.countMap[reply.rpid] ?: reply.like }
        }
        CommentPreviewText(reply, liked, likeCount, actions)
    }
}
