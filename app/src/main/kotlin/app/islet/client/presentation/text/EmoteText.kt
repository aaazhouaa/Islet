package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.InlineTextContent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import app.islet.client.core.application.*
import kotlinx.coroutines.launch

@Composable
internal fun EmoteText(content: EmoteTextContent, style: EmoteTextStyle, modifier: Modifier = Modifier,
    decorations: EmoteTextDecorations = EmoteTextDecorations(), onMentionClick: ((Long) -> Unit)? = null,
    /** 评论里的 `13:10` 这类时间点：仅播放器页面提供，点了跳转到对应进度。 */
    onSeek: ((Int) -> Unit)? = null,
    /** 点评论里的关键词/话题：用这个词打开搜索；null 时不标色不可点。 */
    onWordSearchClick: ((String) -> Unit)? = null) {
    val dependencies = LocalRichTextDependencies.current
    // 动态和独立评论页也会直接渲染正文，不应依赖先打开播放器或表情面板。
    androidx.compose.runtime.LaunchedEffect(dependencies.emotes) { dependencies.emotes.ensure() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val linkColor = MiuixTheme.colorScheme.primary
    val text = content.text
    val videoTokens = remember(text) { videoTextTokens(text) }
    val biliTitles = rememberBiliLinkTitles(videoTokens)
    val map = remember(dependencies.emotes.byText, content.extraEmotes) {
        if (content.extraEmotes.isEmpty()) dependencies.emotes.byText else dependencies.emotes.byText + content.extraEmotes
    }
    // 尺寸同样合并：评论自带字典优先（它才是这条正文真实用到的表情包），
    // 全局表情快照只用来补充面板插入的 token。
    val sizes = remember(dependencies.emotes.sizeByText, content.extraEmoteSizes) {
        if (content.extraEmoteSizes.isEmpty()) dependencies.emotes.sizeByText
        else dependencies.emotes.sizeByText + content.extraEmoteSizes
    }
    val analysis = remember(text, map, sizes, content.mentions, content.wordSearches, onMentionClick != null, onSeek != null,
        onWordSearchClick != null) {
        analyzeRichText(text, map, content.mentions, onMentionClick != null,
            timestampClick = onSeek != null, videoTokens = videoTokens, emoteSizes = sizes,
            wordSearches = content.wordSearches, topicSearch = onWordSearchClick != null)
    }
    if (analysis.plainText(decorations.trailingContent != null || decorations.onPrefixClick != null)) {
        PlainEmoteText(text, style, modifier)
        return
    }
    val inline = remember(map, text, style.fontSize) { mutableMapOf<String, InlineTextContent>() }
    val wordSearchColor = com.aritxonly.teak.common.theme.teakAccentTextColor()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val runtime = RichTextRenderContext(content, style, decorations,
        RichTextActions(
            { dependencies.openVideo(context, it) },
            { url -> scope.launch { app.islet.client.openBiliOrExternal(context, url) } },
            onMentionClick, onSeek, onWordSearchClick),
        linkColor, biliTitles, analysis, wordSearchColor, density)
    val annotated = remember(map, sizes, text, content.prefix, style.prefixColor, style.prefixWeight,
        decorations.prefixBadge != null, decorations.prefixColon, decorations.onPrefixClick != null, style.fontSize, decorations.trailingContent != null,
        analysis.mentionList, style.mentionColor, style.replyTargetMentionColor, style.vipMentionColor,
        content.vipMentions, onMentionClick != null, analysis.hasUrl, linkColor, biliTitles, onSeek != null,
        analysis.hasWordSearch, onWordSearchClick != null, wordSearchColor, density) {
        buildRichText(runtime, inline)
    }
    AnnotatedEmoteText(annotated, inline, style, modifier)
}
