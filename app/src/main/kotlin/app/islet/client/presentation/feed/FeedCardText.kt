package app.islet.client.ui
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.core.model.feed.FeedItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FeedCardText(item: FeedItem, expanded: Boolean) {
    val colors = MiuixTheme.colorScheme

    if (item.moduleTag.isNotBlank()) {
        Text(item.moduleTag, color = colors.primary, fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp))
    }

    if (item.title.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title.trim(),
            color = colors.onBackground,
            fontSize = 15.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (item.text.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        EmoteText(
            content = EmoteTextContent(
                // 接口正文常以空行结尾；直接渲染会给最后一行再留一整行高度，
                // 看起来就是文字和下面视频中间空了一大块。
                text = item.text.trimEnd(),
                extraEmotes = item.emotes,
                extraEmoteSizes = item.emoteSizes,
            ),
            style = EmoteTextStyle(
                color = colors.onBackground,
                fontSize = 15.5.sp,
                lineHeight = 23.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
            ),
        )
    }

}
