package app.islet.client.feature.article.application

import app.islet.client.core.common.Outcome
import app.islet.client.core.common.messageOr
import app.islet.client.core.domain.ArticleRepository
import app.islet.client.core.model.article.ArticleDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ArticleUiState(
    val detail: ArticleDetail? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

internal class ArticleStateHolder(private val repository: ArticleRepository, private val cvid: Long) {
    private val mutable = MutableStateFlow(ArticleUiState())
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
        val result = repository.detail(cvid)
        if (closed || ticket != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> ArticleUiState(detail = result.value)
            is Outcome.Failure -> ArticleUiState(error = result.error.messageOr("专栏加载失败"))
        }
    }
}