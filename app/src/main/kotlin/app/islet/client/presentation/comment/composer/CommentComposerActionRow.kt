package app.islet.client.ui
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aritxonly.teak.common.icons.AppGlyph
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 待发图片的缩略图条：展开式编辑面板与行内输入栏共用；每张右上角按钮移除。 */
@Composable
internal fun CommentComposerImageStrip(
    images: List<Uri>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (images.isEmpty()) return
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        images.forEachIndexed { index, uri ->
            Box(Modifier.size(56.dp)) {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceContainerHigh),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh)
                        .clickable { onRemove(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    AppGlyph(MiuixIcons.Close, colors.onBackgroundVariant, size = 11.dp, contentDescription = "移除图片")
                }
            }
        }
    }
}

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.CommentComposerActionRow(
    content: CommentComposerContent, actions: CommentComposerActions,
) {
    val colors = MiuixTheme.colorScheme
    val draft = content.snapshot.draft
    val sending = content.snapshot.sending
    val uploading = content.snapshot.uploading
    val hasImages = content.snapshot.pendingImages.isNotEmpty()
    Row(
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 楼中楼回复不支持带图（对齐 PiliPlus：只有根评论的输入栏显示图片入口）。
        if (content.replyName == null) {
            ComposerIconButton(
                kind = ComposerIcon.Image,
                tint = if (com.aritxonly.teak.common.theme.LocalTeakControlEmphasis.current) {
                    colors.onBackground.copy(alpha = 0.88f)
                } else colors.onBackgroundVariant,
                onClick = actions.pickImage,
            )
        }
        Spacer(Modifier.width(1.dp))
        ComposerIconButton(
            kind = ComposerIcon.Send,
            tint = if ((draft.isNotBlank() || hasImages) &&
                !sending && !uploading
            ) {
                colors.primary
            } else {
                if (com.aritxonly.teak.common.theme.LocalTeakControlEmphasis.current) {
                    colors.onBackground.copy(alpha = 0.28f)
                } else colors.outline
            },
            onClick = actions::send,
        )
    }
}
