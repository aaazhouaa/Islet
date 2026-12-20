package app.islet.client.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import com.aritxonly.teak.common.material.LocalTeakMaterialSpec
import com.aritxonly.teak.common.material.TeakGlassRecipes
import app.islet.client.AppGraph
import kotlinx.coroutines.launch

@Composable
fun CommentReplyBar(
    modifier: Modifier = Modifier,
    expandedVideoStyle: Boolean = false,
    showSyncToDynamic: Boolean = true,
) {
    val page = LocalVideoPageState.current
    val runtime = rememberCommentComposerRuntime(page)
    val controller = runtime.controller
    val snapshot by key(controller) { controller.state.collectAsState() }
    val presentation = remember(controller) { CommentComposerPresentationStateHolder() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val imagePicker = key(controller) {
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            val owner = presentation.pickerOwner
            presentation.pickerOwner = null
            if (uri != null && owner === controller && controller.selectImage(uri.toString())) {
                if (expandedVideoStyle) {
                    controller.setEditing(true)
                    page.replyEditing = true
                }
                runtime.scope.launch { controller.upload(uri.toString()) }
            }
            // 选择器收起后回到编辑面板：取消或选中都把焦点和键盘还给输入框。
            if (owner === controller) {
                runCatching { presentation.focusRequester.requestFocus() }
                keyboard?.show()
            }
        }
    }
    val actions = CommentComposerActions(
        controller, page, runtime.scope, presentation.focusRequester, focusManager, keyboard,
        expandedVideoStyle,
    ) {
        presentation.pickerOwner = controller
        imagePicker.launch("image/*")
    }
    CommentComposerEffects(
        page, controller, actions,
        snapshot.showEmoji || snapshot.showMentionPicker,
        pickerActive = presentation.pickerOwner === controller,
    )
    // 首帧面板还没组合时 FocusRequester 未 attach，requestFocus 会被吞掉；
    // editing 变 true 后再补一次，否则键盘不弹、面板停在屏外。
    LaunchedEffect(controller, snapshot.editing) {
        if (expandedVideoStyle && snapshot.editing) {
            presentation.focusRequester.requestFocus()
            if (!snapshot.showEmoji) keyboard?.show()
        }
    }
    if (snapshot.showMentionPicker) {
        CommentMentionPicker(
            search = { keyword ->
                runCatching { AppGraph.api.searchUsers(keyword) }.fold(
                    onSuccess = { app.islet.client.core.common.Outcome.Success(it) },
                    onFailure = {
                        app.islet.client.core.common.Outcome.Failure(
                            app.islet.client.core.common.AppError.Network(it.message ?: "搜索失败"),
                        )
                    },
                )
            },
            onSelect = actions::selectMention,
            onDismiss = actions::closeMentionPicker,
        )
    }
    val material = CommentComposerMaterial(
        TeakGlassRecipes.floatingNavigation(LocalTeakMaterialSpec.current.fineTuning), LocalTeakBackdrop.current)
    key(controller) {
        val preview = remember(snapshot.pendingPreview) { snapshot.pendingPreview?.let(Uri::parse) }
        val content = CommentComposerContent(snapshot, preview, page.replyTarget.name, presentation.focusRequester)
        CommentComposerBody(content, actions, material, modifier, expandedVideoStyle, showSyncToDynamic)
    }
}