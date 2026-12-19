package app.islet.client.core.domain

import app.islet.client.core.common.Outcome
import app.islet.client.core.model.article.ArticleDetail

interface ArticleRepository {
    suspend fun detail(cvid: Long): Outcome<ArticleDetail>
}