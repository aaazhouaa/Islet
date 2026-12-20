package app.islet.client
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.islet.client.core.model.video.VideoItem
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.ui.BackgroundPlayDisc
import com.aritxonly.teak.common.material.TeakGlassIconButton
import com.aritxonly.teak.common.navigation.TeakFloatingTabBar
import com.aritxonly.teak.common.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teak.common.navigation.TeakFloatingTabItem
import com.aritxonly.teak.common.navigation.TeakFloatingTabLayout
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Search

internal val MainWideNavigationEdgePadding = 20.dp

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainWideNavigation(
    settings: SettingsBindings, tabItems: List<TeakFloatingTabItem>, selectedKey: String,
    onBarItem: (TeakFloatingTabItem) -> Unit, visual: MainBottomNavigationVisual,
    onSearch: () -> Unit, onOpenVideo: (VideoItem) -> Unit,
) {
    // B 站布局：唱片直接占右下角搜索键的位置，底部不再有搜索键（搜索走顶部搜索框）。
    val discReplacesSearch = visual.discWide && settings.interfaceStyle == 0
    Row(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(MainWideNavigationEdgePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeakFloatingTabBar(
            items = tabItems,
            selectedKey = selectedKey,
            onItemSelected = onBarItem,
            layout = TeakFloatingTabLayout.Stacked,
            selectedContentColor = visual.barSelectedColor,
        )
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            // B 站布局宽屏不保留底部搜索键（搜索只走顶部搜索框），这个位置留给唱片；
            // 没有唱片播放时也保持空位，不再把搜索键塞回来。
            val searchAlpha = if (discReplacesSearch) 0f else 1f
            TeakGlassIconButton(
                onClick = onSearch,
                size = TeakFloatingTabBarDefaults.CurrentHeight,
                modifier = Modifier.graphicsLayer { alpha = searchAlpha },
            ) {
                androidx.compose.material3.Icon(MiuixIcons.Search, contentDescription = "搜索",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(TeakFloatingTabBarDefaults.DetachedIconSize))
            }
            if (visual.discWide) {
                BackgroundPlayDisc(
                    settings = settings, dependencies = AppGraph.discDependencies,
                    modifier = Modifier.graphicsLayer {
                        alpha = visual.discSlot
                        translationX = (1f - visual.discSlot) * 70.dp.toPx()
                    },
                    size = TeakFloatingTabBarDefaults.Height,
                ) { onOpenVideo(it) }
            }
        }
    }
}
