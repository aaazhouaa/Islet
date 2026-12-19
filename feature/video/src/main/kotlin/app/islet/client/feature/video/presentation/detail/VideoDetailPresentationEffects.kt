package app.islet.client.feature.video.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

@Composable
fun BindVideoFullscreenState(
    ui: VideoDetailUiStateHolder,
    publish: (Boolean) -> Unit,
    autoRotate: Boolean,
    pictureInPicture: Boolean = false,
    /** 从画中画展开时 Activity 交回的原状态；nonce 变化代表一次新请求。 */
    restore: app.islet.client.core.application.FullscreenRestore? = null,
    /** 已经执行过的恢复请求编号。小窗期间页面子树会被卸载，消费记录不能放在 remember 里。 */
    consumedRestoreNonce: Int = restore?.nonce ?: 0,
    onRestoreConsumed: (Int) -> Unit = {},
    /** 当前播放的是竖屏视频：横着拿手机不再把它带进全屏。 */
    portraitVideo: Boolean = false,
) {
    var fullscreen by ui.fullscreen
    var coinSheet by ui.coinSheet
    var favSheet by ui.favSheet
    // 独占全屏状态共享给 Activity；横屏分栏保留 tab / 回复栏。
    LaunchedEffect(fullscreen) { publish(fullscreen) }
    // 独占全屏时收回投币 / 收藏弹层。
    LaunchedEffect(fullscreen) {
        if (fullscreen) {
            coinSheet = false
            favSheet = false
        }
    }
    // 横屏页面布局和播放器独占全屏分别管理。画中画小窗不触发转屏全屏。
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // 横屏宽度会把直板机也判成分栏；用不随旋转交换的最小宽度区分紧凑设备。
    val smallestWidthDp = configuration.smallestScreenWidthDp
    val restoreNonce = restore?.nonce ?: 0
    // 恢复出来的全屏态要站住到姿态真的翻转：展开时窗口还是进小窗时那个姿态，
    // 按它重算得到的 false（竖屏视频全屏的配置也是竖屏）会把刚恢复的全屏又压回半屏。
    // 首次组合就是全屏（全屏推荐跳转进来）时，同样算一次「恢复」：
    // 此时窗口还停留在上一页的姿态，直接按配置重算会把它压回半屏。
    var restoredFullscreen by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Boolean?>(ui.fullscreen.value.takeIf { it })
    }
    var restoredLandscape by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(landscape)
    }
    LaunchedEffect(landscape, smallestWidthDp, pictureInPicture, restoreNonce, portraitVideo) {
        // 展开小窗：直接恢复进入前的半屏/全屏，不能按退出后的配置重算。
        if (restore != null && restore.nonce > consumedRestoreNonce) {
            onRestoreConsumed(restore.nonce)
            restoredFullscreen = restore.fullscreen
            restoredLandscape = landscape
            fullscreen = restore.fullscreen
            return@LaunchedEffect
        }
        val target = app.islet.client.core.domain.fullscreenAfterVideoRotation(
            landscape, smallestWidthDp, autoRotate, pictureInPicture, portraitVideo,
        )
        // 姿态没变就保留恢复结果（含全屏），变了才按新姿态重算。
        val restored = restoredFullscreen
        if (restored != null && landscape == restoredLandscape) {
            if (target == true) fullscreen = true
            return@LaunchedEffect
        }
        restoredFullscreen = null
        target?.let { fullscreen = it }
    }
}

@Composable
fun ReconcileVideoPager(pager: androidx.compose.foundation.pager.PagerState) {
    // 兜底：极少数情况下 pager 停在上一次拖动的中间位置，
    // 松手后强制吸附到最近的一页，避免停在 0.3 / 0.7 这种位置。
    LaunchedEffect(pager) {
        snapshotFlow {
            pager.isScrollInProgress to pager.currentPageOffsetFraction
        }.collect { (scrolling, offset) ->
            if (!scrolling && kotlin.math.abs(offset) > 0.02f) {
                val target = (pager.currentPage + offset)
                    .roundToInt()
                    .coerceIn(0, pager.pageCount - 1)
                runCatching { pager.animateScrollToPage(target) }
            }
        }
    }

}
