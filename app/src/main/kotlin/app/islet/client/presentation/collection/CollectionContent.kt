package app.islet.client.presentation.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.AppGraph
import app.islet.client.core.common.formatCount
import app.islet.client.core.model.video.VideoItem
import app.islet.client.feature.collection.application.CollectionUiState
import app.islet.client.navigateToVideo
import app.islet.client.ui.ActivityPageOptions
import app.islet.client.ui.CoverAnchor
import app.islet.client.ui.TeakActivityScaffold
import app.islet.client.ui.TeakLoading
import app.islet.client.ui.coverAnchor
import app.islet.client.ui.putCoverThumb
import app.islet.client.ui.rememberCoverPreviewOpener
import app.islet.client.ui.rememberImageRequest
import app.islet.client.ui.rememberStatusBarTop
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CollectionContent(mid: Long, seasonId: Long, onBack: () -> Unit) {
    val controller = remember(mid, seasonId) { AppGraph.collectionStateHolder(mid, seasonId) }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(controller) { controller.load() }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    LaunchedEffect(controller, listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, count) ->
            if (controller.state.value.videos.isNotEmpty() && last >= count - 3) controller.loadMore()
        }
    }
    TeakActivityScaffold(
        settings = AppGraph.settings,
        onBack = onBack,
        options = ActivityPageOptions(title = "合集"),
    ) {
        CollectionScreen(
            state = state,
            listState = listState,
            onRetry = { scope.launch { controller.load() } },
            onOpenVideo = { video -> navigateToVideo(context, video) },
        )
    }
}

@Composable
private fun CollectionScreen(
    state: CollectionUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onRetry: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
) {
    val statusTop = rememberStatusBarTop()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp,
            top = statusTop + 64.dp,
            bottom = 48.dp,
        ),
    ) {
        val meta = state.meta
        if (meta == null) {
            item("collection-status") { CollectionStatus(state.loading, state.error, onRetry) }
            return@LazyColumn
        }
        item("collection-header") {
            Column {
                AsyncImage(
                    model = rememberImageRequest(meta.cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Text(
                    text = meta.title.ifBlank { "合集" },
                    modifier = Modifier.padding(top = 12.dp),
                    fontSize = 19.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                if (meta.description.isNotBlank()) {
                    Text(
                        text = meta.description,
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
                Text(
                    text = "${meta.total} 个视频",
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
        }
        items(state.videos, key = { it.bvid.ifBlank { it.aid.toString() } }) { video ->
            CollectionVideoRow(video) { onOpenVideo(video) }
        }
        if (state.loadingMore) {
            item("collection-loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    TeakLoading(size = 30.dp)
                }
            }
        }
    }
}

@Composable
private fun CollectionVideoRow(video: VideoItem, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val coverOpener = rememberCoverPreviewOpener()
    val coverAnchor = remember(video.bvid) { CoverAnchor() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AsyncImage(
            model = rememberImageRequest(video.cover, size = 480),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onSuccess = { putCoverThumb(video.cover, it.result.drawable) },
            modifier = Modifier
                .width(132.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceContainer)
                .coverAnchor(coverAnchor)
                .combinedClickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onClick,
                    onLongClick = { coverOpener.open(video.cover, coverAnchor, 8.dp) },
                ),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = video.title,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = colors.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatCount(video.play)}播放 · ${video.danmaku}弹幕",
                fontSize = 11.sp,
                color = colors.onBackgroundVariant,
            )
        }
    }
}

@Composable
private fun CollectionStatus(loading: Boolean, error: String?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            TeakLoading(size = 34.dp)
        } else if (error != null) {
            Text(error, fontSize = 13.sp, color = MiuixTheme.colorScheme.onBackgroundVariant)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "重试",
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onRetry() }.padding(8.dp),
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}