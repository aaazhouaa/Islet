package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.article.ArticleBlock
import app.islet.client.core.model.article.ArticleDetail
import app.islet.client.core.model.article.ArticleImage
import app.islet.client.core.model.article.ArticleRun
import org.json.JSONArray
import org.json.JSONObject

/**
 * 专栏正文有三种来源（实测 `/x/article/view`）：
 * - 新文章：`opus.content.paragraphs`（结构化段落）；
 * - JSON 排版：`type == 3` 时的 `ops`（Quill delta）；
 * - 旧文章：`content` 是 HTML。
 * 全部归一成 [ArticleBlock]，页面不再关心来源。
 */
internal fun articleDetailFromJson(cvid: Long, data: JSONObject): ArticleDetail {
    val author = data.optJSONObject("author")
    val stats = data.optJSONObject("stats")
    return ArticleDetail(
        id = cvid,
        title = data.s("title"),
        authorMid = author?.l("mid") ?: 0L,
        authorName = author?.s("name").orEmpty(),
        authorFace = author?.s("face").orEmpty(),
        publishTime = data.l("publish_time"),
        summary = data.s("summary"),
        banner = data.s("banner_url"),
        view = stats?.l("view") ?: 0L,
        reply = stats?.l("reply") ?: 0L,
        like = stats?.l("like") ?: 0L,
        coin = stats?.l("coin") ?: 0L,
        favorite = stats?.l("favorite") ?: 0L,
        dynId = data.s("dyn_id_str"),
        blocks = articleBlocksFromJson(data),
    )
}

internal fun articleBlocksFromJson(data: JSONObject): List<ArticleBlock> {
    val paragraphs = data.optJSONObject("opus")
        ?.optJSONObject("content")?.optJSONArray("paragraphs")
    if (paragraphs != null && paragraphs.length() > 0) {
        return paragraphs.objects().mapNotNull(::opusParagraphBlock)
    }
    val ops = data.optJSONArray("ops")
    if (ops != null && ops.length() > 0) return opsBlocks(ops)
    val content = data.s("content")
    if (content.isBlank()) return emptyList()
    return if ('<' in content) articleBlocksFromHtml(content) else plainBlocks(content)
}

private fun opusParagraphBlock(paragraph: JSONObject): ArticleBlock? = when (paragraph.optInt("para_type", 0)) {
    1 -> paragraphBlock(runsFromText(paragraph.optJSONObject("text")))
    2 -> imagesFromPic(paragraph.optJSONObject("pic"))
    3 -> ArticleBlock.Divider
    9 -> {
        val text = paragraph.optJSONObject("heading") ?: paragraph.optJSONObject("text")
        val level = (paragraph.optJSONObject("format")?.optInt("heading_type", 1) ?: 1).coerceIn(1, 3)
        paragraphBlock(runsFromText(text), heading = level)
    }
    else -> paragraph.optJSONObject("code")?.let { ArticleBlock.Code(it.s("content"), it.s("lang")) }
        ?: quoteBlock(paragraph.optJSONObject("blockquote"))
        ?: linkCardBlock(paragraph.optJSONObject("link_card"))
        ?: listBlock(paragraph.optJSONObject("list"))
}

private fun paragraphBlock(
    runs: List<ArticleRun>, heading: Int = 0, quote: Boolean = false,
): ArticleBlock? = mergeRuns(runs).takeIf { merged -> merged.any { it.text.isNotBlank() } }
    ?.let { ArticleBlock.Paragraph(it, heading = heading, quote = quote) }

private fun runsFromText(text: JSONObject?): List<ArticleRun> =
    runsFromNodes(text?.optJSONArray("nodes"))

private fun runsFromNodes(nodes: JSONArray?): List<ArticleRun> =
    nodes?.objects().orEmpty().mapNotNull { node ->
        val word = node.optJSONObject("word")
        val link = node.optJSONObject("link")
        val style = word?.optJSONObject("style")
        val text = word?.s("words")?.takeIf { it.isNotEmpty() }
            ?: link?.s("show_text")?.takeIf { it.isNotEmpty() }
        text?.let {
            ArticleRun(
                text = it,
                link = link?.s("link").orEmpty(),
                bold = style?.optBoolean("bold") == true,
                italic = style?.optBoolean("italic") == true,
            )
        }
    }

private fun imagesFromPic(pic: JSONObject?): ArticleBlock? {
    if (pic == null) return null
    val list = pic.optJSONArray("pics")?.objects().orEmpty().map(::imageFromJson)
    val images = if (list.isNotEmpty()) list else listOfNotNull(imageFromJson(pic).takeIf { it.url.isNotEmpty() })
    if (images.isEmpty()) return null
    return ArticleBlock.Images(images, style = pic.optInt("style", 0))
}

private fun imageFromJson(json: JSONObject) = ArticleImage(
    url = json.s("url").let(::normalizeImageUrl),
    width = json.optDouble("width", 0.0),
    height = json.optDouble("height", 0.0),
    caption = json.s("comment"),
)

private fun quoteBlock(quote: JSONObject?): ArticleBlock? {
    if (quote == null) return null
    val runs = quote.optJSONArray("children")?.objects().orEmpty()
        .flatMap { runsFromText(it.optJSONObject("text")) }
    return paragraphBlock(runs, quote = true)
}

private fun listBlock(list: JSONObject?): ArticleBlock? {
    if (list == null) return null
    val ordered = list.optInt("style", 0) != 0
    val runs = ArrayList<ArticleRun>()
    list.optJSONArray("items")?.objects().orEmpty().forEachIndexed { index, item ->
        val itemRuns = runsFromNodes(item.optJSONArray("nodes"))
        if (itemRuns.isEmpty()) return@forEachIndexed
        runs += ArticleRun(if (ordered) "${index + 1}. " else "• ")
        runs += itemRuns
        runs += ArticleRun("\n")
    }
    list.optJSONArray("children")?.objects().orEmpty().forEach { child ->
        child.optJSONArray("children")?.objects().orEmpty().forEach { paragraph ->
            runsFromText(paragraph.optJSONObject("text")).forEach { runs += it }
            runs += ArticleRun("\n")
        }
    }
    return paragraphBlock(runs)
}

private fun linkCardBlock(holder: JSONObject?): ArticleBlock? {
    val card = holder?.optJSONObject("card") ?: return null
    val type = card.s("type")
    val url = card.s("jump_url")
    return when {
        type == "video" -> {
            val bvid = card.optJSONObject("ugc")?.s("id_str")
                ?: Regex("(?i)BV[0-9A-Za-z]{10}").find(url)?.value
            bvid?.let(ArticleBlock::Video)
        }
        type == "opus" || type == "article" -> {
            Regex("/opus/(\\d+)").find(url)?.groupValues?.getOrNull(1)?.let(ArticleBlock::Dynamic)
                ?: Regex("cv(\\d+)", RegexOption.IGNORE_CASE).find(url)?.groupValues?.getOrNull(1)
                    ?.toLongOrNull()?.let(ArticleBlock::Article)
        }
        else -> url.takeIf { it.isNotBlank() }?.let { link ->
            card.optJSONObject("item_null")?.s("text").orEmpty()
                .takeIf { it.isNotBlank() }?.let { ArticleBlock.Paragraph(listOf(ArticleRun(it, link = link))) }
        }
    }
}

private fun opsBlocks(ops: JSONArray): List<ArticleBlock> {
    val blocks = ArrayList<ArticleBlock>()
    val runs = ArrayList<ArticleRun>()

    fun flush() {
        paragraphBlock(runs)?.let(blocks::add)
        runs.clear()
    }

    ops.objects().forEach { op ->
        val attributes = op.optJSONObject("attributes")
        when (val insert = op.opt("insert")) {
            is String -> if (insert.isNotEmpty()) {
                runs += ArticleRun(
                    text = insert,
                    bold = attributes?.optBoolean("bold") == true,
                    italic = attributes?.optBoolean("italic") == true,
                )
            }
            is JSONObject -> {
                flush()
                opsCardBlock(insert, attributes?.s("class").orEmpty())?.let(blocks::add)
            }
        }
    }
    flush()
    return blocks
}

private fun opsCardBlock(insert: JSONObject, className: String): ArticleBlock? {
    val key = insert.keys().asSequence().firstOrNull { it.endsWith("-card") } ?: return null
    val card = insert.optJSONObject(key) ?: return null
    val id = card.s("id")
    return when {
        className.contains("article-card") || key == "article-card" ->
            id.removePrefix("cv").toLongOrNull()?.let(ArticleBlock::Article)
        className.contains("video-card") || key == "video-card" ->
            Regex("(?i)BV[0-9A-Za-z]{10}").find(id)?.value?.let(ArticleBlock::Video)
        className.contains("vote-card") || key == "vote-card" ->
            id.toLongOrNull()?.let(ArticleBlock::Vote)
        else -> null
    }
}

private fun plainBlocks(content: String): List<ArticleBlock> =
    content.split('\n').mapNotNull { line ->
        line.trim().takeIf { it.isNotEmpty() }?.let { ArticleBlock.Paragraph(listOf(ArticleRun(it))) }
    }

/** 旧专栏正文的 HTML 只覆盖编辑器会产出的常见块：段落、图片、标题、引用、代码、列表与链接。 */
internal fun articleBlocksFromHtml(html: String): List<ArticleBlock> {
    val blocks = ArrayList<ArticleBlock>()
    val runs = ArrayList<ArticleRun>()
    var heading = 0
    var quote = false

    fun flush() {
        paragraphBlock(runs, heading = heading, quote = quote)?.let(blocks::add)
        runs.clear()
        heading = 0
        quote = false
    }

    var pos = 0
    while (pos < html.length) {
        val lt = html.indexOf('<', pos)
        if (lt < 0) {
            appendText(runs, html.substring(pos))
            break
        }
        if (lt > pos) appendText(runs, html.substring(pos, lt))
        val gt = html.indexOf('>', lt)
        if (gt < 0) {
            appendText(runs, html.substring(lt))
            break
        }
        val raw = html.substring(lt + 1, gt).trim()
        val closing = raw.startsWith("/")
        val name = raw.removePrefix("/").trim().substringBefore(' ').substringBefore('/').lowercase()
        val tagEnd = gt + 1
        when {
            name == "script" || name == "style" -> {
                val end = html.indexOf("</$name>", tagEnd)
                pos = if (end < 0) html.length else end + name.length + 3
            }
            name == "figure" && !closing -> {
                flush()
                val end = html.indexOf("</figure>", tagEnd).let { if (it < 0) html.length else it }
                figureImages(html.substring(tagEnd, end))?.let(blocks::add)
                pos = if (end == html.length) end else end + 9
            }
            name == "img" && !closing -> {
                flush()
                imageFromHtml(raw)?.let { blocks += ArticleBlock.Images(listOf(it)) }
                pos = tagEnd
            }
            name == "pre" && !closing -> {
                flush()
                val end = html.indexOf("</pre>", tagEnd).let { if (it < 0) html.length else it }
                val code = stripTags(html.substring(tagEnd, end))
                if (code.isNotBlank()) blocks += ArticleBlock.Code(code.trim('\n'))
                pos = if (end == html.length) end else end + 6
            }
            name.length == 2 && name[0] == 'h' && name[1] in '1'..'4' -> {
                if (closing) flush() else { flush(); heading = name[1] - '0' }
                pos = tagEnd
            }
            name == "blockquote" -> {
                if (closing) flush() else { flush(); quote = true }
                pos = tagEnd
            }
            name == "p" || name == "div" -> {
                flush()
                pos = tagEnd
            }
            name == "br" -> {
                runs += ArticleRun("\n")
                pos = tagEnd
            }
            name == "li" && !closing -> {
                flush()
                runs += ArticleRun("• ")
                pos = tagEnd
            }
            name == "li" && closing -> { flush(); pos = tagEnd }
            name == "a" && !closing -> {
                val href = parseAttributes(raw)["href"].orEmpty()
                val end = html.indexOf("</a>", tagEnd).let { if (it < 0) html.length else it }
                appendText(runs, html.substring(tagEnd, end), link = href)
                pos = if (end == html.length) end else end + 4
            }
            (name == "strong" || name == "b" || name == "em" || name == "i") && !closing -> {
                val end = html.indexOf("</$name>", tagEnd).let { if (it < 0) html.length else it }
                val bold = name == "strong" || name == "b"
                appendText(runs, html.substring(tagEnd, end), bold = bold, italic = !bold)
                pos = if (end == html.length) end else end + name.length + 3
            }
            else -> pos = tagEnd
        }
    }
    flush()
    return blocks
}

private fun figureImages(inner: String): ArticleBlock? {
    val img = Regex("<img[^>]*>", RegexOption.IGNORE_CASE).find(inner)?.value
        ?: return null
    val image = imageFromHtml(img) ?: return null
    val caption = Regex("<figcaption[^>]*>(.*?)</figcaption>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        .find(inner)?.groupValues?.getOrNull(1)
        ?.let { stripTags(it).trim() }.orEmpty()
    return ArticleBlock.Images(listOf(image.copy(caption = caption)))
}

private fun imageFromHtml(tag: String): ArticleImage? {
    val attrs = parseAttributes(tag)
    val src = attrs["src"].orEmpty().takeIf { it.isNotBlank() } ?: return null
    return ArticleImage(
        url = normalizeImageUrl(src),
        width = attrs["width"]?.toDoubleOrNull() ?: 0.0,
        height = attrs["height"]?.toDoubleOrNull() ?: 0.0,
    )
}

private fun appendText(
    runs: MutableList<ArticleRun>, raw: String, link: String = "", bold: Boolean = false, italic: Boolean = false,
) {
    val text = decodeEntities(stripTags(raw)).replace('\u00a0', ' ')
    if (text.isEmpty()) return
    runs += ArticleRun(text, link = link, bold = bold, italic = italic)
}

private fun mergeRuns(runs: List<ArticleRun>): List<ArticleRun> {
    if (runs.isEmpty()) return runs
    val merged = ArrayList<ArticleRun>(runs.size)
    runs.forEach { run ->
        val last = merged.lastOrNull()
        if (last != null && last.link == run.link && last.bold == run.bold && last.italic == run.italic) {
            merged[merged.size - 1] = last.copy(text = last.text + run.text)
        } else {
            merged += run
        }
    }
    return trimRuns(merged)
}

private fun trimRuns(runs: List<ArticleRun>): List<ArticleRun> {
    if (runs.isEmpty()) return runs
    val result = runs.toMutableList()
    result[0] = result[0].copy(text = result[0].text.trimStart())
    val lastIndex = result.lastIndex
    result[lastIndex] = result[lastIndex].copy(text = result[lastIndex].text.trimEnd())
    return result.filter { it.text.isNotEmpty() }
}

private fun stripTags(text: String): String = text.replace(Regex("<[^>]*>"), "")

private val attributeRegex = Regex("([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
private fun parseAttributes(tag: String): Map<String, String> =
    attributeRegex.findAll(tag).associate { match ->
        match.groupValues[1].lowercase() to (match.groupValues[3].ifEmpty {
            match.groupValues[4].ifEmpty { match.groupValues[5] }
        })
    }

private fun normalizeImageUrl(url: String): String {
    val trimmed = url.trim()
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        else -> trimmed
    }
}

private fun decodeEntities(text: String): String {
    if ('&' !in text) return text
    var result = text
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
        .replace("&mdash;", "—").replace("&ndash;", "–").replace("&hellip;", "…")
        .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&lsquo;", "‘").replace("&rsquo;", "’")
    result = Regex("&#x([0-9a-fA-F]+);").replace(result) { match ->
        match.groupValues[1].toIntOrNull(16)
            ?.takeIf { Character.isValidCodePoint(it) }
            ?.let { code -> String(Character.toChars(code)) } ?: match.value
    }
    result = Regex("&#(\\d+);").replace(result) { match ->
        match.groupValues[1].toIntOrNull()
            ?.takeIf { Character.isValidCodePoint(it) }
            ?.let { code -> String(Character.toChars(code)) } ?: match.value
    }
    return result
}