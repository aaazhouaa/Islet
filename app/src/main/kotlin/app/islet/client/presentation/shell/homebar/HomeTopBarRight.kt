package app.islet.client.ui
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakGlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HomeTopBarRight(content: HomeTopBarContent, search: HomeTopBarSearch,
    actions: HomeTopBarActions, material: HomeTopBarMaterial) {
    val searchActive = search.active
    val unreadCount = content.unreadCount
    val onOpenMessages = actions.onOpenMessages
    val recipe = material.recipe
    val backdrop = material.backdrop
    val classic = com.aritxonly.teak.common.theme.TeakUiStyle.isClassic
    // 主题色图标走色板 primary：深色下会自动应用 80% 不透明度。
    val messageTint = MiuixTheme.colorScheme.primary
    if (searchActive) return
    if (classic) {
        UnreadBadgeHost(count = unreadCount) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(interactionSource = null, indication = null, onClick = onOpenMessages),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MiuixIcons.Messages, contentDescription = "消息", tint = messageTint,
                    modifier = Modifier.size(19.dp))
            }
        }
    } else {
        UnreadBadgeHost(count = unreadCount) {
            TeakGlassIconButton(
                flatBackgroundAlpha = com.aritxonly.teak.common.material.TeakGlassDefaults.flatBackgroundAlpha(),
                onClick = onOpenMessages, size = 40.dp, recipe = recipe, backdrop = backdrop,
            ) {
                Icon(MiuixIcons.Messages, contentDescription = "消息", tint = messageTint,
                    modifier = Modifier.size(19.dp))
            }
        }
    }

}
