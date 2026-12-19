package com.aritxonly.teak.common.modal

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 锚定在页面坐标上的平色下拉菜单外壳。
 *
 * 视频操作菜单、设置/评论区长按菜单共用这一份：窗口、坐标换算与退场保活统一在这里；
 * 各业务只提供内容，避免每个调用点各写一遍 mounted/orientation/origin 逻辑。
 */
@Composable
fun TeakAnchoredMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    anchorInWindow: Rect,
    modifier: Modifier = Modifier,
    minWidth: Dp = 168.dp,
    maxWidth: Dp = 300.dp,
    maxHeight: Dp = 420.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    TeakPopupHost(
        show = visible,
        onDismissRequest = onDismiss,
        anchor = anchorInWindow,
        modifier = modifier,
        minWidth = minWidth,
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        content = content,
    )
}