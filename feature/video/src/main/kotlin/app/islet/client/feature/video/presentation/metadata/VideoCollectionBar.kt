package app.islet.client.feature.video.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.theme.LocalTeakContentColors
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Playlist
import top.yukonga.miuix.kmp.icon.glass.NotificationFill
import top.yukonga.miuix.kmp.icon.glass.NotificationMuted
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 横栏与展开面板共用的图标尺寸：原来 13–15dp 在一行里过小，与 PiliPlus 的 22 对齐。 */
internal val CollectionIconSize = 22.dp

/** 横栏点击热区不小于 32dp；图标本身仍按 [CollectionIconSize] 绘制。 */
private val CollectionHitSize = 32.dp

/**
 * 合集入口（PiliPlus SeasonPanel 同款）：一条紧凑横栏，显示合集名与当前进度，
 * 点击弹出整表选集面板；不再在详情页内嵌展开列表。
 *
 * 订阅按钮不在这里：它跟标题一起放在展开面板的头部。
 */
@Composable
internal fun VideoCollectionBar(
    title: String, count: Int, currentIndex: Int,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val background = LocalTeakContentColors.current.groupedBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CollectionHitSize)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppGlyph(MiuixIcons.Playlist, colors.primary, size = CollectionIconSize)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "合集：$title",
            color = colors.onBackground,
            fontSize = 12.5.sp,
            // 合集名较长时换到第二行，逐行左对齐；靠 weight 吃掉剩余宽度，不被左侧图标挤成居中。
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            // 当前稿件不在合集里时（-1）不谎报 1/N，只显示合集总集数。
            text = if (currentIndex >= 0) "${currentIndex + 1}/$count" else "共 $count 集",
            color = colors.primary,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        AppGlyph(MiuixIcons.ChevronForward, colors.onBackgroundVariant, size = CollectionIconSize)
    }
}
