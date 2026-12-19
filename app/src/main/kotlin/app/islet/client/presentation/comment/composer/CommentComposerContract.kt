package app.islet.client.ui
import android.net.Uri
import androidx.compose.ui.focus.FocusRequester
import app.islet.client.feature.comment.application.CommentComposerUiState

internal data class CommentComposerContent(
    val snapshot: CommentComposerUiState,
    val pendingPreview: Uri?,
    val replyName: String?,
    val focusRequester: FocusRequester,
)
