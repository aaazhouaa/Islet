package app.islet.client

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.presentation.collection.CollectionContent

/** 空间合集：合集信息 + 视频列表。 */
class CollectionActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val mid = intent.getLongExtra(EXTRA_MID, 0L)
        val seasonId = intent.getLongExtra(EXTRA_SEASON_ID, 0L)
        if (mid <= 0L || seasonId <= 0L) {
            finish()
            return
        }
        setContent {
            app.islet.client.ui.PhotoViewerRoot(animationsEnabled = AppGraph.settings.animationsEnabled) {
                CollectionContent(mid = mid, seasonId = seasonId, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_MID = "app.islet.client.COLLECTION_MID"
        const val EXTRA_SEASON_ID = "app.islet.client.COLLECTION_SEASON_ID"

        fun open(context: Context, mid: Long, seasonId: Long) {
            if (mid <= 0L || seasonId <= 0L) return
            context.startActivity(
                Intent(context, CollectionActivity::class.java)
                    .putExtra(EXTRA_MID, mid)
                    .putExtra(EXTRA_SEASON_ID, seasonId),
            )
        }
    }
}