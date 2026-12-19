package app.islet.client.ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import app.islet.client.feature.library.application.*
import kotlinx.coroutines.launch

@Composable
internal fun LibraryEffects(runtime: LibraryRuntime) {
    val interaction by androidx.compose.runtime.key(runtime.interaction) { runtime.interaction.state.collectAsState() }
    val chrome = runtime.chrome
    val ui = runtime.presentation
    LaunchedEffect(runtime.interaction, runtime.pager.currentPage) { runtime.interaction.pageChanged() }
    // 收藏二级页优先消费返回：先关搜索，再退批量管理，再退回文件夹列表，最后退出页面。
    BackHandler {
        val favorites = runtime.data.state.value.favorites
        when (libraryBackAction(interaction.searching, interaction.batchMode, runtime.currentMode == 0 && favorites.openFolder)) {
            LibraryBackAction.Search -> runtime.closeSearch()
            LibraryBackAction.Batch -> runtime.exitBatchMode()
            LibraryBackAction.Folder -> runtime.closeFolder()
            LibraryBackAction.None -> runtime.navigation.onBack()
        }
    }
    LaunchedEffect(chrome.scrollTopRequest) {
        val tick = chrome.scrollTopRequest
        if (tick != ui.consumedScrollTop) { ui.consumedScrollTop = tick; if (tick > 0) ui.scrollTopTick = tick }
    }
    LaunchedEffect(chrome.batchRequest) {
        val tick = chrome.batchRequest
        if (tick != ui.consumedBatch) { ui.consumedBatch = tick; if (tick > 0) runtime.interaction.toggleBatch() }
    }
    LaunchedEffect(chrome.searchRequest) {
        val tick = chrome.searchRequest
        if (tick != ui.consumedSearch) { ui.consumedSearch = tick; if (tick > 0) runtime.interaction.toggleSearch() }
    }
    LaunchedEffect(interaction.batchMode, interaction.selected.size, runtime.currentMode) {
        chrome.batchVisible = interaction.batchMode; chrome.batchCount = interaction.selected.size
        chrome.batchCanTransfer = runtime.currentMode == 0
    }
    DisposableEffect(chrome) { onDispose { chrome.clearBatch() } }
    LaunchedEffect(runtime.data, runtime.request.loggedIn, runtime.request.fixedMode) {
        if (!runtime.request.loggedIn) return@LaunchedEffect
        when(runtime.request.fixedMode) {
            0 -> launch { runtime.data.loadFavorites() }
            1 -> launch { runtime.data.loadHistory() }
            2 -> launch { runtime.loadWatchLater() }
            else -> { launch { runtime.data.loadFavorites() }; launch { runtime.data.loadHistory() }; launch { runtime.loadWatchLater() } }
        }
    }
    // 收藏夹深链：文件夹列表一到就跳进目标夹，只消费一次。找不到（已删除/无权限）
    // 就停在文件夹列表，不弹额外错误。
    val targetFolderId = runtime.request.initialFolderId
    val consumedFolderId = remember(runtime.data) { mutableLongStateOf(0L) }
    val favorites by androidx.compose.runtime.key(runtime.data) {
        runtime.data.state.collectAsState()
    }
    LaunchedEffect(favorites.favorites.folders, targetFolderId, runtime.request.loggedIn) {
        if (!runtime.request.loggedIn || targetFolderId <= 0L) return@LaunchedEffect
        if (consumedFolderId.longValue == targetFolderId) return@LaunchedEffect
        val folders = favorites.favorites.folders
        if (folders.isEmpty()) return@LaunchedEffect
        val index = folders.indexOfFirst { it.id == targetFolderId }
        if (index < 0) return@LaunchedEffect
        consumedFolderId.longValue = targetFolderId
        runtime.data.openFolder(index)
    }
    LaunchedEffect(chrome.batchActionRequest) {
        val tick = chrome.batchActionRequest
        if (tick != ui.consumedBatchAction) { ui.consumedBatchAction = tick; runtime.batchAction(chrome.batchActionKey) }
    }
}
