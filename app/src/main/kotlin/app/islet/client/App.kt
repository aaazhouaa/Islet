package app.islet.client
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import com.aritxonly.teak.common.theme.TeakUiStyle
import com.aritxonly.teak.common.theme.TeakTheme
import app.islet.client.data.SettingsStore

@Composable
fun IsletApp(settings: SettingsStore, overlay: @Composable () -> Unit = {}) {
    app.islet.client.ui.PageChromeScope {
        val theme = rememberMainShellTheme(settings)
        val shell = rememberMainShellState()
        SideEffect { TeakUiStyle.style = settings.interfaceStyle }
        TeakTheme(
            dark = theme.dark,
            lightColors = theme.light,
            darkColors = theme.darkColors,
            materialColors = theme.materialColors,
            fontScale = settings.fontScale,
            hapticsEnabled = settings.vibrationEnabled,
        ) {
            CompositionLocalProvider(
                app.islet.client.feature.settings.presentation.LocalSettingsBindings provides settings,
                app.islet.client.ui.LocalRichTextDependencies provides AppGraph.richTextDependencies) {
                MainShellEffects(shell)
                MainScaffold(settings, shell, theme.dark, theme.materialColors.background)
                // 全局形变菜单宿主：和 MainScaffold 平级，不被主壳内容层包含。
                overlay()
            }
        }
    }
}
