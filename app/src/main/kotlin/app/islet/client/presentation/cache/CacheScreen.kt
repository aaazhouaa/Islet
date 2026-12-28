package app.islet.client.ui
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aritxonly.teak.common.settings.TeakSettingsCard
import com.aritxonly.teak.common.settings.TeakSettingsPage
import com.aritxonly.teak.common.motion.TeakParticleBurstLayer
import com.aritxonly.teak.common.motion.TeakParticleRemovalSync
import com.aritxonly.teak.common.motion.rememberTeakParticleBurstState
import com.aritxonly.teak.common.motion.teakParticleAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme

import app.islet.client.core.application.DownloadQueueStateHolder
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch

@Composable
internal fun CacheScreen(queue: DownloadQueueStateHolder, onOpen: (app.islet.client.core.model.video.VideoItem) -> Unit) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    val entries by queue.state.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    if (entries.isEmpty()) {
        CacheEmptyState()
        return
    }

    val particle = com.aritxonly.teak.common.motion.rememberTeakParticleBurstState()
    // 只对「删掉了一项」炸：首次加载/整批刷新时只重置基线。
    com.aritxonly.teak.common.motion.TeakParticleRemovalSync(
        state = particle,
        generation = null,
        keys = entries.map { it.id },
    )
    Box(modifier = Modifier.fillMaxSize()) {
    TeakSettingsPage(
        title = "离线缓存",
        subtitle = "共 ${entries.size} 个 · ${formatCacheSize(entries.sumOf { it.totalBytes })}",
    ) {
        items(entries, key = { it.id }) { entry ->
            val oneTake = rememberOneTakeAnchor()
            val cacheRadiusPx = with(LocalDensity.current) { 16.dp.toPx() }
            // 封面/播放地址要查文件是否存在；算一次记住，滚动时不再逐个查磁盘。
            val coverUri = androidx.compose.runtime.remember(entry.id, entry.coverPath) { queue.cover(entry) }
            val playable = androidx.compose.runtime.remember(entry.id, entry.videoPath, entry.audioPath) {
                queue.video(entry)
            }
            TeakSettingsCard(
                modifier = Modifier.padding(bottom = 10.dp).then(oneTake.modifier)
                    .teakParticleAnchor(particle, entry.id, colors.surfaceContainerHigh),
            ) {
                CacheRow(
                    entry = entry,
                    cover = coverUri,
                    onOpen = {
                        oneTake.open(
                            context = context,
                            radiusPx = cacheRadiusPx,
                        ) { onOpen(playable) }
                    },
                    onDelete = {
                        // 先声明是手动删除，列表随后自动扣掉这一项时才炸粒子。
                        particle.expectRemoval(listOf(entry.id))
                        // 删除会在后台递归删文件；界面这边先给提示，列表随后自动更新。
                        scope.launch { queue.delete(entry.id) }
                        context.showToast("已删除缓存")
                    },
                )
            }
        }
    }
    com.aritxonly.teak.common.motion.TeakParticleBurstLayer(particle)
    }
}

@Composable
private fun CacheEmptyState() {
    val colors = MiuixTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
        // 标题照常渲染，但空提示覆盖整屏居中，不受大标题占位影响。
        TeakSettingsPage(title = "离线缓存", subtitle = null) {}
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "还没有缓存的视频",
                color = colors.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
            )
            Text(
                text = "在播放器「更多」中选择「缓存」即可下载",
                modifier = Modifier.padding(top = 6.dp),
                color = colors.onBackgroundVariant,
                fontSize = 12.sp,
            )
        }
    }
}
