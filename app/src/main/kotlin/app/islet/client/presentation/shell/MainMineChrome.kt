package app.islet.client
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.DisposableEffect
import app.islet.client.ui.findHostActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import app.islet.client.ui.MineTopAppBar
import com.aritxonly.teak.common.chrome.LocalTopBarScrollProgress
import com.aritxonly.teak.common.chrome.ProgressiveTopBarMaterial

/** 渐进模糊和按钮都位于采样树外；宽屏顶栏仅保留模糊，设置入口属于不采样的资料栏。 */
@Composable
internal fun BoxScope.MainMineChrome(shell: MainShellState, pageFloat: () -> Float) {
    val widthDp = LocalWindowInfo.current.containerSize.width / LocalDensity.current.density
    val visible by remember(pageFloat) {
        androidx.compose.runtime.derivedStateOf { pageFloat() > 1.01f }
    }
    if (!visible) return
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findHostActivity()?.window
        val previous = window?.isStatusBarContrastEnforced
        // 主窗口已由 enableEdgeToEdge 铺满；只在我的页去掉系统额外蒙层。
        window?.isStatusBarContrastEnforced = false
        onDispose { if (previous != null) window?.isStatusBarContrastEnforced = previous }
    }
    CompositionLocalProvider(LocalTopBarScrollProgress provides shell.chrome.mine.materialProgress) {
        // 换页淡出时半透明层要撑到材质高度，否则底部那段模糊会被裁成一条硬边。
        val density = LocalDensity.current
        var materialHeightPx by remember { mutableIntStateOf(0) }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (materialHeightPx > 0) {
                        Modifier.height(with(density) { materialHeightPx.toDp() })
                    } else {
                        Modifier
                    },
                )
                .graphicsLayer {
                    val page = pageFloat()
                    translationX = (2f - page) * size.width
                    alpha = (page - 1f).coerceIn(0f, 1f)
                },
        ) {
            ProgressiveTopBarMaterial(
                onMaterialHeightPx = { px -> if (px != materialHeightPx) materialHeightPx = px },
                modifier = Modifier.fillMaxWidth(),
            ) {
                MineTopAppBar(showSettings = widthDp < 600f) { navigateToSettings(context) }
            }
        }
    }
}
