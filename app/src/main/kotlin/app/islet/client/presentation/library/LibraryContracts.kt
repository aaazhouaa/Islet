package app.islet.client.ui
import androidx.compose.runtime.State
import app.islet.client.core.model.library.FavoriteContentType
import app.islet.client.core.model.library.FavoriteFolder
import app.islet.client.core.model.library.FavoriteSort
import app.islet.client.core.model.library.HistoryItem
import app.islet.client.core.model.video.VideoItem
import app.islet.client.feature.library.application.*
internal val MODES = listOf("收藏", "历史", "稍后再看")
internal data class LibraryScreenRequest(val loggedIn: Boolean, val owner: Long?, val fixedMode: Int? = null, val title: String = "收藏", val sessionRevision: Long = 0, val initialFolderId: Long = 0)
internal class LibraryNavigation(val onNeedLogin: () -> Unit, val onBack: () -> Unit, val onOpenVideo: (VideoItem) -> Unit)
internal class LibraryDependencies(
    val createData: () -> LibraryStateHolder,
    val createInteraction: (kotlinx.coroutines.CoroutineScope, String) -> LibraryInteractionStateHolder,
    val playbackQueue: app.islet.client.core.application.PlaybackQueueStateHolder,
    val localCollection: app.islet.client.core.application.LocalVideoCollectionStateHolder,
)
internal data class LibraryModeContent(
    val folders: List<FavoriteFolder>, val foldersReady: Boolean, val folderIndex: Int,
    val folderVideos: List<VideoItem>, val historyEntries: List<HistoryItem>, val watchLaterEntries: List<HistoryItem>,
    val loading: Boolean, val error: String?, val batchMode: Boolean, val selected: Set<String>, val canLoadMore: Boolean,
    /** 收藏 tab 是否已点进某个收藏夹：false 时 mode 0 显示文件夹列表，true 时显示视频网格。 */
    val folderOpen: Boolean = false,
    /** 稍后再看的完整列表：进视频时整页加入播放队列，连播不会只覆盖当前已加载的前 20 条。 */
    val allWatchLater: List<VideoItem> = emptyList(),
    /** 二级页操作栏的当前查询状态，用来给菜单打选中态；只在 folderOpen 时有意义。 */
    val folderSort: FavoriteSort = FavoriteSort.Recent,
    val folderContentType: FavoriteContentType = FavoriteContentType.All,
    val folderDescending: Boolean = false,
)
/** 用户手动删除的 key 与序号：只用来触发删除粒子，换页/刷新时不带。 */
internal data class LibraryRemoval(val seq: Int, val keys: Set<String>)
internal data class LibraryModeLayout(
    val mode: Int, val title: String, val showModeTabs: Boolean, val isActive: Boolean,
    val modeProgress: State<Float>, val scrollTopTick: Int,
    val removal: LibraryRemoval? = null,
    /** 大标题下方的副标题：收藏夹二级页用来显示「N 个内容」。 */
    val titleSubtitle: String? = null,
)
internal class LibraryModeActions(
    val owner: Any, val onSelectMode: (Int) -> Unit, val onToggleSelected: (String) -> Unit,
    val onFolderSelect: (Int) -> Unit, val onOpenVideo: (VideoItem) -> Unit, val onLoadMore: () -> Unit,
    val onPrepareQueue: (List<VideoItem>, String, String) -> Unit,
    /** 稍后再看等入口：整页作为本地合集。 */
    val onPrepareCollection: (List<VideoItem>, String, String) -> Unit,
    /** 长按视频：弹出和首页同款的锚定下拉菜单（选项取批量管理的功能）。 */
    val onLongPressVideo: (VideoItem) -> Unit = {},
    /** 收藏 tab：点「新建」打开新建收藏夹对话框；空表示不可创建。 */
    val onCreateFolder: (() -> Unit)? = null,
    /** 收藏 tab：文件夹列表里点某个收藏夹，进入二级视频页。 */
    val onOpenFolder: (Int) -> Unit = {},
    /** 收藏 tab：二级页返回文件夹列表。 */
    val onCloseFolder: () -> Unit = {},
    /** 收藏 tab：删除收藏夹（已过二次确认）。 */
    val onDeleteFolder: (FavoriteFolder) -> Unit = {},
    /** 收藏 tab 二级页：打开收藏夹内搜索（沿用 interaction.searching 那条路径）。 */
    val onSearchFolder: () -> Unit = {},
    /** 收藏 tab 二级页：切换排序（接口 order 参数，重拉第一页）。 */
    val onSortFolder: (FavoriteSort) -> Unit = {},
    /** 收藏 tab 二级页：正序/倒序，只翻转已加载列表的显示顺序（顶栏按钮用）。 */
    val onToggleFolderDescending: () -> Unit = {},
    /** 收藏 tab 二级页：按内容类型筛选（接口 type 参数，重拉第一页）。 */
    val onFilterFolder: (FavoriteContentType) -> Unit = {},
    /** 省略号与长按共用同一菜单；坐标用于锚定。 */
    val onVideoMenu: (VideoItem, androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> },
)
