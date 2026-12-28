package app.islet.client.ui
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teak.common.chrome.TeakChromeDefaults
import com.aritxonly.teak.common.chrome.TeakComposerBackground
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.material.TeakGlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.NewMessage
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommentComposerBody(
    content: CommentComposerContent, actions: CommentComposerActions,
    material: CommentComposerMaterial, modifier: Modifier,
    expandedVideoStyle: Boolean = false, showSyncToDynamic: Boolean = true,
) {
    if (expandedVideoStyle) {
        val colors = MiuixTheme.colorScheme
        val raise = if (app.islet.client.feature.settings.presentation.LocalSettingsBindings.current.bottomBarRaise) {
            TeakChromeDefaults.RaisedBottomBarExtra
        } else {
            0.dp
        }
        CommentEditorSheet(
            expanded = content.snapshot.editing,
            showEmoji = content.snapshot.showEmoji,
            bottomRaise = raise,
            modifier = modifier,
            trigger = {},
            field = {
                Column {
                    CommentComposerImageStrip(
                        content.pendingImages,
                        onRemove = actions::removeImage,
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    )
                    // 编辑面板输入区固定上下限：高度随内容小幅变化，不在打字时整块面板抖。
                    Box(Modifier.fillMaxWidth().heightIn(min = 116.dp, max = 160.dp)) {
                        CommentComposerTextField(content, actions, expanded = true)
                    }
                }
            },
            collapsedAction = {
                // 输入框收入编辑面板：点这个发言按钮才唤出面板。
                TeakGlassIconButton(
                    onClick = actions::openEditor,
                    size = 52.dp,
                    recipe = material.recipe,
                    backdrop = material.backdrop,
                ) {
                    AppGlyph(MiuixIcons.Glass.NewMessage, size = 24.dp, tint = colors.onBackgroundVariant)
                }
            },
            toolbar = { CommentComposerToolbar(content, actions, showSyncToDynamic, actions::toggleVideoEmoji) },
            emojiPanel = { height ->
                InlineCommentEmoji(
                    onPick = actions::pickEmoji,
                    modifier = Modifier.height(height),
                    backgroundColor = androidx.compose.ui.graphics.Color.White,
                    topFade = true,
                )
            },
            status = {
                if (content.snapshot.failed || content.snapshot.uploading) {
                    Text(
                        text = if (content.snapshot.uploading) "图片上传中…" else "发送失败，请重试",
                        color = colors.onBackgroundVariant,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 5.dp),
                    )
                }
            },
        )
        return
    }

    val showEmoji = content.snapshot.showEmoji
    val uploading = content.snapshot.uploading
    val failed = content.snapshot.failed
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    val imeDp = with(density) { imeBottom.toDp().value }
    val navDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    val raiseDp = if (app.islet.client.feature.settings.presentation.LocalSettingsBindings.current.bottomBarRaise) {
        TeakChromeDefaults.RaisedBottomBarExtra.value
    } else {
        0f
    }
    // 跟随系统 IME inset；键盘收起时停在抬高后的位置，避免临界点回弹。
    val animatedBottom = maxOf(imeDp, navDp + raiseDp)

    Box(modifier = modifier.fillMaxWidth()) {
        TeakComposerBackground()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = animatedBottom.dp, start = 12.dp, end = 12.dp)
                .padding(vertical = 8.dp),
        ) {
            AnimatedVisibility(
                visible = showEmoji,
                enter = expandVertically(tween(280, easing = EaseOutSoft)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(240, easing = EaseOutSoft)) + fadeOut(tween(160)),
            ) {
                EmojiPanel(
                    onPick = actions::pickEmoji,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            CommentComposerImageStrip(
                content.pendingImages,
                onRemove = actions::removeImage,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            )
            CommentComposerRow(content, actions, material)
            if (failed || uploading) {
                Text(
                    text = if (uploading) "图片上传中…" else "发送失败，请重试",
                    color = if (uploading) colors.onBackgroundVariant else MaterialTheme.colorScheme.error,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 5.dp),
                )
            }
        }
    }
}