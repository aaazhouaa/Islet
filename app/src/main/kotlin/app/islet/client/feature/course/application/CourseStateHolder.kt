package app.islet.client.feature.course.application

import app.islet.client.core.common.Outcome
import app.islet.client.core.common.messageOr
import app.islet.client.core.domain.CourseRepository
import app.islet.client.core.model.course.CourseDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class CourseUiState(
    val detail: CourseDetail? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

internal class CourseStateHolder(
    private val repository: CourseRepository, private val seasonId: Long, private val epId: Long,
) {
    private val mutable = MutableStateFlow(CourseUiState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var revision = 0

    fun close() {
        closed = true
        revision++
    }

    suspend fun load() {
        if (closed) return
        val ticket = ++revision
        mutable.value = mutable.value.copy(loading = true, error = null)
        val result = when {
            seasonId > 0L -> repository.detail(seasonId)
            epId > 0L -> repository.detailByEpisode(epId)
            else -> Outcome.Failure(app.islet.client.core.common.AppError.Unknown("缺少课程标识"))
        }
        if (closed || ticket != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> CourseUiState(detail = result.value)
            is Outcome.Failure -> CourseUiState(error = result.error.messageOr("课程加载失败"))
        }
    }
}