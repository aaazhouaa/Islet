package app.islet.client.core.domain

import app.islet.client.core.model.video.*
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoCommentTargetTest {
    private fun detail(epId: Long, pugv: Boolean = false) = VideoDetail(
        bvid = "BV1xx411c7mD",
        aid = 170001,
        title = "标题",
        cover = "",
        desc = "",
        owner = VideoDetailOwner("UP", "", 7, ""),
        counts = VideoDetailCounts(0, 0, 0, 0, 0, 0, 0),
        info = VideoDetailInfo(0, 10, 1, "", emptyList(), epId = epId,
            seasonId = if (epId > 0) 43161 else 0, pugv = pugv),
    )

    @Test fun ordinaryVideoUsesAid() {
        val target = videoCommentTarget(detail(0L))
        assertEquals("170001", target.oid)
        assertEquals(1, target.type)
    }

    /**
     * 番剧/影视评论区也挂在**单集 aid** 上；用 ep_id 请求会返回 0 条。
     * 换集时 aid 变化，评论区因此自动重建。
     */
    @Test fun pgcEpisodeUsesEpisodeAidInsteadOfEpId() {
        val target = videoCommentTarget(detail(689147L))
        assertEquals("170001", target.oid)
        assertEquals(1, target.type)
    }

    /** 课程（PUGV）评论挂在课程课时 id + type=33 上，与番剧的 aid + type=1 不同。 */
    @Test fun pugvEpisodeUsesEpisodeIdWithCourseType() {
        val target = videoCommentTarget(detail(268768L, pugv = true))
        assertEquals("268768", target.oid)
        assertEquals(33, target.type)
    }
}
