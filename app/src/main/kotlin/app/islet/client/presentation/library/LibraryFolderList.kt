package app.islet.client.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import app.islet.client.core.model.library.FavoriteContentType
import app.islet.client.core.model.library.FavoriteFolder
import app.islet.client.core.model.library.FavoriteSort
import com.aritxonly.teak.common.navigation.TeakMorphMenuHost
import com.aritxonly.teak.common.navigation.TeakMorphMenuState
import com.aritxonly.teak.common.modal.TeakPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 收藏夹行（PiliPlus fav/video 风格）：封面 + 标题 + 内容数 + 简介。
 * 封面用该夹最近收藏的视频封面（由状态层并发补齐），不是接口里收藏夹自带的 cover。
 * 收藏夹级操作（搜索/升序降序/排序/筛选/删除）都在二级页顶栏。
 */
@Composable
internal fun LibraryFolderRow(
    folder: FavoriteFolder,
    onOpen: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(132.dp)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = rememberImageRequest(folder.cover, size = 320),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f).height(82.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = folder.title,
                color = colors.onBackground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (folder.intro.isNotBlank()) {
                Text(
                    text = folder.intro,
                    color = colors.onBackgroundVariant,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${folder.count} 个内容",
                color = colors.onBackgroundVariant,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
    }
}

/** 「新建收藏夹」入口：与列表行同高，放在列表最上方。 */
@Composable
internal fun LibraryCreateFolderRow(onCreate: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onCreate)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("＋", color = colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(10.dp))
        Text("新建收藏夹", color = colors.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * 收藏夹二级页的顶栏菜单。
 *
 * 菜单状态、宿主都活在 Activity 层（和顶栏按钮同一个槽），页面内容只把当前值同步过来；
 * 开合时懒网格不会重组、不会重测，也就没有抖动。
 */
internal class LibraryFolderMenus {
    val sort = TeakMorphMenuState()
    val filter = TeakMorphMenuState()
}

/** 排序菜单：与筛选各自一个形变菜单，选中后立即收起。 */
@Composable
internal fun LibrarySortMenuHost(
    state: TeakMorphMenuState,
    sort: FavoriteSort,
    onSort: (FavoriteSort) -> Unit,
) {
    TeakMorphMenuHost(state) { dismiss ->
        FavoriteSort.entries.forEach { option ->
            TeakPopupItem(
                text = option.label,
                selected = option == sort,
                onClick = { dismiss { onSort(option) } },
            )
        }
    }
}

/** 筛选菜单：按内容类型过滤，重拉第一页。 */
@Composable
internal fun LibraryFilterMenuHost(
    state: TeakMorphMenuState,
    contentType: FavoriteContentType,
    onContentType: (FavoriteContentType) -> Unit,
) {
    TeakMorphMenuHost(state) { dismiss ->
        FavoriteContentType.entries.forEach { option ->
            TeakPopupItem(
                text = option.label,
                selected = option == contentType,
                onClick = { dismiss { onContentType(option) } },
            )
        }
    }
}

private val FavoriteSort.label: String
    get() = when (this) {
        FavoriteSort.Recent -> "最近收藏"
        FavoriteSort.MostPlayed -> "最多播放"
        FavoriteSort.RecentPublish -> "最近投稿"
    }

private val FavoriteContentType.label: String
    get() = when (this) {
        FavoriteContentType.All -> "全部"
        FavoriteContentType.Video -> "视频"
        FavoriteContentType.Audio -> "音频"
        FavoriteContentType.Season -> "合集"
    }

/**
 * 带下拉菜单的顶栏按钮在 LibraryChrome 里实现；这里只保留菜单内容与状态容器。
 */
