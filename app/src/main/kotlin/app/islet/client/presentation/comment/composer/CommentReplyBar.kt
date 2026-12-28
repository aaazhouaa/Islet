package app.islet.client.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import com.aritxonly.teak.common.material.LocalTeakMaterialSpec
import com.aritxonly.teak.common.material.TeakGlassRecipes
import app.islet.client.AppGraph
import app.islet.client.feature.comment.application.CommentComposerImageLimit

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
    val context = LocalContext.current
    val imagePickerContract = remember {
        ActivityResultContracts.PickMultipleVisualMedia(CommentComposerImageLimit)
    }
    val imagePicker = key(controller) {
        rememberLauncherForActivityResult(imagePickerContract) { uris ->
            val owner = presentation.pickerOwner
            if (owner !== controller) return@rememberLauncherForActivityResult
            // 结果回调跑在 onResume 之前：这里不能清 pickerOwner，否则暂停期间的
            // true→false 组合从来看不到，选择器冷却不会生效，IME 收起会被误判成用户收键盘。
            presentation.pickerReturned = true
            if (uris.isNotEmpty()) {
                if (controller.state.value.pendingImages.size + uris.size > CommentComposerImageLimit) {
                    context.showToast("最多选择${CommentComposerImageLimit}张图片")
                }
                if (controller.selectImages(uris.map { it.toString() })) {
                    if (expandedVideoStyle) {
                        controller.setEditing(true)
                        page.replyEditing = true
                    }
                }
            }
        }
    }
    // 选择器收起后回到编辑面板：回调时窗口还没恢复焦点，requestFocus/showSoftInput 都会被系统忽略，
    // 等恢复后的下一帧再要焦点和键盘，拿到焦点才结束选择器会话（IME 冷却从这一刻起算）。
    val pickerActive = presentation.pickerOwner === controller
    LaunchedEffect(controller, pickerActive, presentation.pickerReturned) {
        if (!pickerActive || !presentation.pickerReturned) return@LaunchedEffect
        var focused = false
        var attempts = 0
        while (!focused && attempts++ < 5) {
            withFrameNanos { }
            focused = runCatching { presentation.focusRequester.requestFocus() }.getOrDefault(false)
        }
        if (focused) keyboard?.show()
        // 两个标记要一起在挂起结束后改：提前改会让本 effect 重启并在 withFrameNanos 处被取消。
        presentation.pickerReturned = false
        presentation.pickerOwner = null
    }
    val actions = CommentComposerActions(
        controller, page, runtime.scope, presentation.focusRequester, focusManager, keyboard,
        expandedVideoStyle,
    ) {
        presentation.pickerOwner = controller
        presentation.pickerReturned = false
        // 对齐 PiliPlus 的暂停失焦：先把焦点放掉，返回后的重新聚焦才会真正把键盘叫回来。
        focusManager.clearFocus()
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    CommentComposerEffects(
        page, controller, actions,
        snapshot.showEmoji || snapshot.showMentionPicker,
        pickerActive = pickerActive,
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
        val images = remember(snapshot.pendingImages) { snapshot.pendingImages.map(Uri::parse) }
        val content = CommentComposerContent(snapshot, images, page.replyTarget.name, presentation.focusRequester)
        CommentComposerBody(content, actions, material, modifier, expandedVideoStyle, showSyncToDynamic)
    }
}