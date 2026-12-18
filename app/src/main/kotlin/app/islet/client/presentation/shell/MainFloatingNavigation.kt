package app.islet.client
import com.aritxonly.teak.common.chrome.TeakChromeDefaults
import com.aritxonly.teak.common.chrome.isWideFoldTopBar

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.navigation.TeakFloatingTabBar
import com.aritxonly.teak.common.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teak.common.navigation.TeakFloatingTabItem
import com.aritxonly.teak.common.navigation.TeakFloatingTabLayout
import app.islet.client.feature.settings.presentation.SettingsBindings

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainFloatingNavigation(
    settings: SettingsBindings, tabItems: List<TeakFloatingTabItem>, selectedKey: String,
    onBarItem: (TeakFloatingTabItem) -> Unit, visual: MainBottomNavigationVisual,
    onOpenVideo: (app.islet.client.core.model.video.VideoItem) -> Unit,
) {

    val wideFold = isWideFoldTopBar()
    val bottomSpacing = if (wideFold) 0.dp else 4.dp
    val maximumDockWidth = minOf(
        TeakFloatingTabBarDefaults.MaximumWidth,
        TeakFloatingTabBarDefaults.MaximumItemWidth * tabItems.size,
    ) + TeakFloatingTabBarDefaults.DockHorizontalPadding * 2
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .graphicsLayer {
                translationX = -visual.discSlot * visual.discShift.toPx()
            }
            .navigationBarsPadding()
            .padding(
                start = if (wideFold) 12.dp else 16.dp,
                top = 12.dp,
                end = if (wideFold) 12.dp else 16.dp,
                bottom = if (settings.bottomBarRaise) {
                    bottomSpacing + TeakChromeDefaults.RaisedBottomBarExtra
                } else {
                    bottomSpacing
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.wrapContentWidth().widthIn(max = maximumDockWidth).fillMaxWidth()
                .padding(horizontal = TeakFloatingTabBarDefaults.DockHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TeakFloatingTabBar(
                items = tabItems,
                selectedKey = selectedKey,
                onItemSelected = onBarItem,
                modifier = Modifier.weight(1f, fill = false),
                layout = TeakFloatingTabLayout.Stacked,
                selectedContentColor = visual.barSelectedColor,
            )
        }
    }
}
