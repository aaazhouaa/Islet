package app.islet.client.infra.bili

import app.islet.client.core.domain.CourseRepository
import app.islet.client.core.model.course.CourseDetail

class BiliCourseRepository(
    private val loadSeason: suspend (Long) -> CourseDetail,
    private val loadByEpisode: suspend (Long) -> CourseDetail,
) : CourseRepository {
    override suspend fun detail(seasonId: Long) = biliOutcome { loadSeason(seasonId) }
    override suspend fun detailByEpisode(epId: Long) = biliOutcome { loadByEpisode(epId) }
}