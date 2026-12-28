package app.islet.client.infra.bili.mapper

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CommentMapperTest {
    @Test fun anonymousCommentSuppliesImagesWithoutAnyDownloadedPackages() {
        val reply = javaClass.classLoader!!.getResourceAsStream("json/comment-emotes-anonymous.json")!!
            .bufferedReader().use { JSONObject(it.readText()) }
        val item = parseComment(reply, 0, false)
        assertEquals(setOf("吃瓜", "打call", "滑稽"), item.emotes.keys)
        assertTrue(item.emotes.values.all { it.startsWith("https://") && !it.contains("@") })
        // 正文自带的表情字典也带尺寸：这三条都是 size=1，缺省不能当大表情。
        assertEquals(setOf(1), item.emoteSizes.values.toSet())
        assertTrue(item.message.contains("[吃瓜]"))
    }

    @Test fun mainAndPreviewRepliesDecodeEntitiesAtTheSameBoundary() {
        val reply = realData().getJSONArray("replies").getJSONObject(1)
        reply.getJSONObject("content").put("message", "正文 &amp; &lt;3 [doge]")
        reply.getJSONArray("replies").getJSONObject(0).getJSONObject("content")
            .put("message", "回复 &#x1F600; &quot;好&quot;")
        val item = parseComment(reply, 0, false)
        assertEquals("正文 & <3 [doge]", item.message)
        assertEquals("回复 😀 \"好\"", item.previewReplies.first().message)
    }

    private fun realData(): JSONObject = javaClass.classLoader!!
        .getResourceAsStream("json/comments-anonymous.json")!!.bufferedReader()
        .use { JSONObject(it.readText()).getJSONObject("data") }

    @Test fun realPageKeepsLargeIdentityPicturesAndPreviewReplies() {
        val page = mapCommentPage(realData(), 1, 3546607112948052L)
        val first = page.items.first()
        assertEquals(3, page.items.size)
        assertEquals(319894655297L, first.rpid)
        assertEquals(117584544403664L, first.oid)
        assertEquals(3546607112948052L, first.mid)
        assertTrue(first.isUp)
        assertFalse(page.items[1].isUp)
        assertEquals(listOf(323662867632L, 323664379808L), first.previewReplies.map { it.rpid })
        assertEquals(1, page.items[1].pictures.size)
        // 评论配图同样保留原图：曾经拼过 @720w_405h_1c 的居中裁切，
        // 大图查看器只能看到被裁掉的那一块，所以这里断言“没有裁切参数”。
        assertFalse(page.items[1].pictures.single().contains("_1c"))
        assertTrue(page.items[1].pictures.single().startsWith("https://"))
        assertEquals(253, page.total)
        assertFalse(page.isEnd)
    }

    @Test fun topWinsDuplicateIdentityWhileThreadPageIgnoresTop() {
        val data = realData()
        val top = JSONObject(data.getJSONArray("replies").getJSONObject(0).toString())
        top.getJSONObject("content").put("message", "置顶样本")
        data.put("top", JSONArray().put(top))
        val page = mapCommentPage(data, 1, 0)
        assertEquals(3, page.items.size)
        assertTrue(page.items.first().isTop)
        assertEquals("置顶样本", page.items.first().message)
        val thread = mapCommentPage(data, 1, 0, includeTop = false)
        assertFalse(thread.items.first().isTop)
        assertNotEquals("置顶样本", thread.items.first().message)
    }

    @Test fun emptyAndCountBoundariesRetainOriginalPageSemantics() {
        val empty = mapCommentPage(JSONObject(), 1, 0)
        assertTrue(empty.items.isEmpty())
        assertEquals(0, empty.total)
        assertTrue(empty.isEnd)
        val data = realData()
        assertFalse(mapCommentPage(data, 252, 0).isEnd)
        assertTrue(mapCommentPage(data, 253, 0).isEnd)
        assertEquals(253, mapCommentPage(data, 253, 0).page)
    }

    @Test fun previewsAreLimitedToThreeAndOnlyOneNestedLevel() {
        val data = realData()
        val parent = data.getJSONArray("replies").getJSONObject(1)
        val children = parent.getJSONArray("replies")
        children.getJSONObject(0).put("replies", JSONArray().put(JSONObject(children.getJSONObject(1).toString())))
        children.put(JSONObject(children.getJSONObject(2).toString()).put("rpid", 999999999999L))
        val item = parseComment(parent, 0, false)
        assertEquals(3, item.previewReplies.size)
        assertTrue(item.previewReplies.all { it.previewReplies.isEmpty() })
        assertFalse(item.previewReplies.any { it.rpid == 999999999999L })
    }

    @Test fun optionalCommentFieldsKeepLegacyFallbackAndFilteringRules() {
        val reply = JSONObject("""{"rpid":7,"member":{"mid":42,"vip":{"vipStatus":1}},
            "reply_control":{"location":"IP属地测试"},"content":{"message":"正文",
            "emote":{"[doge]":{"url":"emote-url"},"[]":{"url":"invalid"},"[empty]":{}},
            "pictures":[{"img_src":"","url":"https://example.com/p.jpg"},{}],
            "members":[{"mid":9,"uname":"","name":"被提及者"},{"mid":0,"uname":"忽略"}]}}""")
        val item = parseComment(reply, 42, false)
        assertTrue(item.isUp)
        assertTrue(item.isVip)
        assertEquals("IP属地测试", item.ipLocation)
        assertEquals(mapOf("doge" to "emote-url"), item.emotes)
        assertEquals(1, item.pictures.size)
        assertEquals(9L, item.mentions.single().mid)
        assertEquals("被提及者", item.mentions.single().name)
        assertEquals("", parseComment(JSONObject(), 0, false).message)
    }

    @Test fun renamedMentionKeepsTheNameUsedInTheMessage() {
        // 正文里的旧名字与 members 里的当前昵称不一致时，按正文名字建表才能命中。
        val reply = JSONObject(
            """{"rpid":1,"member":{"mid":42},"content":{"message":"@旧名字 你好",
            "at_name_to_mid":{"旧名字":9},
            "members":[{"mid":9,"uname":"新名字","vip":{"vipStatus":1}}]}}""",
        )
        val item = parseComment(reply, 0, false)
        val renamed = item.mentions.single { it.name == "旧名字" }
        assertEquals(9L, renamed.mid)
        assertTrue(renamed.isVip)
    }

    @Test fun realPageBuildsMentionsFromTheAtTableWithoutDuplicates() {
        // 样本里 5 个 @ 同时出现在 at_name_to_mid 和 members，不能重复计入。
        val item = parseComment(realData().getJSONArray("replies").getJSONObject(0), 0, false)
        assertEquals(5, item.mentions.size)
        assertTrue(item.mentions.any { it.name == "厉害的觉醒哟" && it.mid == 3493075131304510L })
    }

    @Test fun replyPageSharesTheMainCommentMentionPath() {
        // 楼中楼分页与主评论共用 parseComment：这里用真实分页响应验证 @ 也能解析出 mid。
        val data = javaClass.classLoader!!.getResourceAsStream("json/comment-replies-anonymous.json")!!
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("data") }
        val page = mapCommentPage(data, 1, 2100423228L, includeTop = false)
        assertEquals(9, page.items.size)
        val reply = page.items.first { it.rpid == 323553931616L }
        assertEquals("路过的烤鸡", reply.mentions.single().name)
        assertEquals(3546772353846101L, reply.mentions.single().mid)
        val hyphenated = page.items.first { it.rpid == 324791497216L }
        assertEquals(3493263306656486L, hyphenated.mentions.single().mid)
    }

    @Test fun upActionFlagsAreParsedFromBothFieldSources() {
        val legacy = parseComment(
            JSONObject("""{"rpid":1,"up_action":{"like":true,"reply":true},"member":{}}"""), 0, false,
        )
        assertTrue(legacy.upLiked)
        assertTrue(legacy.upReplied)
        val modern = parseComment(
            JSONObject("""{"rpid":2,"reply_control":{"up_like":true,"up_reply":false},"member":{}}"""), 0, false,
        )
        assertTrue(modern.upLiked)
        assertFalse(modern.upReplied)
        val none = parseComment(JSONObject("""{"rpid":3,"member":{}}"""), 0, false)
        assertFalse(none.upLiked)
        assertFalse(none.upReplied)
    }

    @Test fun wbiMainPageReadsTopCursorAndNextOffset() {
        val data = JSONObject("""{
            "top": {
                "admin": null,
                "upper": {"rpid": 100, "member": {"uname": "UP"}, "content": {"message": "置顶"}}
            },
            "replies": [
                {"rpid": 200, "ctime": 1798478840, "member": {"uname": "A"},
                 "content": {"message": "最新一条", "pictures": [{"img_src": "https://i0.hdslb.com/a.jpg"}]}},
                {"rpid": 201, "ctime": 1798478416, "member": {"uname": "B"}, "content": {"message": "第二条"}}
            ],
            "cursor": {"is_end": false, "all_count": 2000,
                "pagination_reply": {"next_offset": "CAEaADIDCOgI"}}
        }""")
        val page = mapCommentMainPage(data, 1, upMid = 0L)
        assertEquals(listOf(100L, 200L, 201L), page.items.map { it.rpid })
        assertTrue(page.items.first().isTop)
        assertEquals(listOf("https://i0.hdslb.com/a.jpg"), page.items[1].pictures)
        assertEquals(2000, page.total)
        assertFalse(page.isEnd)
        assertEquals("CAEaADIDCOgI", page.nextOffset)
    }

    @Test fun panelEmotesNormalizeLabelsAndDropMissingTextOrImage() {
        val data = JSONObject("""{"packages":[{"emote":[
            {"text":"[ doge ]","url":"https://example.com/doge.png"},
            {"text":"[]","url":"https://example.com/empty.png"},{"text":"[missing]"}]}]}""")
        val result = mapReplyEmotes(data)
        assertEquals(listOf("doge"), result.map { it.text })
        assertEquals("https://example.com/doge.png", result.single().url)
        assertTrue(mapReplyEmotes(JSONObject()).isEmpty())
    }
}
