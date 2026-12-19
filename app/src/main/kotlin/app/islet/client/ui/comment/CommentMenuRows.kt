package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun CommentMenuRow(
    label: String,
    glyph: MenuGlyphKind?,
    tint: Color,
    danger: Boolean = false,
    onClick: () -> Unit,
) {

    // 直接用设置页二级菜单同一套菜单行：同样的高度、内边距、按压反馈和文字排版。
    com.aritxonly.teak.common.modal.TeakPopupItem(
        text = label,
        onClick = onClick,
        contentColor = tint,
        selected = false,
    )
}
