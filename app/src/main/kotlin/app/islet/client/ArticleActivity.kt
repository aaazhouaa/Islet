package app.islet.client

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.presentation.article.ArticleContent

/** 专栏/图文详情：正文与评论区共用评论页的列表与回复栏。 */
class ArticleActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val cvid = intent.getLongExtra(EXTRA_CVID, 0L)
        if (cvid <= 0L) {
            finish()
            return
        }
        setContent {
            app.islet.client.ui.PhotoViewerRoot(animationsEnabled = AppGraph.settings.animationsEnabled) {
                ArticleContent(
                    cvid = cvid,
                    commentRoot = intent.getLongExtra(EXTRA_COMMENT_ROOT, 0L),
                    commentTarget = intent.getLongExtra(EXTRA_COMMENT_TARGET, 0L),
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_CVID = "app.islet.client.ARTICLE_CVID"
        const val EXTRA_COMMENT_ROOT = "app.islet.client.ARTICLE_COMMENT_ROOT"
        const val EXTRA_COMMENT_TARGET = "app.islet.client.ARTICLE_COMMENT_TARGET"

        fun open(context: Context, cvid: Long, commentRoot: Long = 0L, commentTarget: Long = 0L) {
            if (cvid <= 0L) return
            context.startActivity(
                Intent(context, ArticleActivity::class.java)
                    .putExtra(EXTRA_CVID, cvid)
                    .putExtra(EXTRA_COMMENT_ROOT, commentRoot)
                    .putExtra(EXTRA_COMMENT_TARGET, commentTarget),
            )
        }
    }
}