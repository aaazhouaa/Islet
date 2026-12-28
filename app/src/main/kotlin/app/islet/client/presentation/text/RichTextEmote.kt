package app.islet.client.ui
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import app.islet.client.core.application.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 与 PiliPlus 一致：表情固定 20dp × size（普通 20dp、大表情 40dp），不随正文字号缩小。 */
private val EmoteUnitSize = 20.dp

internal fun AnnotatedString.Builder.appendRichEmote(runtime: RichTextRenderContext, inline: MutableMap<String, InlineTextContent>, hit: RichTextHit, key: String) {
    val token = hit.emoteToken.orEmpty()
    // 占位高度同时决定行高：大表情不把 Placeholder 撑到 40dp 就会被上一行裁掉。
    val edge = with(runtime.density) { (EmoteUnitSize * hit.emoteSize.coerceAtLeast(1)).toSp() }
    appendInlineContent(key, "[$token]")
    inline[key] = InlineTextContent(
        Placeholder(
            width = edge,
            height = edge,
            placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
        ),
    ) { _ ->
        // 深色下表情图跟正文亮色文字同一档 80%：彩色贴图原样铺在 OLED 黑底上过亮。
        val emoteAlpha = if (MiuixTheme.colorScheme.background.luminance() < 0.5f) 0.8f else 1f
        AsyncImage(
            model = hit.emoteUrl,
            imageLoader = emoteImageLoader(),
            contentDescription = token,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(1.dp).alpha(emoteAlpha),
        )
    }

}
