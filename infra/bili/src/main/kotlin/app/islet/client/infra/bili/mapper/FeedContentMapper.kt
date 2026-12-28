package app.islet.client.infra.bili.mapper

import org.json.JSONArray
import org.json.JSONObject
import app.islet.client.core.model.feed.*
import app.islet.client.core.model.video.*
import app.islet.client.infra.bili.biliImage as image
import app.islet.client.infra.bili.biliAvatar as avatar
import app.islet.client.infra.bili.parseBiliCountText as parseCountText
import app.islet.client.infra.bili.parseBiliDurationText as parseDurationText
import app.islet.client.infra.bili.cancellableCatching

internal data class FeedContent(
    val title: String, val text: String, val images: Map<String, Double?>,
    val emotes: Map<String, String> = emptyMap(), val emoteSizes: Map<String, Int> = emptyMap(),
)

internal fun parseFeedContent(major: FeedMajor, desc: JSONObject?): FeedContent {
    val opus = major.opus
    val article = major.article
    val common = major.common
    val pgc = major.pgc
    val live = major.live
    val medialist = major.medialist
    val courses = major.courses
    val music = major.music
    // 图文 opus：feed 在 itemOpusStyle 下把标题 / 正文放在 major.opus 里，
    // 只读 module_dynamic.desc 会出现“很多内容显示不出来”。
    val descText = desc?.s("text").orEmpty()
    val opusSummaryObj = opus?.optJSONObject("summary")
    val opusSummary = opusSummaryObj?.s("text").orEmpty()
    val title = opus?.s("title").orEmpty()
        .ifBlank { article?.s("title").orEmpty() }
        .ifBlank { common?.s("title").orEmpty() }
        .ifBlank { live?.s("title").orEmpty() }
        .ifBlank { medialist?.s("title").orEmpty() }
        .ifBlank { courses?.s("title").orEmpty() }
        .ifBlank { music?.s("title").orEmpty() }
    val text = descText
        .ifBlank { opusSummary }
        .ifBlank { article?.s("desc").orEmpty() }
        .ifBlank { common?.s("desc").orEmpty() }
        .ifBlank { common?.s("summary").orEmpty() }
        .ifBlank { pgc?.s("desc").orEmpty() }
        .ifBlank { medialist?.s("desc").orEmpty() }
        .ifBlank { music?.s("desc").orEmpty() }
    val emotes = mutableMapOf<String, String>()
    val emoteSizes = mutableMapOf<String, Int>()
    addRichEmotes(desc?.optJSONArray("rich_text_nodes"), emotes, emoteSizes)
    addRichEmotes(opusSummaryObj?.optJSONArray("rich_text_nodes"), emotes, emoteSizes)
    return FeedContent(title, text, feedImages(major), emotes, emoteSizes)
}

/**
 * 动态/图文正文里的表情节点：`RICH_TEXT_NODE_TYPE_EMOJI` 自带图片与尺寸，
 * 不依赖个人表情面板是否下载了该表情包（对齐 PiliPlus 的 rich_text_nodes 渲染）。
 */
private fun addRichEmotes(nodes: JSONArray?, emotes: MutableMap<String, String>, sizes: MutableMap<String, Int>) {
    for (node in nodes.objects()) {
        if (node.s("type") != "RICH_TEXT_NODE_TYPE_EMOJI") continue
        val emoji = node.optJSONObject("emoji") ?: continue
        val token = node.s("text").ifBlank { node.s("orig_text") }.ifBlank { emoji.s("text") }
            .removeSurrounding("[", "]").trim()
        // 与 PiliPlus 一致：动图优先 webp / gif，再退到静态图标。
        val url = emoji.s("webp_url").ifBlank { emoji.s("gif_url") }
            .ifBlank { emoji.s("icon_url") }.ifBlank { emoji.s("url") }
        if (token.isBlank() || url.isBlank()) continue
        emotes.putIfAbsent(token, image(url))
        sizes.putIfAbsent(token, emoji.optInt("size", 1).takeIf { it > 0 } ?: 1)
    }
}

/** 保留图片顺序与原图地址，另取宽高供列表选缩略图。 */
private fun feedImages(major: FeedMajor): Map<String, Double?> = buildMap {
    fun addImage(url: String, metadata: JSONObject? = null) {
        if (url.isBlank()) return
        val key = image(url, 0)
        val width = metadata?.optInt("width") ?: 0
        val height = metadata?.optInt("height") ?: 0
        val ratio = if (width > 0 && height > 0) width.toDouble() / height else null
        if (this[key] == null) put(key, ratio)
    }
    major.value?.optJSONObject("draw")?.optJSONArray("items")?.objects()?.forEach {
        addImage(it.s("src"), it)
    }
    major.opus?.optJSONArray("pics")?.objects()?.forEach {
        addImage(it.s("url"), it)
    }
    major.article?.optJSONArray("covers")?.let { covers ->
        for (i in 0 until covers.length()) {
            val value = covers.opt(i)
            val url = when (value) {
                is String -> value
                is JSONObject -> value.s("url")
                else -> ""
            }
            addImage(url)
        }
    }
    addImage(major.common?.s("cover").orEmpty())
    addImage(major.live?.s("cover").orEmpty())
    addImage(major.medialist?.s("cover").orEmpty())
    addImage(major.courses?.s("cover").orEmpty())
    addImage(major.music?.s("cover").orEmpty())
}
