package app.islet.client.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BiliInternalLinkTest {
    @Test
    fun videoLinksMapToVideo() {
        assertEquals(
            BiliInternalLink.Video("BV1orW46aEba"),
            biliInternalLink("https://www.bilibili.com/video/BV1orW46aEba?p=2"),
        )
        assertEquals(
            BiliInternalLink.Video("BV1orW46aEba"),
            biliInternalLink("BV1orW46aEba"),
        )
    }

    @Test
    fun spaceLinksMapToSpace() {
        assertEquals(BiliInternalLink.Space(123456L), biliInternalLink("https://space.bilibili.com/123456"))
        assertEquals(BiliInternalLink.Space(123456L), biliInternalLink("https://space.bilibili.com/123456?tab=video"))
        assertEquals(BiliInternalLink.Space(123456L), biliInternalLink("https://www.bilibili.com/space/123456"))
    }

    @Test
    fun liveLinksMapToLive() {
        assertEquals(BiliInternalLink.Live(7777L), biliInternalLink("https://live.bilibili.com/7777"))
        assertEquals(BiliInternalLink.Live(7777L), biliInternalLink("https://live.bilibili.com/h5/7777?broadcast_type=0"))
    }

    @Test
    fun bangumiLinksMapToBangumi() {
        assertEquals(
            BiliInternalLink.Bangumi(seasonId = 6262L, epId = 0L),
            biliInternalLink("https://www.bilibili.com/bangumi/play/ss6262?comment_type=auto"),
        )
        assertEquals(
            BiliInternalLink.Bangumi(seasonId = 0L, epId = 12345L),
            biliInternalLink("https://www.bilibili.com/bangumi/play/ep12345"),
        )
    }

    @Test
    fun externalLinksStayExternal() {
        assertNull(biliInternalLink("https://example.com/whatever"))
        assertNull(biliInternalLink("https://github.com/bggRGjQaUbCoE/PiliPlus"))
        // 仿冒域名不能因为包含 bilibili 就被当成站内。
        assertNull(biliInternalLink("https://bilibili.com.evil.com/123"))
    }

    @Test
    fun dynamicLinksMapToDynamic() {
        assertEquals(BiliInternalLink.Dynamic("830000000000000000"), biliInternalLink("https://t.bilibili.com/830000000000000000"))
        assertEquals(BiliInternalLink.Dynamic("830000000000000000"), biliInternalLink("https://t.bilibili.com/830000000000000000?share=1"))
        assertEquals(BiliInternalLink.Dynamic("830000000000000000"), biliInternalLink("https://www.bilibili.com/opus/830000000000000000"))
        assertEquals(BiliInternalLink.Dynamic("830000000000000000"), biliInternalLink("https://m.bilibili.com/dynamic/830000000000000000"))
        assertNull(biliInternalLink("https://t.bilibili.com/vote/h5/index"))
    }

    @Test
    fun commentH5LinksCarryAnchor() {
        assertEquals(
            BiliInternalLink.CommentAnchor(oid = 123L, pageType = 1, rootRpid = 456L, targetRpid = 789L),
            biliInternalLink(
                "https://www.bilibili.com/h5/comment/sub?oid=123&pageType=1&root=456&comment_secondary_id=789",
            ),
        )
        assertEquals(
            BiliInternalLink.CommentAnchor(oid = 830000000000000000L, pageType = 17, rootRpid = 456L, targetRpid = 0L),
            biliInternalLink("https://www.bilibili.com/h5/comment/sub?oid=830000000000000000&pageType=17&root=456"),
        )
        assertNull(biliInternalLink("https://www.bilibili.com/h5/comment/sub?oid=123"))
    }

    @Test
    fun relationLinksMapToRelationBeforeSpace() {
        assertEquals(BiliInternalLink.Relation(123456L, fans = false), biliInternalLink("https://space.bilibili.com/123456/relation/follow"))
        assertEquals(BiliInternalLink.Relation(123456L, fans = true), biliInternalLink("https://space.bilibili.com/123456/relation/fans"))
        assertEquals(BiliInternalLink.Relation(123456L, fans = true), biliInternalLink("https://space.bilibili.com/h5/follow?mid=123456&type=fans"))
        assertEquals(BiliInternalLink.Space(123456L), biliInternalLink("https://space.bilibili.com/123456/relation/unknown"))
    }

    @Test
    fun searchLinksDecodeKeyword() {
        assertEquals(
            BiliInternalLink.Search("中文 关键词"),
            biliInternalLink("https://search.bilibili.com/all?keyword=%E4%B8%AD%E6%96%87+%E5%85%B3%E9%94%AE%E8%AF%8D"),
        )
        assertNull(biliInternalLink("https://search.bilibili.com/all?keyword=" ))
    }

    @Test
    fun favoriteFolderLinksMapToMediaId() {
        assertEquals(BiliInternalLink.FavFolder(123L), biliInternalLink("https://www.bilibili.com/medialist/play/ml123"))
        assertEquals(BiliInternalLink.FavFolder(123L), biliInternalLink("https://www.bilibili.com/medialist/detail/123"))
        assertNull(biliInternalLink("https://www.bilibili.com/medialist/play/"))
    }

    @Test
    fun articleLinksMapToArticle() {
        assertEquals(BiliInternalLink.Article(123L), biliInternalLink("https://www.bilibili.com/read/cv123"))
        assertEquals(BiliInternalLink.Article(123L), biliInternalLink("https://m.bilibili.com/read/cv123?spm=1"))
        assertEquals(BiliInternalLink.Article(456L), biliInternalLink("https://www.bilibili.com/note-app/view?cvid=456"))
        assertEquals(
            BiliInternalLink.Article(789L, commentRoot = 1L, commentTarget = 2L),
            biliInternalLink("https://www.bilibili.com/h5/comment/sub?oid=789&pageType=12&root=1&comment_secondary_id=2"),
        )
    }

    @Test
    fun courseLinksMapToCourse() {
        assertEquals(BiliInternalLink.Course(6988L, 0L), biliInternalLink("https://www.bilibili.com/cheese/play/ss6988"))
        assertEquals(BiliInternalLink.Course(6988L, 0L), biliInternalLink("https://www.bilibili.com/cheese/play/ss6988?csource=x"))
        assertEquals(BiliInternalLink.Course(0L, 268768L), biliInternalLink("https://www.bilibili.com/cheese/play/ep268768"))
    }

    @Test
    fun spaceCollectionLinksMapToCollection() {
        assertEquals(
            BiliInternalLink.SpaceCollection(37737161L, 1227671L),
            biliInternalLink("https://space.bilibili.com/37737161/lists/1227671?type=season"),
        )
        assertEquals(
            BiliInternalLink.SpaceCollection(37737161L, 1227671L),
            biliInternalLink("https://space.bilibili.com/37737161/channel/collectiondetail?sid=1227671"),
        )
        // 旧版视频列表不进合集页，回落空间主页。
        assertEquals(
            BiliInternalLink.Space(37737161L),
            biliInternalLink("https://space.bilibili.com/37737161/lists/1227671?type=series"),
        )
    }

    @Test
    fun voteLinksMapToVote() {
        assertEquals(
            BiliInternalLink.Vote(4947171L),
            biliInternalLink("https://t.bilibili.com/vote/h5/index?vote_id=4947171"),
        )
        assertEquals(
            BiliInternalLink.Vote(4947171L),
            biliInternalLink("https://www.bilibili.com/h5/vote?vote_id=4947171&dynamic_id=1"),
        )
    }

    @Test
    fun schemeLessAndProtocolRelativeLinksStillResolve() {
        assertEquals(BiliInternalLink.Space(123456L), biliInternalLink("space.bilibili.com/123456"))
        assertEquals(BiliInternalLink.Live(7777L), biliInternalLink("//live.bilibili.com/7777"))
        assertEquals(BiliInternalLink.Bangumi(0L, 12345L), biliInternalLink("www.bilibili.com/bangumi/play/ep12345"))
    }
}