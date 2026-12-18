package app.islet.client.ui
import com.aritxonly.teak.common.theme.TeakUiStyle

import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.unit.sp
import com.aritxonly.teak.common.chrome.teakTopBarActionSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.islet.client.core.model.settings.MineLayout
import app.islet.client.feature.mine.application.*
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

@Composable
internal fun MineScreen(request: MineScreenRequest, navigation: MineNavigation, dependencies: MineDependencies,
    listState: androidx.compose.foundation.lazy.LazyListState) {
    val controller = remember(dependencies, request.profile?.mid, request.sessionRevision) { dependencies.createData(request.profile) }
    val preview = remember(controller) { dependencies.createPreview(request.profile) }
    val state by controller.state.collectAsState()
    val previews by preview.state.collectAsState()
    val layout by dependencies.layout.state.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(controller, preview) { onDispose { controller.close(); preview.close() } }
    LaunchedEffect(controller) { controller.load() }
    LaunchedEffect(preview, layout, lifecycle) {
        if (request.profile != null) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            preview.load(layout)
            awaitCancellation()
        }
    }
    val scope = rememberCoroutineScope()
    MinePage(request, state.profile ?: request.profile, navigation, dependencies,
        layout, previews, { kind -> scope.launch { preview.retry(kind) } }, listState)
}

@Composable
private fun MinePage(
    request: MineScreenRequest, shown: app.islet.client.core.model.user.UserProfile?,
    navigation: MineNavigation, dependencies: MineDependencies, layout: MineLayout,
    previews: MinePreviewUiState, retry: (MinePreviewKind) -> Unit, listState: androidx.compose.foundation.lazy.LazyListState,
) {
    val classic = TeakUiStyle.isClassic
    val shape = remember(classic) {
        TeakUiStyle.design.cardShape(ContinuousCornerShape(22.dp))
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // 设置圆钮在顶栏里垂直居中：内容从圆钮下沿再往下 20dp 开始。窄屏 Miuix 顶栏与宽屏
        // WideFoldTopAppBar 的折叠高度同为 CollapsedHeight。
        val settingsIconBottom = statusBarTop + TopAppBarDefaults.CollapsedHeight -
            (TopAppBarDefaults.CollapsedHeight - teakTopBarActionSize()) / 2
        val contentTop = settingsIconBottom + 20.dp
        // 避让放进可滚动内容，视口本身铺满窗口，才能滚入状态栏下的渐进模糊层。
        LazyColumn(Modifier.fillMaxSize(), state = listState,
            contentPadding = if (wide) PaddingValues(start = 22.dp, top = contentTop, end = 22.dp, bottom = 110.dp)
                else PaddingValues(top = contentTop, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(TeakUiStyle.design.itemSpacing(16.dp, 8.dp))) {
            if (request.profile == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (wide) {
                            MineGuest(shape, navigation.onLogin)
                            MineSettingsCard(navigation.onOpenSettings)
                        } else {
                            MineContentInset { MineGuest(shape, navigation.onLogin) }
                        }
                    }
                }
                if (request.showSentHistory) item { MineContentInset { MineRecent(shape, emptyList(), navigation) } }

            } else if (shown != null) {
                if (wide) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        Column(Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            MineProfileCard(shown, shape, navigation)
                            MineSubscriptionCard(navigation.onOpenSubscriptions)
                            MineSettingsCard(navigation.onOpenSettings)
                        }
                        Column(Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            MinePageContent(request, navigation, dependencies, layout, previews, retry)
                        }
                    }
                } else {
                    item { MineContentInset { MineProfileCard(shown, shape, navigation) } }
                    item { MineContentInset { MineShortcuts(navigation) } }
                    item { MineContentInset { MineSubscriptionCard(navigation.onOpenSubscriptions) } }
                    if (layout.history) item { MineContentInset { MinePreviewCard(MinePreviewKind.History, previews[MinePreviewKind.History], navigation, dependencies.playbackQueue::set) { retry(MinePreviewKind.History) } } }
                    if (layout.favorites) item { MineContentInset { MinePreviewCard(MinePreviewKind.Favorites, previews[MinePreviewKind.Favorites], navigation, dependencies.playbackQueue::set) { retry(MinePreviewKind.Favorites) } } }
                    if (layout.watchLater) item { MineContentInset { MinePreviewCard(MinePreviewKind.WatchLater, previews[MinePreviewKind.WatchLater], navigation, dependencies.playbackQueue::set) { retry(MinePreviewKind.WatchLater) } } }
                    if (request.showSentHistory) item { MineContentInset { MineRecent(shape, dependencies.recent(), navigation) } }

                }
            }
        }
    }
}

@Composable
private fun MinePageContent(
    request: MineScreenRequest, navigation: MineNavigation, dependencies: MineDependencies,
    layout: MineLayout, previews: MinePreviewUiState, retry: (MinePreviewKind) -> Unit,
) {
    val shape = remember { ContinuousCornerShape(22.dp) }
    MineShortcuts(navigation)
    val enabled = listOf(MinePreviewKind.History to layout.history,
        MinePreviewKind.Favorites to layout.favorites, MinePreviewKind.WatchLater to layout.watchLater)
    enabled.filter { it.second }.forEach { (kind, _) ->
        MinePreviewCard(kind, previews[kind], navigation, dependencies.playbackQueue::set) { retry(kind) }
    }
    if (request.showSentHistory) MineRecent(shape, dependencies.recent(), navigation)
}

@Composable
private fun MineContentInset(content: @Composable () -> Unit) {
    val inset = TeakUiStyle.design.contentInset(14.dp)
    Box(Modifier.padding(horizontal = inset)) { content() }
}

@Composable
private fun MineShortcuts(navigation: MineNavigation) {
    val classic = TeakUiStyle.isClassic
    Column(verticalArrangement = Arrangement.spacedBy(TeakUiStyle.design.itemSpacing(12.dp, 6.dp))) {
        Text("常用功能", Modifier.padding(horizontal = if (classic) 16.dp else 7.dp), fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onBackgroundVariant)
        MineQuickActions(
            TeakUiStyle.design.cardShape(ContinuousCornerShape(22.dp)),
            navigation,
        )
    }
}
