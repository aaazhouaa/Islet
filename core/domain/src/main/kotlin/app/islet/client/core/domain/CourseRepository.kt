package app.islet.client.core.domain

import app.islet.client.core.common.Outcome
import app.islet.client.core.model.course.CourseDetail

interface CourseRepository {
    suspend fun detail(seasonId: Long): Outcome<CourseDetail>
    suspend fun detailByEpisode(epId: Long): Outcome<CourseDetail>
}