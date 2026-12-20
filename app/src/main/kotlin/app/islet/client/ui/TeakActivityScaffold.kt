package app.islet.client.ui
import app.islet.client.navigateToVideo
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.islet.client.appMaterialColors
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.hyperDarkColors
import app.islet.client.hyperLightColors
import com.aritxonly.teak.common.chrome.TeakPageChrome
import com.aritxonly.teak.common.chrome.TeakPageScaffold
import com.aritxonly.teak.common.chrome.TeakPageScrollState
import com.aritxonly.teak.common.navigation.TeakFloatingTabBarDefaults
import com.aritxonly.teak.common.theme.TeakTheme

/**
 * 独立 Activity 的统一外壳：主题 + 玻璃页面 chrome（顶栏 / 返回键 / backdrop）。
 *
 * 页面 chrome 本体已抽到 `TeakUI` 的 [TeakPageScaffold]，
 * 这里只负责把 App 的主题、色板和字号注入进去。
 *
 * [backRevealed] 传 null 表示跟随页面滚动；视频页传 false（纯箭头）。
 */
@Composable
internal fun TeakActivityScaffold(
    settings: SettingsBindings, onBack: () -> Unit,
    options: ActivityPageOptions = ActivityPageOptions(),
    disc: ActivityDiscOptions = ActivityDiscOptions(),
    slots: ActivityPageSlots = ActivityPageSlots(), pageState: TeakPageScrollState? = null,
    content: @Composable () -> Unit,
) {
    val backRevealed = options.backRevealed
    val showBackButton = options.showBackButton
    val title = options.title
    val limitContentWidth = options.limitContentWidth
    val showTopBar = options.showTopBar
    val showScrollTop = options.showScrollTop
    val titleAlwaysVisible = options.titleAlwaysVisible
    val barBlurFraction = options.barBlurFraction
    val topBarGlyphColor = options.topBarGlyphColor
    val contentUnderlayProgress = options.underlay.progress
    val contentUnderlayAlpha = options.underlay.alpha
    val contentUnderlayBlur = options.underlay.blur
    val topBarAlpha = options.underlay.topBarAlpha
    val searchTitle = options.underlay.searchTitle
    val showBackgroundDisc = disc.showBackgroundDisc
    val discLift = disc.discLift
    val discEndPadding = disc.discEndPadding
    val topBarLeading = slots.topBarLeading
    val topBarCenter = slots.topBarCenter
    val topBarActions = slots.topBarActions
    val overlay = slots.overlay
    val topOverlay = slots.topOverlay
    val menuOverlay = slots.menuOverlay
    PageChromeScope {
    TeakBareTheme(settings) { _, materialColors ->
        TeakPageScaffold(
            title = title,
            limitContentWidth = limitContentWidth,
            showTopBar = showTopBar,
            onBack = onBack,
            backRevealed = backRevealed,
            showBackButton = showBackButton,
            pageState = pageState ?: com.aritxonly.teak.common.chrome.rememberTeakPageScrollState(),
            backgroundColor = materialColors.background,
            contentModifier = Modifier
                .background(materialColors.background)
                .smartRefresh(settings.smartRefresh),
            topBarLeading = topBarLeading,
            topBarCenter = topBarCenter,
            topBarActions = topBarActions,
            barBlurFraction = barBlurFraction,
            topBarMaterialProgress = options.topBarMaterialProgress,
            topBarGlyphColor = topBarGlyphColor,
            overlay = {
                if (showScrollTop) ScrollTopButton(settings)
                overlay()
                BackgroundDiscOverlay(settings, showBackgroundDisc, discLift, discEndPadding, showScrollTop)
            },
            menuOverlay = {
                menuOverlay()
                // 全局形变菜单宿主放在页面骨架里：能拿到当前页 Backdrop（玻璃材质），
                // 又在录制层之外，不会让页面采样到自己。
                com.aritxonly.teak.common.navigation.LocalTeakMorphMenu.current?.let {
                    com.aritxonly.teak.common.navigation.TeakMorphMenuOverlay(it)
                }
            },
            topOverlay = topOverlay,
            underlayProgress = contentUnderlayProgress,
            underlayAlpha = contentUnderlayAlpha,
            underlayBlurProgress = contentUnderlayBlur,
            topBarAlpha = topBarAlpha,
            searchTitle = searchTitle,
            searchTitleProgress = options.underlay.searchTitleProgress,
            titleAlwaysVisible = titleAlwaysVisible,
            content = content,
        )
    }
    }
}

/**
 * 后台播放时，除了播放器页，其他任意页面也保留一张唱片。
 * 位置和首页完全同一份计算；页面有底部控件需要抬升时同理。
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.BackgroundDiscOverlay(
    settings: SettingsBindings,
    showBackgroundDisc: Boolean,
    discLift: androidx.compose.ui.unit.Dp,
    discEndPadding: androidx.compose.ui.unit.Dp?,
    showScrollTop: Boolean,
) {
    if (com.aritxonly.teak.common.chrome.isWideFoldTopBar() || !showBackgroundDisc ||
        !settings.showDiscAfterVideo || !BackgroundPlayback.active
    ) return
    val context = LocalContext.current
    val discPlacement = rememberDiscPlacement(settings)
    val endPadding = discEndPadding ?: discPlacement.endPadding
    // 页面上有底部控件、唱片必须抬升时，若「回到顶部」也占了右侧，就把唱片镜像到左侧。
    val mirrorToStart = discLift > 0.dp && showScrollTop &&
        settings.scrollTopEnabled && settings.scrollTopSide == 1
    BackgroundPlayDisc(
        settings = settings, dependencies = app.islet.client.AppGraph.discDependencies,
        modifier = Modifier
            .align(if (mirrorToStart) Alignment.BottomStart else Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(start = if (mirrorToStart) endPadding else 0.dp,
                end = if (mirrorToStart) 0.dp else endPadding)
            .graphicsLayer {
                // 外壳自带 8dp 透明留白，下移后视觉底边和首页一致。
                translationY = discPlacement.bottomOffset.toPx() - discLift.toPx()
            },
        size = discPlacement.size,
    ) { video ->
        navigateToVideo(context, video)
    }
}

/**
 * 只注入主题、不套页面 chrome 的外壳。
 * 开始页 / 引导页要整屏铺自己的背景和顶栏，用这个。
 */
@Composable
fun TeakBareTheme(
    settings: SettingsBindings,
    content: @Composable (dark: Boolean, materialColors: androidx.compose.material3.ColorScheme) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.darkMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    val lightColors = remember(settings.colorStyle, settings.customColor) { hyperLightColors() }
    val darkColors = remember(settings.colorStyle, settings.customColor) { hyperDarkColors() }
    val materialColors = appMaterialColors(dark)
    androidx.compose.runtime.SideEffect {
        com.aritxonly.teak.common.theme.TeakUiStyle.style = settings.interfaceStyle
    }
    TeakTheme(
        dark = dark,
        lightColors = lightColors,
        darkColors = darkColors,
        materialColors = materialColors,
        blurEnabled = settings.blurEnabled,
        refractionEnabled = settings.refractionEnabled,
        fontScale = settings.fontScale,
        hapticsEnabled = settings.vibrationEnabled,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            app.islet.client.feature.settings.presentation.LocalSettingsBindings provides settings,
            LocalRichTextDependencies provides app.islet.client.AppGraph.richTextDependencies,
        ) { content(dark, materialColors) }
    }
}
