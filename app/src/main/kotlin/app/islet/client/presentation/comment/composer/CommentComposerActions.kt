package app.islet.client.ui
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.SoftwareKeyboardController
import app.islet.client.feature.comment.application.CommentComposerStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class CommentComposerActions(
    private val controller: CommentComposerStateHolder,
    private val page: VideoPagePresentationState,
    private val scope: CoroutineScope,
    private val focusRequester: FocusRequester,
    private val focusManager: FocusManager,
    private val keyboard: SoftwareKeyboardController?,
    private val expandedVideoStyle: Boolean = false,
    val pickImage: () -> Unit,
) {
    fun setDraft(value: String) = controller.setDraft(value)
    fun pickEmoji(value: String) = controller.appendEmoji(value)
    fun removeImage(index: Int) = controller.removeImage(index)
    fun toggleSyncToDynamic() = controller.toggleSyncToDynamic()
    fun insertMention() { controller.showMentionPicker(true) }
    fun closeMentionPicker() { controller.showMentionPicker(false) }
    fun selectMention(name: String, mid: Long) {
        controller.selectMention(name, mid)
        scope.launch {
            delay(80)
            focusReply()
            keyboard?.show()
        }
    }
    fun focusChanged(focused: Boolean) {
        if (focused) {
            controller.setEditing(true); page.replyEditing = true
        } else if (!expandedVideoStyle && !controller.state.value.showEmoji) {
            controller.setEditing(false); page.replyEditing = false
        }
    }
    fun focusReply() {
        runCatching { focusRequester.requestFocus() }
        controller.setEditing(true); page.replyEditing = true
    }
    fun openEditor() {
        // 先展开面板再去要焦点：输入框可能还没组合，requestFocus 会失败，
        // 失败时走页面那条 60ms 后重试的请求，避免「面板出来了但键盘不弹」。
        controller.setEditing(true); page.replyEditing = true
        val focused = runCatching { focusRequester.requestFocus() }.isSuccess
        keyboard?.show()
        if (!focused) page.requestReplyFocus++
    }
    fun toggleEmoji() {
        controller.toggleEmoji()
        page.replyEditing = true
        runCatching { focusRequester.requestFocus() }
    }
    /** 视频页/动态详情的编辑面板：先切表情再按新状态收/弹键盘。 */
    fun toggleVideoEmoji() {
        toggleEmoji()
        if (controller.state.value.showEmoji) keyboard?.hide() else keyboard?.show()
    }
    fun dismiss() {
        controller.dismiss({
            focusManager.clearFocus()
            keyboard?.hide()
            page.replyEditing = false
        }, { page.replyTarget.clear() })
    }

    /**
     * 返回键和点空白处共用：输入栏整体退出。草稿按回复对象存起来（下次回复同一个人会带回来），
     * 图片/表情面板/编辑态清掉，不留下「收起来但还能继续输入」的半开状态。
     */
    fun exit() {
        if (expandedVideoStyle && controller.state.value.editing) {
            dismiss()
            return
        }
        controller.saveAndDetach()
        focusManager.clearFocus()
        keyboard?.hide()
        page.replyEditing = false
        page.replyTarget.clear()
    }
    fun send() {
        val snapshot = controller.state.value
        val sync = snapshot.syncToDynamic
        val mentions = snapshot.mentions
        val request = controller.beginSend {
            page.commentSender?.let { sender -> { text, pictures -> sender(text, pictures, sync, mentions) } }
        } ?: return
        scope.launch { if (controller.send(request)) dismiss() }
    }
}