package app.islet.client
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.icons.LucideIcons
import com.aritxonly.teak.common.material.TeakIconButton
import com.aritxonly.teak.common.material.TeakPanel
import com.kyant.shapes.Capsule
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.aritxonly.teak.common.material.teakControlShadow

/**
 * 私信输入栏：直接复用视频页评论输入框的同一套结构
 * （胶囊 + 外阴影 + 46..160dp 高度 + 文字/操作行叠放）。
 */
@Composable
internal fun PrivateChatComposerRow(
    content: PrivateChatComposerContent, actions: PrivateChatComposerActions,
) {
    val onToggleEmoji = actions.onToggleEmoji
    val classic = com.aritxonly.teak.common.theme.TeakUiStyle.isClassic
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.weight(1f).then(
                if (classic) Modifier else Modifier.teakControlShadow(Capsule()),
            ),
        ) {
            TeakPanel(
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp, max = 160.dp),
                shape = Capsule(),
                color = if (classic) MiuixTheme.colorScheme.surfaceContainerHigh else null,
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.fillMaxWidth()) {
                    PrivateChatTextField(content, actions)
                    PrivateChatActionRow(content, actions)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        TeakIconButton(
            onClick = onToggleEmoji,
            size = 46.dp,
        ) {
            AppGlyph(LucideIcons.FaceGrinning, size = 19.dp, tint = MiuixTheme.colorScheme.onBackgroundVariant)
        }
    }
}
