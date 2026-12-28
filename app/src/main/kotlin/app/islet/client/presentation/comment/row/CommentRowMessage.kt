package app.islet.client.ui
import app.islet.client.navigateToSpace
import app.islet.client.openSearch
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.core.model.comment.CommentItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommentRowMessage(item: CommentItem, onSeek: ((Int) -> Unit)? = null) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val photo = LocalPhotoViewer.current
    val view = androidx.compose.ui.platform.LocalView.current
    // 关闭后关键词与话题都按普通文本渲染，不改变上一版的阅读体验。
    val wordSearchEnabled = app.islet.client.feature.settings.presentation.LocalSettingsBindings.current.commentWordSearch
    EmoteText(
        content = EmoteTextContent(
            text = item.message,
            extraEmotes = item.emotes,
            extraEmoteSizes = item.emoteSizes,
            // 评论区 @ 不再用蓝色：普通用户灰、大会员主题色，和用户名同一套规则。
            mentions = remember(item.mentions) {
            item.mentions.associate { it.name to it.mid }
        },
            vipMentions = remember(item.mentions) {
            item.mentions.filter { it.isVip }.map { it.name }.toSet()
        },
            wordSearches = if (wordSearchEnabled) item.wordSearches else emptyList(),
        ),
        style = EmoteTextStyle(
            color = colors.onBackground,
            fontSize = CommentTypography.bodySize,
            lineHeight = CommentTypography.bodyLineHeight,
            fontWeight = FontWeight.Normal,
            // 正文里的 @（含「回复 @某人」）统一主题色，不再区分大会员；
            // 深色模式下 primary 自身已降到 80%。
            mentionColor = colors.primary,
            replyTargetMentionColor = colors.primary,
            vipMentionColor = colors.primary,
        ),
        onMentionClick = { mid ->
            if (mid > 0L) {
                navigateToSpace(context, mid)
            }
        },
        onSeek = onSeek,
        onWordSearchClick = if (wordSearchEnabled) {
            { keyword: String -> openSearch(context, keyword) }
        } else null,
    )
    if (item.pictures.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        CommentPictures(item.pictures) { index, rect, radius, origins ->
            // 独立楼中楼窗口的坐标需换算到全屏预览窗口。
            val screen = IntArray(2)
            val window = IntArray(2)
            view.getLocationOnScreen(screen)
            view.getLocationInWindow(window)
            val offset = androidx.compose.ui.geometry.Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
            photo.open(item.pictures, index, rect.translate(offset), radius, origins.map { it?.translate(offset) }, reportable = true)

        }
    }
}
