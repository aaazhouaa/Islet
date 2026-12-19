package app.islet.client
internal data class PrivateChatComposerContent(
    val draft: String, val showEmoji: Boolean, val pendingImage: android.net.Uri?,
    val sending: Boolean, val uploading: Boolean,
)
internal class PrivateChatComposerActions(
    val onDraftChange: (String) -> Unit, val onToggleEmoji: () -> Unit, val onPickEmoji: (String) -> Unit,
    val onPickImage: () -> Unit, val onClearImage: () -> Unit, val onSend: () -> Unit,
)
