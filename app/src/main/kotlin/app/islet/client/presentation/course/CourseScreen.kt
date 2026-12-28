package app.islet.client.presentation.course

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.core.model.course.CourseDetail
import app.islet.client.core.model.course.CourseEpisode
import app.islet.client.feature.course.application.CourseUiState
import app.islet.client.ui.CoverAnchor
import app.islet.client.ui.TeakLoading
import app.islet.client.ui.coverAnchor
import app.islet.client.ui.putCoverThumb
import app.islet.client.ui.rememberCoverPreviewOpener
import app.islet.client.ui.rememberImageRequest
import app.islet.client.ui.rememberStatusBarTop
import coil.compose.AsyncImage
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CourseScreen(
    state: CourseUiState,
    initialEpId: Long,
    onRetry: () -> Unit,
    onOpenEpisode: (CourseDetail, CourseEpisode) -> Unit,
) {
    val course = state.detail
    val statusTop = rememberStatusBarTop()
    var openedInitial by remember(course?.seasonId, initialEpId) { mutableStateOf(false) }
    // 课程课时链接（cheese/play/epN）：列表落地后直接打开该课时，返回时仍能看到课程目录。
    LaunchedEffect(course, initialEpId) {
        val detail = course ?: return@LaunchedEffect
        if (openedInitial || initialEpId <= 0L) return@LaunchedEffect
        val episode = detail.episodes.firstOrNull { it.epId == initialEpId } ?: return@LaunchedEffect
        openedInitial = true
        onOpenEpisode(detail, episode)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp,
            top = statusTop + 64.dp,
            bottom = 48.dp,
        ),
    ) {
        if (course == null) {
            item("course-status") { CourseStatus(state.loading, state.error, onRetry) }
            return@LazyColumn
        }
        item("course-cover") {
            val coverOpener = rememberCoverPreviewOpener()
            val coverAnchor = remember { CoverAnchor() }
            AsyncImage(
                model = rememberImageRequest(course.cover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { putCoverThumb(course.cover, it.result.drawable) },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .coverAnchor(coverAnchor)
                    .combinedClickable(
                        interactionSource = null,
                        indication = null,
                        onClick = {},
                        onLongClick = { coverOpener.open(course.cover, coverAnchor, 12.dp) },
                    ),
            )
        }
        item("course-title") {
            Column(Modifier.padding(top = 12.dp)) {
                Text(
                    text = course.title,
                    fontSize = 19.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onBackground,
                )
                if (course.subtitle.isNotBlank()) {
                    Text(
                        text = course.subtitle,
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
                if (course.releaseInfo.isNotBlank()) {
                    Text(
                        text = course.releaseInfo,
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
            }
        }
        if (course.upName.isNotBlank()) {
            item("course-up") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = rememberImageRequest(course.upFace),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(28.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = course.upName,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                }
            }
        }
        item("course-ep-head") {
            Text(
                text = "课程目录 · ${course.episodes.size} 课时",
                modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
        }
        items(course.episodes, key = { it.epId }) { episode ->
            CourseEpisodeRow(episode) { onOpenEpisode(course, episode) }
        }
    }
}

@Composable
private fun CourseEpisodeRow(episode: CourseEpisode, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = episode.index.toString(),
            modifier = Modifier.width(30.dp),
            fontSize = 12.sp,
            color = if (episode.canView) colors.onBackgroundVariant else colors.onBackgroundVariant.copy(alpha = 0.5f),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = episode.title,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                maxLines = 2,
                color = if (episode.canView) colors.onBackground else colors.onBackground.copy(alpha = 0.6f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatCourseDuration(episode.durationSec),
                    fontSize = 11.sp,
                    color = colors.onBackgroundVariant,
                )
                if (!episode.canView) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = episode.previewToast.ifBlank { "未解锁" },
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceContainer)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        fontSize = 10.sp,
                        color = colors.onBackgroundVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseStatus(loading: Boolean, error: String?, onRetry: () -> Unit) {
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
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onRetry() }.padding(8.dp),
            )
        }
    }
}

private fun formatCourseDuration(seconds: Int): String {
    if (seconds <= 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}