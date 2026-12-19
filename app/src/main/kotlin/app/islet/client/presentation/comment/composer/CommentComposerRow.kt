package app.islet.client.ui
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.icons.LucideIcons
import com.aritxonly.teak.common.material.TeakIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommentComposerRow(content: CommentComposerContent, actions: CommentComposerActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CommentComposerInput(content, actions)
        Spacer(Modifier.width(8.dp))
        TeakIconButton(
            onClick = actions::toggleEmoji,
            size = 46.dp,
        ) {
            AppGlyph(LucideIcons.FaceGrinning, size = 19.dp, tint = MiuixTheme.colorScheme.onBackgroundVariant)
        }
    }

}
