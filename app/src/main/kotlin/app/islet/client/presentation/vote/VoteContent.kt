package app.islet.client.presentation.vote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.AppGraph
import app.islet.client.feature.vote.application.VoteUiState
import app.islet.client.navigateToLogin
import app.islet.client.ui.ActivityPageOptions
import app.islet.client.ui.TeakActivityScaffold
import app.islet.client.ui.TeakLoading
import app.islet.client.ui.rememberImageRequest
import app.islet.client.ui.rememberStatusBarTop
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun VoteContent(voteId: Long, onBack: () -> Unit) {
    val controller = remember(voteId) { AppGraph.voteStateHolder(voteId) }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(controller) { controller.load() }
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TeakActivityScaffold(
        settings = AppGraph.settings,
        onBack = onBack,
        options = ActivityPageOptions(title = "投票"),
    ) {
        VoteScreen(
            state = state,
            loggedIn = AppGraph.session.value != null,
            onRetry = { scope.launch { controller.load() } },
            onToggle = controller::toggle,
            onSubmit = { scope.launch { controller.submit() } },
            onLogin = { navigateToLogin(context) },
        )
    }
}

@Composable
private fun VoteScreen(
    state: VoteUiState,
    loggedIn: Boolean,
    onRetry: () -> Unit,
    onToggle: (Int) -> Unit,
    onSubmit: () -> Unit,
    onLogin: () -> Unit,
) {
    val statusTop = rememberStatusBarTop()
    val info = state.info
    if (info == null) {
        VoteStatus(state.loading, state.error, onRetry, statusTop)
        return
    }
    val colors = MiuixTheme.colorScheme
    val now = System.currentTimeMillis() / 1000L
    val expired = info.endTime > 0L && now >= info.endTime
    val voted = info.myVotes.isNotEmpty()
    val canVote = loggedIn && !voted && !expired
    val total = info.joinNum.coerceAtLeast(info.options.sumOf { it.count })
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = statusTop + 64.dp, bottom = 32.dp),
    ) {
        Text(
            text = info.title,
            fontSize = 19.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
        )
        if (info.desc.isNotBlank() && info.desc != info.title) {
            Text(
                text = info.desc,
                modifier = Modifier.padding(top = 6.dp),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onBackgroundVariant,
            )
        }
        Text(
            text = buildString {
                append("共 ${info.joinNum} 人参与")
                formatVoteEnd(info.endTime)?.let { append(" · 截止 $it") }
            },
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            fontSize = 11.sp,
            color = colors.onBackgroundVariant,
        )
        info.options.forEach { option ->
            val selected = option.optIdx in state.selected
            val mine = option.optIdx in info.myVotes
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceContainer)
                    .then(if (canVote) Modifier.clickable { onToggle(option.optIdx) } else Modifier)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (selected || mine) colors.primary else colors.onBackgroundVariant.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected || mine) {
                            Text("✓", fontSize = 11.sp, color = colors.onPrimary)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = option.desc,
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = colors.onBackground,
                    )
                }
                if (option.image.isNotBlank()) {
                    AsyncImage(
                        model = rememberImageRequest(option.image),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
                if (!canVote) {
                    val count = option.count
                    val fraction = if (total > 0L) (count.toFloat() / total).coerceIn(0f, 1f) else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.onBackgroundVariant.copy(alpha = 0.15f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .background(colors.primary),
                        )
                    }
                    Text(
                        text = "$count 票 · ${(fraction * 100).toInt()}%",
                        modifier = Modifier.padding(top = 4.dp),
                        fontSize = 11.sp,
                        color = colors.onBackgroundVariant,
                    )
                }
            }
        }
        if (state.actionError != null) {
            Text(
                text = state.actionError,
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (!loggedIn) {
            VoteActionButton("登录后参与投票", enabled = true, onClick = onLogin)
        } else if (canVote) {
            VoteActionButton(
                if (state.submitting) "提交中…" else "投票",
                enabled = state.selected.isNotEmpty() && !state.submitting,
                onClick = onSubmit,
            )
        } else {
            Text(
                text = if (voted) "你已参与投票" else "投票已结束",
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                fontSize = 12.sp,
                color = colors.onBackgroundVariant,
            )
        }
    }
}

@Composable
private fun VoteActionButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) colors.primary else colors.surfaceContainer)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.onPrimary else colors.onBackgroundVariant,
        )
    }
}

@Composable
private fun VoteStatus(loading: Boolean, error: String?, onRetry: () -> Unit, statusTop: androidx.compose.ui.unit.Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = statusTop + 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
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

private fun formatVoteEnd(seconds: Long): String? {
    if (seconds <= 0L) return null
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(seconds * 1000L))
    }.getOrNull()
}