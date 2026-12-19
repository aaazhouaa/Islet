package app.islet.client.infra.bili.mapper

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseMapperTest {
    private val json = JSONObject(
        """
        {"season_id":6988,"title":"前端的后端入门","subtitle":"适合前端开发者","cover":"cover.jpg",
         "brief":{"content":"课程简介"},"release_info":"已完结 | 共2课时","ep_count":2,
         "up_info":{"mid":7,"uname":"好奇代码的三木","avatar":"face.jpg","brief":"创意开发者"},
         "episodes":[
           {"id":268768,"aid":875259786,"cid":1317636832,"index":1,"title":"为什么学","cover":"ep1.jpg",
            "duration":113,"episode_can_view":true,"playable":true,"preview_toast":""},
           {"id":268769,"aid":875259787,"cid":1317636833,"index":2,"title":"课程结构","cover":"ep2.jpg",
            "duration":60,"episode_can_view":false,"playable":true,"preview_toast":"试看中"}
         ]}
        """.trimIndent(),
    )

    @Test
    fun mapsSeasonAndEpisodes() {
        val course = mapCourseDetail(json, fallbackSeasonId = 6988L)
        assertEquals(6988L, course.seasonId)
        assertEquals("前端的后端入门", course.title)
        assertEquals("适合前端开发者", course.subtitle)
        assertEquals("课程简介", course.brief)
        assertEquals("已完结 | 共2课时", course.releaseInfo)
        assertEquals(2, course.epCount)
        assertEquals(7L, course.upMid)
        assertEquals("好奇代码的三木", course.upName)
        assertEquals(2, course.episodes.size)

        val first = course.episodes[0]
        assertEquals(268768L, first.epId)
        assertEquals(875259786L, first.aid)
        assertEquals(1317636832L, first.cid)
        assertEquals(113, first.durationSec)
        assertTrue(first.canView)
        assertFalse(course.episodes[1].canView)
        assertEquals("试看中", course.episodes[1].previewToast)
    }

    @Test
    fun mapsEpisodeToPugvVideoDetail() {
        val course = mapCourseDetail(json)
        val detail = mapPugvVideoDetail(course, 268769L)
        assertTrue(detail.isPugv)
        assertFalse(detail.isPgc)
        assertEquals(875259787L, detail.aid)
        assertEquals(1317636833L, detail.cid)
        assertEquals(268769L, detail.epId)
        assertEquals(6988L, detail.seasonId)
        assertEquals("前端的后端入门 课程结构", detail.title)
        assertEquals("好奇代码的三木", detail.ownerName)
        assertEquals("face.jpg", detail.ownerFace)
    }
}