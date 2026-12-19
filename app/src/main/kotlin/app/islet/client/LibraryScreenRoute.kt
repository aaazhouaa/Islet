package app.islet.client
import app.islet.client.navigateToVideo
import app.islet.client.navigateToLogin
import android.content.Context
import androidx.compose.runtime.Composable
import app.islet.client.ui.LibraryScreen
import app.islet.client.ui.LibraryScreenRequest
import app.islet.client.ui.LibraryNavigation

@Composable
internal fun LibraryScreenRoute(
    context: Context, fixedMode: Int = 0, title: String = "收藏",
    searchOverlayHost: app.islet.client.ui.LibrarySearchOverlayHost? = null,
    initialFolderId: Long = 0L,
) {
    val owner = AppGraph.session.value?.mid
    LibraryScreen(
        LibraryScreenRequest(owner != null, owner, fixedMode, title, AppGraph.session.identity.revision, initialFolderId),
        LibraryNavigation({ navigateToLogin(context) }, { (context as? android.app.Activity)?.finish() },
            { navigateToVideo(context, it) }),
        AppGraph.libraryDependencies,
        searchOverlayHost = searchOverlayHost,
    )
}
