package app.islet.client.ui
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.islet.client.feature.library.application.*
import com.aritxonly.teak.common.chrome.TeakTopOverlayButton
import com.aritxonly.teak.common.chrome.teakPageChromeGlyphColor
import com.aritxonly.teak.common.icons.AppGlyph
import com.aritxonly.teak.common.icons.LucideIcons
import com.aritxonly.teak.common.navigation.TeakBatchAction
import com.aritxonly.teak.common.navigation.TeakBatchActionBar
import com.aritxonly.teak.common.navigation.TeakMorphMenuAnchor
import com.aritxonly.teak.common.navigation.TeakMorphMenuState
import com.aritxonly.teak.common.modal.TeakPopupItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Sort

/**
 * 顶栏动作按钮的最小集合：搜索之后接二级页的升降序/排序/筛选。
 *
 * 排序与筛选各自走一个形变菜单：菜单从按钮矩形长出来，锚点就是按钮本身，
 * 既不会落到按钮旁边的空位，也不额外开 Dialog 窗口去挤压页面。
 */
@Composable
internal fun LibraryTopActions(
    menuState: TeakMorphMenuState,
    folderOpen: Boolean = false,
    descending: Boolean = false,
    sortMenu: TeakMorphMenuState? = null,
    filterMenu: TeakMorphMenuState? = null,
    onToggleDescending: () -> Unit = {},
) {
    val LibraryPageBus = LocalPageChromeState.current

    TeakTopOverlayButton(onClick = { LibraryPageBus.requestSearch() }) {
        LibrarySearchGlyph()
    }
    if (folderOpen) {
        // 升降序用排序语义的箭头：降序（新的在上）= 宽到窄，升序 = 窄到宽。
        LibraryGlyphTopButton(
            icon = if (descending) LucideIcons.ArrowDownWideNarrow else LucideIcons.ArrowUpNarrowWide,
            description = if (descending) "降序" else "升序",
            onClick = onToggleDescending,
        )
        if (sortMenu != null) {
            LibraryMorphTopButton(sortMenu, "排序方式") { onClick ->
                LibraryGlyphTopButton(MiuixIcons.Sort, "排序方式", onClick)
            }
        }
        if (filterMenu != null) {
            LibraryMorphTopButton(filterMenu, "筛选内容类型") { onClick ->
                LibraryGlyphTopButton(MiuixIcons.Filter, "筛选内容类型", onClick)
            }
        }
    }
    // 省略号现在走 BiliPai 同款形变菜单：按钮被吸进面板，菜单从按钮位置长出来。
    TeakMorphMenuAnchor(menuState) { onClick ->
        TeakTopOverlayButton(onClick = onClick) {
            LibraryThreeDotsGlyph()
        }
    }
}

@Composable
internal fun LibraryMorphMenuContent(
    dismiss: (after: () -> Unit) -> Unit,
    folderOpen: Boolean = false,
    canDeleteFolder: Boolean = false,
    onDeleteFolder: (() -> Unit)? = null,
) {
    val LibraryPageBus = LocalPageChromeState.current

    TeakPopupItem(
        text = "回到顶部",
        onClick = { dismiss { LibraryPageBus.requestScrollTop() } },
    )
    TeakPopupItem(
        text = "批量管理",
        onClick = { dismiss { LibraryPageBus.requestBatch() } },
    )
    // 删除文件夹只在二级收藏夹里给入口，且默认收藏夹不可删。
    if (folderOpen && canDeleteFolder && onDeleteFolder != null) {
        TeakPopupItem(
            text = "删除文件夹",
            onClick = { dismiss { onDeleteFolder() } },
            contentColor = Color(0xFFE5484D),
        )
    }
}

@Composable
internal fun LibraryBatchOverlay() {
    val LibraryPageBus = LocalPageChromeState.current

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomEnd,
    ) {
        TeakBatchActionBar(
            visible = LibraryPageBus.batchVisible,
            selectedCount = LibraryPageBus.batchCount,
            actions = buildList {
                add(TeakBatchAction("all", "全选"))
                add(
                    TeakBatchAction(
                        "delete",
                        "删除",
                        enabled = LibraryPageBus.batchCount > 0,
                        danger = true,
                    ),
                )
                if (LibraryPageBus.batchCanTransfer) {
                    add(
                        TeakBatchAction(
                            "move",
                            "移动到",
                            enabled = LibraryPageBus.batchCount > 0,
                        ),
                    )
                    add(
                        TeakBatchAction(
                            "copy",
                            "复制到",
                            enabled = LibraryPageBus.batchCount > 0,
                        ),
                    )
                }
                add(TeakBatchAction("cancel", "取消"))
            },
            onAction = { LibraryPageBus.sendBatchAction(it.key) },
            modifier = Modifier
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 14.dp),
        )
    }
}

@Composable
internal fun LibrarySearchGlyph() {
    top.yukonga.miuix.kmp.basic.Icon(
        imageVector = top.yukonga.miuix.kmp.icon.MiuixIcons.Search,
        contentDescription = "搜索",
        tint = teakPageChromeGlyphColor(),
        modifier = Modifier.size(22.dp),
    )
}

@Composable
internal fun LibraryThreeDotsGlyph() {
    top.yukonga.miuix.kmp.basic.Icon(
        imageVector = top.yukonga.miuix.kmp.icon.MiuixIcons.More,
        contentDescription = "更多",
        tint = teakPageChromeGlyphColor(),
        modifier = Modifier.size(22.dp),
    )
}

/** 顶栏图标按钮：22dp 图形，与搜索 / 更多肉眼尺寸一致。 */
@Composable
private fun LibraryGlyphTopButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    TeakTopOverlayButton(onClick = onClick) {
        top.yukonga.miuix.kmp.basic.Icon(
            imageVector = icon,
            contentDescription = description,
            tint = teakPageChromeGlyphColor(),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun LibraryGlyphTopButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    TeakTopOverlayButton(onClick = onClick) {
        AppGlyph(icon, teakPageChromeGlyphColor(), size = 22.dp, contentDescription = description)
    }
}

/** 带形变菜单的顶栏按钮：按钮自身就是菜单锚点，菜单从这里长出来。 */
@Composable
private fun LibraryMorphTopButton(
    state: TeakMorphMenuState,
    description: String,
    content: @Composable (onClick: () -> Unit) -> Unit,
) {
    TeakMorphMenuAnchor(state, modifier = Modifier.semantics { contentDescription = description }) { onClick ->
        content(onClick)
    }
}
