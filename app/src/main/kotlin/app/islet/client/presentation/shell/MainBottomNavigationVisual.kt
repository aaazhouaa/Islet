package app.islet.client
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teak.common.theme.TeakUiStyle
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.ui.rememberSpringFloat
import app.islet.client.ui.BackgroundPlayback
import app.islet.client.ui.rememberDiscPlacement
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class MainBottomNavigationVisual(
    val barSelectedColor: Color,
    val discSlot: Float, val discShift: androidx.compose.ui.unit.Dp,
    val discEndPadding: androidx.compose.ui.unit.Dp, val discBottomOffset: androidx.compose.ui.unit.Dp,
    /** 宽屏下唱片画在右下角搜索键的位置（B 站布局）。 */
    val discWide: Boolean,
)

@Composable
internal fun rememberMainBottomNavigationVisual(
    settings: SettingsBindings, dark: Boolean, wideNavigation: Boolean, itemCount: Int,
): MainBottomNavigationVisual {
    // 品牌色分支走色板 primary：浅色下与 BrandPink 等价，深色下自动应用 80% 不透明度。
    val barSelectedColor = if (settings.colorStyle == 1) {
        // 深色下跟随主题的亮色文字槽位（已统一降到 80%），纯白在 OLED 上过亮。
        if (dark) MiuixTheme.colorScheme.onSurfaceContainer else Color(0xFF1B1C1F)
    } else {
        MiuixTheme.colorScheme.primary
    }

    // 搜索页不能出现唱片。
    // 宽屏：B 站布局（0）唱片占右下角搜索键的位置；
    // 经典布局宽屏走贴边底栏，不参与这套。
    val discWide = wideNavigation && !TeakUiStyle.current.layout.edgeNavigation &&
        settings.interfaceStyle == 0
    val discVisible = settings.showDiscAfterVideo && BackgroundPlayback.active &&
        (!wideNavigation || discWide)
    val discSlot = rememberSpringFloat(
        target = if (discVisible) 1f else 0f,
        stiffness = 300f,
        damping = 26f,
    )
    // 底部唱片出现时，底栏本身的高度和宽度完全不动，只是给唱片腾地方。
    //
    // 浮动胶囊样式：底栏不是满屏宽（三个 Tab 每个最多 78dp，共 234dp）。
    // 有唱片时，底栏 + 8dp 缝隙 + 唱片作为“一组”整体居中，
    // 底栏离屏幕左边的距离 = 唱片离屏幕右边的距离，所以整条栏左移半个唱片位。
    // 经典样式：底栏是整条贴边，平移会把最左的 Tab 推出屏幕、右侧露底，
    // 因此整条栏一像素都不挪；唱片改由 DiscPlacement 抬到栏上方（bottomOffset 为负）。
    val windowWidthDp = LocalConfiguration.current.screenWidthDp.dp
    val tabBarWidth = minOf(
        TeakFloatingTabBarDefaults.MaximumWidth,
        TeakFloatingTabBarDefaults.MaximumItemWidth * itemCount,
        (windowWidthDp - 32.dp).coerceAtLeast(0.dp),
    )
    val discWidth = TeakFloatingTabBarDefaults.Height
    val discPlacement = rememberDiscPlacement(settings, itemCount)
    val discGap = 8.dp
    // 整组居中后的左留白。
    val groupLeft = ((windowWidthDp - tabBarWidth - discGap - discWidth) / 2)
        .coerceAtLeast(0.dp)
    val edgeNavigation = TeakUiStyle.current.layout.edgeNavigation
    val discShift = when {
        edgeNavigation -> 0.dp
        // 底栏从“自己居中”变成“跟着唱片一起居中”，只往左让半个唱片位。
        else -> (windowWidthDp - tabBarWidth) / 2 - groupLeft
    }
    // 所有页面的唱片位置统一由 rememberDiscPlacement 计算，保证和首页一致。
    val discEndPadding = if (wideNavigation) 16.dp else discPlacement.endPadding
    val discBottomOffset = discPlacement.bottomOffset

    return MainBottomNavigationVisual(
        barSelectedColor, discSlot, discShift, discEndPadding, discBottomOffset,
        discWide = discWide,
    )
}
