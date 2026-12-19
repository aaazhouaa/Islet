package app.islet.client.feature.video.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/** 互动栏的一项；图标尺寸统一由 [ActionStat] 决定。 */
private class InteractionItem(
    val label: String,
    val value: Long,
    val kind: ActionKind,
    val iconRes: Int,
    val active: Boolean,
    val onClick: () -> Unit,
    val onLongPress: (() -> Unit)? = null,
)

/**
 * 详情页互动栏：点赞 / 点踩 / 投币 / 收藏 / 下载 / 稍后再看 / 分享。
 *
 * 「下载」和「稍后再看」原先只在播放器「更多」面板里，这里补成可直达的入口；
 * 七项等宽均分，所以图标按原来的 27dp 缩到 19dp（约 -30%），否则相邻图标会挤在一起。
 */
@Composable
internal fun VideoMetadataInteractions(
    interaction: app.islet.client.feature.video.application.VideoInteractionState,
    actions: VideoMetadataActions, appearance: VideoMetadataAppearance,
) {
    val icons = appearance.icons
    // 蓄力进度由点赞驱动，投币 / 收藏只跟着显示，所以状态放在互动栏这一层。
    val charge = remember { TripleChargeStateHolder() }
    val items = listOf(
        InteractionItem("点赞", interaction.likeCount, ActionKind.ThumbUp, icons.like(interaction.liked), interaction.liked,
            { actions.toggleLike() }, { actions.tripleAction() }),
        InteractionItem("点踩", 0, ActionKind.ThumbDown, icons.dislike(interaction.disliked), interaction.disliked,
            { actions.toggleDislike() }),
        InteractionItem("投币", interaction.coinCount, ActionKind.Coin, icons.coin, interaction.coined,
            { actions.giveCoin() }),
        InteractionItem("收藏", interaction.favoriteCount, ActionKind.Star, icons.favorite(interaction.favorited), interaction.favorited,
            { actions.toggleFavorite() }),
        InteractionItem("下载", 0, ActionKind.Download, icons.download, false,
            { actions.download() }),
        InteractionItem("稍后再看", 0, ActionKind.WatchLater, icons.watchLater, interaction.inWatchLater,
            { actions.addWatchLater() }),
        InteractionItem("分享", interaction.shareCount, ActionKind.Share, icons.share, false,
            { actions.shareVideo() }),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items.forEach { item ->
            ActionStat(
                modifier = Modifier.weight(1f),
                label = item.label,
                value = item.value,
                kind = item.kind,
                iconRes = item.iconRes,
                accentColor = appearance.accentColor,
                active = item.active,
                charge = when (item.kind) {
                    ActionKind.ThumbUp, ActionKind.Coin, ActionKind.Star -> charge
                    else -> null
                },
                onClick = item.onClick,
                onLongPress = item.onLongPress,
            )
        }
    }
}
