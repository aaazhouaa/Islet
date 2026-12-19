package app.islet.client.infra.bili.mapper

import app.islet.client.core.model.article.ArticleBlock
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleMapperTest {
    @Test
    fun mapsOpusParagraphsToBlocks() {
        val json = JSONObject(
            """
            {"title":"标题","publish_time":1516704801,"dyn_id_str":"830000000000000000",
             "stats":{"view":10,"reply":2,"like":3,"coin":4,"favorite":5},
             "author":{"mid":1,"name":"作者","face":"face"},
             "opus":{"content":{"paragraphs":[
               {"para_type":1,"text":{"nodes":[
                 {"node_type":1,"word":{"words":"开头","style":{"bold":true}}},
                 {"node_type":1,"link":{"show_text":"链接","link":"https://www.bilibili.com/video/BV1orW46aEba"}}
               ]}},
               {"para_type":3,"line":{"line_type":1}},
               {"para_type":2,"pic":{"pics":[{"url":"//i0.hdslb.com/a.png","width":640,"height":480}]}},
               {"para_type":9,"format":{"heading_type":2},"text":{"nodes":[{"node_type":1,"word":{"words":"小标题"}}]}}
             ]}}}
            """.trimIndent(),
        )
        val detail = articleDetailFromJson(42L, json)
        assertEquals(42L, detail.id)
        assertEquals("标题", detail.title)
        assertEquals(1L, detail.authorMid)
        assertEquals("作者", detail.authorName)
        assertEquals(10L, detail.view)
        assertEquals(2L, detail.reply)
        assertEquals("830000000000000000", detail.dynId)
        assertEquals(4, detail.blocks.size)

        val paragraph = detail.blocks[0] as ArticleBlock.Paragraph
        assertEquals("开头", paragraph.runs[0].text)
        assertTrue(paragraph.runs[0].bold)
        assertEquals("链接", paragraph.runs[1].text)
        assertEquals("https://www.bilibili.com/video/BV1orW46aEba", paragraph.runs[1].link)

        assertEquals(ArticleBlock.Divider, detail.blocks[1])
        val images = detail.blocks[2] as ArticleBlock.Images
        assertEquals("https://i0.hdslb.com/a.png", images.images.single().url)
        assertEquals(640.0, images.images.single().width, 0.0)

        val heading = detail.blocks[3] as ArticleBlock.Paragraph
        assertEquals(2, heading.heading)
        assertEquals("小标题", heading.runs.single().text)
    }

    @Test
    fun mapsLegacyHtmlToParagraphsImagesAndLinks() {
        val html = """
            <p><span class="font-size-14">正文<strong>加粗</strong>与<a href="https://space.bilibili.com/1">主页</a></span></p>
            <figure class="img-box"><img src="//i0.hdslb.com/b.jpg" width="1024" height="640"/>
            <figcaption class="caption">图注</figcaption></figure>
            <h2>标题</h2>
        """.trimIndent()
        val detail = articleDetailFromJson(
            7L,
            JSONObject("""{"title":"旧文章","content":${JSONObject.quote(html)}}"""),
        )
        assertEquals(3, detail.blocks.size)

        val paragraph = detail.blocks[0] as ArticleBlock.Paragraph
        assertEquals("正文", paragraph.runs[0].text)
        assertEquals("加粗", paragraph.runs[1].text)
        assertTrue(paragraph.runs[1].bold)
        assertEquals("与", paragraph.runs[2].text)
        assertEquals("主页", paragraph.runs[3].text)
        assertEquals("https://space.bilibili.com/1", paragraph.runs[3].link)

        val images = detail.blocks[1] as ArticleBlock.Images
        assertEquals("https://i0.hdslb.com/b.jpg", images.images.single().url)
        assertEquals("图注", images.images.single().caption)

        val heading = detail.blocks[2] as ArticleBlock.Paragraph
        assertEquals(2, heading.heading)
        assertEquals("标题", heading.runs.single().text)
    }

    @Test
    fun mapsQuillOpsCards() {
        val json = JSONObject(
            """
            {"title":"JSON 排版","type":3,"ops":[
              {"insert":"文字","attributes":{"bold":true}},
              {"insert":{"video-card":{"id":"BV1orW46aEba"}},"attributes":{"class":"video-card card"}},
              {"insert":${JSONObject.quote("结尾")}}
            ]}
            """.trimIndent(),
        )
        val blocks = articleBlocksFromJson(json)
        assertEquals(3, blocks.size)
        val first = blocks[0] as ArticleBlock.Paragraph
        assertEquals("文字", first.runs.single().text)
        assertTrue(first.runs.single().bold)
        assertEquals(ArticleBlock.Video("BV1orW46aEba"), blocks[1])
        assertEquals("结尾", (blocks[2] as ArticleBlock.Paragraph).runs.single().text)
    }

    @Test
    fun decodesEntitiesAndKeepsBlankParagraphsOut() {
        val blocks = articleBlocksFromHtml("<p>&nbsp;</p><p>A&amp;B &#x4E2D; &#25991;</p>")
        val paragraph = blocks.single() as ArticleBlock.Paragraph
        assertEquals("A&B 中 文", paragraph.runs.single().text)
    }
}