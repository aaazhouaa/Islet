package com.aritxonly.teak.common.modal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakModalKind
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
data class MiuixModalSurface(
    val modifier: Modifier,
    val backgroundColor: Color,
)

/** 所有 Miuix 弹层共用主题表面色；形状与圆角由弹层自己决定。 */
@Composable
fun rememberMiuixModalSurface(kind: TeakModalKind): MiuixModalSurface =
    MiuixModalSurface(Modifier, MiuixTheme.colorScheme.surfaceContainer)

/** 条件调用方可能在退场动画结束前消失，因此弹层由根级宿主托管。 */
@Composable
fun MiuixDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    summary: String? = null,
    modifier: Modifier = Modifier,
    maxWidth: Dp = TeakModalDefaults.DialogMaxWidth,
    /** true 强制走大屏居中式（缩放淡入 + 屏幕正中）；null 跟随窗口尺寸判断。 */
    largeScreen: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val request = MiuixDialogRequest(
        title, summary, modifier, minOf(maxWidth, TeakModalDefaults.DialogMaxWidth),
        currentCompositionLocalContext, onDismissRequest, largeScreen, content,
    )
    MiuixDialogSurface(show, request, onDismissFinished = {})
}