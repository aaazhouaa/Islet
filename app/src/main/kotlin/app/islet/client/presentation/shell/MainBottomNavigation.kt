package app.islet.client
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import com.aritxonly.teak.common.navigation.TeakFloatingTabItem
import com.aritxonly.teak.common.theme.TeakUiStyle
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.core.model.video.VideoItem

@Composable
internal fun androidx.compose.foundation.layout.BoxScope.MainBottomNavigation(
    settings: SettingsBindings, dark: Boolean, wideNavigation: Boolean,
    tabItems: List<TeakFloatingTabItem>, selectedKey: String,
    onBarItem: (TeakFloatingTabItem) -> Unit, onSearch: () -> Unit, onOpenVideo: (VideoItem) -> Unit,
) {
    val visual = rememberMainBottomNavigationVisual(settings, dark, wideNavigation, tabItems.size)
    MainBottomNavigationShade(settings, wideNavigation)
    if (wideNavigation) {
        if (TeakUiStyle.current.layout.edgeNavigation) {
            // 经典样式在宽屏上也保持贴边底栏，不用悬浮胶囊和单独搜索钮。
            ClassicTabBar(
                items = tabItems,
                selectedKey = selectedKey,
                onItemSelected = onBarItem,
                selectedContentColor = visual.barSelectedColor,
                showDivider = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )
        } else {
            MainWideNavigation(settings, tabItems, selectedKey, onBarItem, visual, onSearch, onOpenVideo)
        }
    } else if (TeakUiStyle.current.layout.edgeNavigation) {

        // 经典样式：底栏贴着屏幕底边，上方一条分割线，不做悬浮胶囊。
        ClassicTabBar(
            items = tabItems,
            selectedKey = selectedKey,
            onItemSelected = onBarItem,
            selectedContentColor = visual.barSelectedColor,
            showDivider = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )
    } else {
        MainFloatingNavigation(settings, tabItems, selectedKey, onBarItem, visual, onOpenVideo)
    }
    if (!visual.discWide && visual.discSlot > 0.01f) {
        MainNavigationDisc(settings, visual, onOpenVideo)
    }
}
