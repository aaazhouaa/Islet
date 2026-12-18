package app.islet.client.ui
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.feature.settings.application.CdnSettingsStateHolder
import app.islet.client.feature.settings.application.CdnSettingsUiState

internal enum class SettingsDestination { Update, Discussion, QqGroup, Changelog, Help, Credits, UpstreamProject, Project, Logs, LivePreview }
internal class SettingsNavigation(
    val onBack: () -> Unit, val onLogout: () -> Unit,
    val onAbout: (SettingsDestination) -> Unit, val onDeveloper: (String) -> Unit, val onNotify: (String) -> Unit,
)
internal class SettingsDependencies(val createCdn: () -> CdnSettingsStateHolder,
    val mineLayout: app.islet.client.core.application.MineLayoutStateHolder,
    val recommendation: app.islet.client.core.application.RecommendationOptimizer)
internal class SettingsPageRuntime(
    val settings: SettingsBindings, val cdn: CdnSettingsStateHolder, val cdnState: CdnSettingsUiState,
    val navigation: SettingsNavigation, val scope: kotlinx.coroutines.CoroutineScope, val onPickWallpaper: () -> Unit,
    val mineLayout: app.islet.client.core.application.MineLayoutStateHolder,
    val extensions: Map<String, @androidx.compose.runtime.Composable (app.islet.client.core.model.settings.Setting) -> Unit> = emptyMap(),
)
