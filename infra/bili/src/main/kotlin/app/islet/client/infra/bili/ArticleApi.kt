package app.islet.client.infra.bili

import app.islet.client.core.model.article.ArticleDetail
import app.islet.client.infra.bili.mapper.articleDetailFromJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 专栏正文接口需要 WBI 签名（不签名直接 -352）。
 * 一次请求就带齐标题、作者、统计与正文，不再单独取 viewinfo。
 */
internal suspend fun BiliApiContext.articleDetail(cvid: Long): ArticleDetail = withContext(Dispatchers.IO) {
    val data = dataRequest(
        "/x/article/view",
        mapOf(
            "id" to cvid.toString(),
            "gaia_source" to "main_web",
            "web_location" to "333.976",
        ),
        signed = true,
        referer = "https://www.bilibili.com/read/cv$cvid",
    )
    articleDetailFromJson(cvid, data)
}