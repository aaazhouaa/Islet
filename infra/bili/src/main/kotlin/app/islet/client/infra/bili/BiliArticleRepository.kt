package app.islet.client.infra.bili

import app.islet.client.core.domain.ArticleRepository
import app.islet.client.core.model.article.ArticleDetail

class BiliArticleRepository(
    private val load: suspend (Long) -> ArticleDetail,
) : ArticleRepository {
    override suspend fun detail(cvid: Long) = biliOutcome { load(cvid) }
}