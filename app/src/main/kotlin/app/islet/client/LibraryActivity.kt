package app.islet.client
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.ui.LibraryPageShell

class LibraryActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val settings = AppGraph.settings
        setContent {
            com.aritxonly.teak.common.navigation.TeakMorphMenuProvider {
                LibraryPageShell(
                    context = this@LibraryActivity,
                    settings = settings,
                    title = "收藏",
                    fixedMode = 0,
                    onBack = { finish() },
                    initialFolderId = intent.getLongExtra(EXTRA_FOLDER_ID, 0L),
                )
            }
        }
    }

    companion object {
        /** 站内收藏夹链接直达某个收藏夹（media_id）。 */
        const val EXTRA_FOLDER_ID = "app.islet.client.LIBRARY_FOLDER_ID"
    }
}
