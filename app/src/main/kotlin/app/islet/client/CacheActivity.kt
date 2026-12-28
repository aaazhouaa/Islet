package app.islet.client
import app.islet.client.navigateToVideo
import app.islet.client.ui.ActivityPageOptions
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.ui.CacheScreen
import app.islet.client.ui.TeakActivityScaffold

/** 离线缓存列表。 */
class CacheActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val settings = AppGraph.settings
        setContent {
            app.islet.client.ui.PhotoViewerRoot(animationsEnabled = settings.animationsEnabled) {
                TeakActivityScaffold(
                    settings = settings,
                    onBack = { finish() },
                    options = ActivityPageOptions(
                        title = "离线缓存",
                    ),
                ) {
                    CacheScreen(AppGraph.videoCache) { navigateToVideo(this@CacheActivity, it) }
                }
            }
        }
    }
}
