package app.islet.client.core.application

import app.islet.client.core.application.videoTextClickBvid
import app.islet.client.core.application.displayVideoTextToken
import app.islet.client.core.model.video.ResolvedVideoLink
import app.islet.client.core.model.comment.CommentWordSearch
import org.junit.Assert.*
import org.junit.Test

class RichTextPolicyTest {
    @Test fun commentDictionaryAloneResolvesUninstalledPackagesAndNestedNames() {
        val emotes = mapOf("[未下载包_笑[开心]]" to "remote", "未下载包_笑" to "short")
        val text = "[未下载包_笑[开心]] [未下载包_笑] [未下载包_笑[开心]]"
        val plan = analyzeRichText(text, emotes, emptyMap(), false)
        assertEquals(listOf("remote", "short", "remote"), plan.hits.map { it.emoteUrl })
        assertEquals(listOf("未下载包_笑[开心]", "未下载包_笑", "未下载包_笑[开心]"),
            plan.hits.map { it.emoteToken })
        assertFalse(plan.plainText(false))
    }
    @Test fun literalNamesEscapeRegexAndDoNotReplaceUnknownOrBareText() {
        val plan = analyzeRichText("[包_a+b.*] [包_axxbZZ] 包_a+b.*", mapOf("包_a+b.*" to "remote"), emptyMap(), false)
        assertEquals(1, plan.hits.size)
        assertEquals(0, plan.hits.single().start)
        assertEquals("[包_a+b.*]".length, plan.hits.single().end)
    }

    @Test fun emoteSizesAreCarriedIntoHitsAndDefaultToOne() {
        val plan = analyzeRichText(
            "[big][small]", mapOf("big" to "big-url", "small" to "small-url"), emptyMap(), false,
            emoteSizes = mapOf("big" to 2),
        )
        assertEquals(listOf(2, 1), plan.hits.map { it.emoteSize })
        // 私信 e_infos 的尺寸键带方括号，也要能命中。
        val bracketed = analyzeRichText(
            "[big]", mapOf("[big]" to "big-url"), emptyMap(), false,
            emoteSizes = mapOf("[big]" to 2),
        )
        assertEquals(2, bracketed.hits.single().emoteSize)
    }

    @Test fun longPackageEmoteNamesAreRecognizedWithoutTruncation() {
        val token = "这是一个超过十二个字符的表情包名称_开心"
        val hit = analyzeRichText("[$token]", mapOf(token to "url"), emptyMap(), false).hits.single()
        assertEquals(token, hit.emoteToken)
        assertEquals(token.length + 2, hit.end)
    }

    private val bv = "BV1orW46aEba"
    @Test fun plainPathFlagsMatchTheOriginalEvenForAnUnknownEmote() {
        assertTrue(analyzeRichText("正文", emptyMap(), emptyMap(), false).plainText(false))
        assertFalse(analyzeRichText("正文", emptyMap(), emptyMap(), false).plainText(true))
        val unknown = analyzeRichText("[unknown]", mapOf("other" to "image"), emptyMap(), false)
        assertTrue(unknown.hasEmote); assertTrue(unknown.hits.isEmpty()); assertFalse(unknown.plainText(false))
    }
    @Test fun unmatchedBracketsStayPlainAndStandaloneVideoStillUsesRichText() {
        val emotes = mapOf("doge" to "image")
        for (text in listOf("少了右括号 [doge", "doge] 少了左括号", "[]")) {
            assertTrue(analyzeRichText(text, emotes, emptyMap(), false).plainText(false))
        }
        val video = analyzeRichText(bv, emotes, emptyMap(), false)
        assertTrue(video.hasUrl)
        assertEquals(bv, video.hits.single().linkUrl)
        assertTrue(video.hits.single().video)
    }
    @Test fun urlWinsOverEmotesAndMentionsAndOnlyItsTrailingPunctuationIsExcluded() {
        val text = "https://example.test/@小明[doge]，"
        val plan = analyzeRichText(text, mapOf("doge" to "image"), mapOf("小明" to 9), true)
        // 中文和全角标点不再被吞进链接：链接到 `/` 为止，后面的提及与表情各自成段。
        assertEquals(3, plan.hits.size)
        assertEquals("https://example.test/", plan.hits.first().linkUrl)
        assertEquals(plan.hits.first().linkUrl!!.length, plan.hits.first().end)
        assertEquals("小明", plan.hits[1].mentionName)
        assertEquals("doge", plan.hits.last().emoteToken)
        assertTrue(plan.hasEmote); assertTrue(plan.hasMention)
    }

    @Test fun urlsStopAtNonAsciiTextRightAfterThem() {
        val url = "https://b23.tv/LS8VQc7"
        val plan = analyzeRichText("看这个 ${url}这是说明", emptyMap(), emptyMap(), false)
        assertEquals(url, plan.hits.single().linkUrl)
        assertEquals(4 + url.length, plan.hits.single().end)
    }
    @Test fun emotesWinOverContainedMentionsAndTokenKeysWinOverBracketedKeys() {
        val plan = analyzeRichText("[@甲]", mapOf("@甲" to "first", "[@甲]" to "second"), mapOf("甲" to 1), true)
        assertEquals(1, plan.hits.size); assertEquals("first", plan.hits.single().emoteUrl)
        assertNull(plan.hits.single().mentionName)
    }
    @Test fun mentionsPreferLongNamesEscapeRegexCharactersAndRetainZeroMid() {
        val names = linkedMapOf("小" to 1L, "小明" to 2L, "A+B" to 0L)
        val plan = analyzeRichText("@小明 @A+B", emptyMap(), names, true)
        assertEquals(listOf("小明", "A+B"), plan.hits.map { it.mentionName })
        assertEquals(listOf(2L, 0L), plan.hits.map { it.mentionMid })
        assertTrue(analyzeRichText("@小明", emptyMap(), names, false).hits.isEmpty())
        assertFalse(analyzeRichText("@小明", emptyMap(), names, false).hasMention)
    }
    @Test fun literalMentionNamesMayContainSpaces() {
        // 名单是 at_name_to_mid 的字面键，带空格的昵称也要整段命中。
        val plan = analyzeRichText("@带 空格 的名字 你好", emptyMap(), mapOf("带 空格 的名字" to 5L), true)
        val hit = plan.hits.single()
        assertEquals("带 空格 的名字", hit.mentionName)
        assertEquals(5L, hit.mentionMid)
        assertEquals("@带 空格 的名字".length, hit.end)
    }

    @Test fun repeatedBareIdUsesOnlyFirstLiteralOccurrenceWhileUrlsRetainEveryMatch() {
        val plan = analyzeRichText("x$bv $bv $bv", emptyMap(), emptyMap(), false)
        assertEquals(1, plan.hits.size); assertEquals(1, plan.hits.single().start)
        assertEquals(2, collectRichLinks("https://x.test/one https://x.test/one").size)
    }
    @Test fun offsetsRemainUtf16AndHitsStayInSourceOrder() {
        val plan = analyzeRichText("🙂 $bv [doge] @甲", mapOf("doge" to "image"), mapOf("甲" to 1), true)
        assertEquals(3, plan.hits.first().start)
        assertEquals(listOf(bv, null, null), plan.hits.map { it.linkUrl })
        assertEquals(listOf(null, "doge", null), plan.hits.map { it.emoteToken })
        assertEquals("甲", plan.hits.last().mentionName)
    }
    @Test fun longEmotesAreSupportedAndGenericUrlCaseStaysUnchanged() {
        assertEquals("image", analyzeRichText("[abcdefghijklm]", mapOf("abcdefghijklm" to "image"), emptyMap(), false).hits.single().emoteUrl)
        assertEquals("image", analyzeRichText("[abcdefghijkl]", mapOf("[abcdefghijkl]" to "image"), emptyMap(), false).hits.single().emoteUrl)
        assertTrue(analyzeRichText("HTTP://example.test", emptyMap(), emptyMap(), false).plainText(false))
        val short = analyzeRichText("http://a", emptyMap(), emptyMap(), false)
        assertTrue(short.hasUrl); assertTrue(short.hits.isEmpty()); assertFalse(short.plainText(false))
    }
    @Test fun titleAndClickFallbacksKeepRawTextUntilMetadataArrives() {
        assertEquals(bv, displayVideoTextToken(bv, emptyMap()))
        assertEquals(bv, videoTextClickBvid("bv" + bv.substring(2), emptyMap()))
        assertNull(videoTextClickBvid("av123", emptyMap()))
        assertNull(videoTextClickBvid("https://b23.tv/a", emptyMap()))
        val resolved = mapOf("av123" to ResolvedVideoLink(bv, "标题"))
        assertEquals("标题", displayVideoTextToken("av123", resolved)); assertEquals(bv, videoTextClickBvid("av123", resolved))
    }

    @Test fun commentWordSearchesAndTopicsBecomeSearchHits() {
        val plan = analyzeRichText(
            "妖王和 #原神# 再次出现，妖王",
            emptyMap(), emptyMap(), false,
            wordSearches = listOf(CommentWordSearch("妖王", "妖王", once = true)),
        )
        val words = plan.hits.filter { it.wordKeyword != null }
        assertEquals(listOf("妖王", "原神"), words.map { it.wordKeyword })
        assertEquals("妖王", plan.hits.first().wordKeyword)
        assertTrue(plan.hasWordSearch)
        assertFalse(plan.plainText(false))
    }

    @Test fun wordSearchMatchesEveryOccurrenceUnlessOnce() {
        val text = "妖王 和 妖王"
        val all = analyzeRichText(text, emptyMap(), emptyMap(), false,
            wordSearches = listOf(CommentWordSearch("妖王", "妖王")))
        assertEquals(2, all.hits.count { it.wordKeyword != null })
        val once = analyzeRichText(text, emptyMap(), emptyMap(), false,
            wordSearches = listOf(CommentWordSearch("妖王", "妖王", once = true)))
        assertEquals(1, once.hits.count { it.wordKeyword != null })
    }

    @Test fun topicSearchCanBeDisabledAndDoesNotOverlapJumpUrlWords() {
        val text = "#原神# 和 #星穹铁道#"
        val off = analyzeRichText(text, emptyMap(), emptyMap(), false, topicSearch = false)
        assertEquals(0, off.hits.size)
        assertTrue(off.plainText(false))
        // 服务端已把整段 #话题# 标成可搜索时，话题正则不再重复命中。
        val server = analyzeRichText(text, emptyMap(), emptyMap(), false,
            wordSearches = listOf(CommentWordSearch("#原神#", "原神")))
        assertEquals(listOf("原神", "星穹铁道"), server.hits.map { it.wordKeyword })
    }

    @Test fun wordSearchDoesNotStealEmoteMentionOrUrlRanges() {
        val plan = analyzeRichText(
            "@小明 [doge] https://a.test/x 妖王",
            mapOf("doge" to "image"), mapOf("小明" to 9), true,
            wordSearches = listOf(CommentWordSearch("小明", "小明"), CommentWordSearch("doge", "doge")),
        )
        // 关键词与已占位的 @/表情区间重叠时不再重复命中。
        assertEquals(0, plan.hits.count { it.wordKeyword != null })
        assertEquals(1, plan.hits.count { it.emoteUrl != null })
        assertEquals(1, plan.hits.count { it.mentionMid > 0 })
        assertEquals(1, plan.hits.count { it.linkUrl != null })
    }

    @Test fun commentTimestampsAcceptEnglishAndChineseColons() {
        val plan = analyzeRichText("前面 13:10 中间 1：02：33 后面", emptyMap(), emptyMap(), false, timestampClick = true)
        assertEquals(listOf(13 * 60 + 10, 3600 + 2 * 60 + 33), plan.hits.map { it.timestampSeconds })
        assertTrue(plan.hasTimestamp)
        assertFalse(plan.plainText(false))
        // 没有播放器时保持纯文本，不标色也不可点。
        assertEquals(0, analyzeRichText("13:10", emptyMap(), emptyMap(), false).hits.size)
    }

    @Test fun commentTimestampsRejectDatesUrlsAndOutOfRangeSeconds() {
        assertEquals(0, analyzeRichText("2026:11:28", emptyMap(), emptyMap(), false, timestampClick = true).hits.size)
        assertEquals(0, analyzeRichText("https://a.test/13:10", emptyMap(), emptyMap(), false, timestampClick = true)
            .hits.count { it.timestampSeconds != null })
        assertEquals(0, analyzeRichText("13:99 100:200", emptyMap(), emptyMap(), false, timestampClick = true)
            .hits.count { it.timestampSeconds != null })
    }
}
