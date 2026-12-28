package app.islet.client.core.application

import app.islet.client.core.application.videoTextUrls
import app.islet.client.core.application.videoTextTokens
import app.islet.client.core.application.trimVideoTextToken
import app.islet.client.core.model.comment.CommentWordSearch

internal val EmoteToken = Regex("\\[([^\\]]+)]")

data class RichTextHit(
    val start: Int, val end: Int, val emoteToken: String? = null, val emoteUrl: String? = null,
    val mentionName: String? = null, val mentionMid: Long = 0L, val linkUrl: String? = null, val video: Boolean = false,
    /** 评论里的时间点（如 13:10）：点了跳到视频对应进度。 */
    val timestampSeconds: Int? = null,
    /** 服务端标记的关键词/话题：点击后用这个词进搜索。 */
    val wordKeyword: String? = null,
    /** 表情尺寸（1 普通、2 大表情）；渲染按它决定占位大小。 */
    val emoteSize: Int = 1,
)
data class RichTextAnalysis(
    val hits: List<RichTextHit>, val hasEmote: Boolean, val hasMention: Boolean, val hasUrl: Boolean,
    val mentionList: List<Map.Entry<String, Long>>,
    val hasTimestamp: Boolean = false,
    val hasWordSearch: Boolean = false,
) {
    fun plainText(trailing: Boolean) = !hasEmote && !hasMention && !hasUrl && !hasTimestamp && !hasWordSearch && !trailing
}

/**
 * 评论正文里的视频时间点：`13:10` / `1:02:33`，冒号中英文都认。
 *
 * 前后不能紧挨数字或冒号，避免把 URL、日期、长数字串中的片段误判成时间。
 */
private val CommentTimestamp = Regex("""(\d{1,3})\s*[:：]\s*(\d{1,2})(?:\s*[:：]\s*(\d{1,2}))?""")

/** 把命中区间解析成秒数；分钟/秒越界返回 null。 */
private fun timestampSeconds(match: MatchResult): Int? {
    val first = match.groupValues[1].toIntOrNull() ?: return null
    val second = match.groupValues[2].toIntOrNull() ?: return null
    val third = match.groupValues.getOrNull(3)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
    return if (third == null) {
        if (second >= 60) null else first * 60 + second
    } else {
        if (second >= 60 || third >= 60) null else first * 3600 + second * 60 + third
    }
}

private fun addRichTimestamps(hits: MutableList<RichTextHit>, text: String) {
    for (match in CommentTimestamp.findAll(text)) {
        val start = match.range.first
        val end = match.range.last + 1
        // 前后紧挨数字/冒号说明只是长串的一部分，不是独立时间点。
        if (start > 0 && (text[start - 1].isDigit() || text[start - 1] == ':' || text[start - 1] == '：')) continue
        if (end < text.length && (text[end].isDigit() || text[end] == ':' || text[end] == '：')) continue
        val seconds = timestampSeconds(match) ?: continue
        if (hits.any { it.start < end && start < it.end }) continue
        hits += RichTextHit(start, end, timestampSeconds = seconds)
    }
}

/** 优先级、去重与首次 indexOf 均保留原逻辑；这里只决定区间，不依赖 Compose。 */
fun analyzeRichText(
    text: String, emotes: Map<String, String>, mentions: Map<String, Long>, mentionClick: Boolean,
    /** 只有当前页面能把时间点转成 seek 时才标色；动态详情等无播放器的地方保持纯文本。 */
    timestampClick: Boolean = false,
    videoTokens: List<String> = videoTextTokens(text),
    /** 表情尺寸表（与 emotes 同键，2 为大表情）；不传时全部按普通表情渲染。 */
    emoteSizes: Map<String, Int> = emptyMap(),
    /** 服务端下发的可搜索关键词；为空时不标色。 */
    wordSearches: List<CommentWordSearch> = emptyList(),
    /** #话题# 是否也做成点击搜索；关闭时按纯文本渲染。 */
    topicSearch: Boolean = true,
): RichTextAnalysis {
    val compiled = mentionPattern(mentions, mentionClick)
    val mentionRegex = compiled.pattern
    val mentionList = compiled.list
    val hits = mutableListOf<RichTextHit>()
    val hasUrl = addRichLinks(hits, text, videoTokens)
    val mayHaveEmote = emotes.isNotEmpty() && '[' in text && ']' in text
    if (mayHaveEmote) addRichEmotes(hits, text, emotes, emoteSizes)
    if (mentionRegex != null) addRichMentions(hits, text, mentionRegex, mentions)
    if (wordSearches.isNotEmpty()) addRichWordSearches(hits, text, wordSearches)
    if (topicSearch && '#' in text) addRichTopics(hits, text)
    if (timestampClick) addRichTimestamps(hits, text)
    if (hits.size > 1) hits.sortBy { it.start }
    return RichTextAnalysis(hits, mayHaveEmote && EmoteToken.containsMatchIn(text),
        mentionClick && mentionRegex?.containsMatchIn(text) == true, hasUrl, mentionList,
        timestampClick && hits.any { it.timestampSeconds != null },
        hits.any { it.wordKeyword != null })
}

fun collectRichLinks(text: String): List<RichTextHit> {
    val hits = mutableListOf<RichTextHit>()
    addRichLinks(hits, text, videoTextTokens(text))
    return hits
}

private fun addRichLinks(hits: MutableList<RichTextHit>, text: String, tokens: List<String>): Boolean {
    var hasUrl = false
    for (match in videoTextUrls.findAll(text)) {
        // 即使短到不能点开的 URL，也仍走原来的富文本显示路径。
        hasUrl = true
        val url = trimVideoTextToken(match.value)
        if (url.length <= "https://".length) continue
        hits += RichTextHit(match.range.first, match.range.first + url.length, linkUrl = url)
    }
    for (token in tokens) {
        val start = text.indexOf(token)
        if (start < 0) continue
        val end = start + token.length
        if (hits.any { it.start < end && start < it.end }) continue
        hits += RichTextHit(start, end, linkUrl = token, video = true)
    }
    return hasUrl || tokens.isNotEmpty()
}

/**
 * 表情正则是按「当前账号表情快照」整体编译的：一屏评论共用同一份 map，
 * 每条评论都重新排序 + 编译一次会白白多出几百毫秒。这里按 map 实例缓存一份，
 * 快照替换（登录/刷新表情）时自然失效。
 */
private class CompiledEmotes(val source: Map<String, String>, val pattern: Regex?)
private var compiledEmotes: CompiledEmotes? = null

@Synchronized
private fun emotePattern(emotes: Map<String, String>): Regex? {
    compiledEmotes?.let { if (it.source === emotes) return it.pattern }
    // 评论自带的字典足以显示未下载的表情；完整名称可能包含内层括号。
    val tokens = emotes.keys.map { it.removeSurrounding("[", "]") }
        .filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }
    val pattern = if (tokens.isEmpty()) null
        else Regex(tokens.joinToString("|") { Regex.escape("[$it]") })
    compiledEmotes = CompiledEmotes(emotes, pattern)
    return pattern
}

private fun addRichEmotes(
    hits: MutableList<RichTextHit>, text: String, emotes: Map<String, String>, sizes: Map<String, Int>,
) {
    val pattern = emotePattern(emotes) ?: return
    for (match in pattern.findAll(text)) {
        val token = match.value.removeSurrounding("[", "]")
        val url = emotes[token] ?: emotes[match.value] ?: continue
        val start = match.range.first; val end = match.range.last + 1
        if (hits.any { it.start < end && start < it.end }) continue
        // 字典键可能带方括号（私信 e_infos.text 就是 `[表情]`），尺寸同样两种键都认。
        hits += RichTextHit(start, end, emoteToken = token, emoteUrl = url, emoteSize = sizes[token] ?: sizes[match.value] ?: 1)
    }
}

/** 提及名单同样按账号快照缓存：一屏评论共用一份 map，不该每条都重排 + 编译。 */
private class CompiledMentions(
    val source: Map<String, Long>,
    val enabled: Boolean,
    val list: List<Map.Entry<String, Long>>,
    val pattern: Regex?,
)
private var compiledMentions: CompiledMentions? = null

@Synchronized
private fun mentionPattern(mentions: Map<String, Long>, mentionClick: Boolean): CompiledMentions {
    compiledMentions?.let {
        if (it.enabled == mentionClick && it.source === mentions) return it
    }
    val list = if (mentionClick) mentions.entries.sortedByDescending { it.key.length } else emptyList()
    val pattern = if (list.isEmpty()) null
        else Regex("@(" + list.joinToString("|") { Regex.escape(it.key) } + ")")
    return CompiledMentions(mentions, mentionClick, list, pattern).also { compiledMentions = it }
}

private fun addRichMentions(hits: MutableList<RichTextHit>, text: String, regex: Regex, mentions: Map<String, Long>) {
    for (match in regex.findAll(text)) {
        val name = match.groupValues[1]
        val mid = mentions[name] ?: continue
        val start = match.range.first; val end = match.range.last + 1
        if (hits.any { it.start < end && start < it.end }) continue
        hits += RichTextHit(start, end, mentionName = name, mentionMid = mid)
    }
}

private fun addWordHit(hits: MutableList<RichTextHit>, start: Int, end: Int, keyword: String) {
    if (hits.any { it.start < end && start < it.end }) return
    hits += RichTextHit(start, end, wordKeyword = keyword)
}

/** 服务端给的关键词可能是正文里反复出现的短词；match_once 时只标第一次。 */
private fun addRichWordSearches(hits: MutableList<RichTextHit>, text: String, words: List<CommentWordSearch>) {
    for (word in words) {
        if (word.text.isEmpty()) continue
        if (word.once) {
            val start = text.indexOf(word.text)
            if (start >= 0) addWordHit(hits, start, start + word.text.length, word.keyword)
            continue
        }
        var from = 0
        while (from < text.length) {
            val start = text.indexOf(word.text, from)
            if (start < 0) break
            addWordHit(hits, start, start + word.text.length, word.keyword)
            from = start + word.text.length
        }
    }
}

/** 正文里的话题 `#xxx#`：点一下按话题名搜索（服务端没给 jump_url 也能点）。 */
private val CommentTopic = Regex("#([^#\\s]{1,30})#")

private fun addRichTopics(hits: MutableList<RichTextHit>, text: String) {
    for (match in CommentTopic.findAll(text)) {
        val keyword = match.groupValues[1]
        val start = match.range.first
        addWordHit(hits, start, match.range.last + 1, keyword)
    }
}
