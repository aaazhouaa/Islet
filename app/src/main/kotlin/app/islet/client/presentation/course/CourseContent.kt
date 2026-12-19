package app.islet.client.presentation.course

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.islet.client.AppGraph
import app.islet.client.core.model.course.CourseDetail
import app.islet.client.core.model.course.CourseEpisode
import app.islet.client.core.model.video.VideoItem
import app.islet.client.core.model.video.VideoItemExtras
import app.islet.client.core.navigation.Route
import app.islet.client.navigation.createRouteIntent
import app.islet.client.ui.ActivityPageOptions
import app.islet.client.ui.TeakActivityScaffold
import app.islet.client.ui.teakTapHaptic
import kotlinx.coroutines.launch

@Composable
internal fun CourseContent(seasonId: Long, epId: Long, onBack: () -> Unit) {
    val controller = remember(seasonId, epId) { AppGraph.courseStateHolder(seasonId, epId) }
    DisposableEffect(controller) {
        onDispose { controller.close() }
    }
    LaunchedEffect(controller) { controller.load() }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TeakActivityScaffold(
        settings = AppGraph.settings,
        onBack = onBack,
        options = ActivityPageOptions(title = "课程"),
    ) {
        CourseScreen(
            state = state,
            initialEpId = epId,
            onRetry = { scope.launch { controller.load() } },
            onOpenEpisode = { course, episode -> openCourseEpisode(context, course, episode) },
        )
    }
}

/** 课程课时按课程接口进视频页：详情、播放地址与评论（type=33）都由 pugv=true 决定。 */
private fun openCourseEpisode(context: Context, course: CourseDetail, episode: CourseEpisode) {
    val title = listOf(course.title, episode.title)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { episode.title }
    val snapshot = VideoItem(
        bvid = "",
        aid = episode.aid,
        title = title,
        cover = episode.cover.ifBlank { course.cover },
        ownerName = course.upName,
        ownerFace = course.upFace,
        ownerMid = course.upMid,
        play = 0L,
        danmaku = 0L,
        duration = episode.durationSec,
        pubdate = 0L,
        extras = VideoItemExtras(cid = episode.cid),
    )
    context.teakTapHaptic()
    context.startActivity(
        createRouteIntent(
            context,
            Route.Video(
                bvid = "",
                aid = episode.aid,
                snapshot = snapshot,
                epId = episode.epId,
                seasonId = course.seasonId,
                pugv = true,
            ),
        ),
    )
}