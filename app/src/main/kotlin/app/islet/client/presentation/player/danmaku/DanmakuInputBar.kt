package app.islet.client.ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.AppGraph
import app.islet.client.feature.video.application.*
import com.aritxonly.teak.common.chrome.TeakChromeDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 发表弹幕：与评论共用一个编辑面板样式，打开即展开。
 *
 * 面板常驻组合、用 [visible] 控制显隐：点击那一下不再首次构建整块面板（含玻璃背景与输入框），
 * 展开只切状态，和评论编辑面板保持一致。
 */
@Composable
fun DanmakuInputBar(visible: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val page = LocalVideoPageState.current
    val scope = rememberCoroutineScope()
    val controller = remember(page) { DanmakuInputStateHolder() }
    val form by controller.state.collectAsState()
    DisposableEffect(controller) { onDispose { controller.close() } }
    val ui = remember { DanmakuInputPresentationStateHolder() }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MiuixTheme.colorScheme
    val raise = if (AppGraph.settings.bottomBarRaise) TeakChromeDefaults.RaisedBottomBarExtra else 0.dp
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (!visible) {
            open = false
            return@LaunchedEffect
        }
        controller.reset()
        ui.showEmoji = false
        open = true
        // 输入框要等展开这一帧布局完成才能接焦点；面板和键盘同时起，
        // 避免「先出现面板、80ms 后再弹键盘」的二段跳。
        withFrameNanos { }
        if (runCatching { focusRequester.requestFocus() }.isFailure) {
            delay(60)
            runCatching { focusRequester.requestFocus() }
        }
        keyboard?.show()
    }
    fun dismiss() {
        if (!open) return
        // 面板自己按 IME 进度收起（CommentEditorSheet 的 retained 逻辑），父级可以立即摘掉遮罩。
        open = false
        focusManager.clearFocus()
        keyboard?.hide()
        onDismiss()
    }
    // 与评论面板一致：返回键关闭面板；键盘被系统收起（返回键第一下）时也退出。
    BackHandler(enabled = open) { dismiss() }
    ComposerImeDismissEffect(editing = open, auxiliary = ui.showEmoji, dismiss = { dismiss() })
    val closeTokenAtOpen = remember { page.danmakuInputClose }
    LaunchedEffect(page.danmakuInputClose) {
        if (page.danmakuInputClose == closeTokenAtOpen) return@LaunchedEffect
        dismiss()
    }
    fun send() {
        val request = controller.beginSend(page.danmakuSender) ?: return
        scope.launch { if (controller.completeSend(request) == DanmakuInputResult.Success) dismiss() }
    }
    CommentEditorSheet(
        expanded = open,
        showEmoji = ui.showEmoji,
        bottomRaise = raise,
        modifier = modifier,
        trigger = {},
        field = {
            Box(Modifier.fillMaxWidth().heightIn(min = 116.dp, max = 160.dp)) {
                DanmakuInputField(
                    text = form.text,
                    focusRequester = focusRequester,
                    onTextChange = controller::edit,
                    onSend = { send() },
                )
            }
        },
        collapsedAction = {},
        toolbar = {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                ComposerIconButton(ComposerIcon.Emoji, colors.onBackgroundVariant, onClick = {
                    val willShow = !ui.showEmoji
                    ui.showEmoji = willShow
                    runCatching { focusRequester.requestFocus() }
                    if (willShow) keyboard?.hide() else keyboard?.show()
                })
                Spacer(Modifier.width(4.dp))
                ComposerPublishButton("发送", form.text.isNotBlank() && !form.sending, { send() })
            }
        },
        emojiPanel = { height ->
            InlineCommentEmoji(
                onPick = { controller.append(it) },
                modifier = Modifier.height(height),
                backgroundColor = Color.White,
                topFade = true,
            )
        },
        status = {
            if (form.failed) {
                Text(
                    text = "发送失败，请确认已登录后重试",
                    color = colors.onBackgroundVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 5.dp),
                )
            }
        },
        // 面板常驻组合，收起态没有任何内容可显示，不要留一条空触发器。
        bottomChrome = false,
    )
}
internal class DanmakuInputPresentationStateHolder {
    var showEmoji by mutableStateOf(false)
}
