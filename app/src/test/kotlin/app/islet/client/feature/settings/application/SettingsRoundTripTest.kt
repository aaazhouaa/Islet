package app.islet.client.feature.settings.application
import app.islet.client.core.model.settings.allScrollTopPages
import app.islet.client.core.domain.SettingsRepository
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class SettingsRoundTripTest(private val case: SettingCase<*>) {
    @Test fun defaultAndNormalizedValueSurviveRecreation() = case.verify()
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> {
            val cases = listOf(
            SettingCase("dynamicColor", false, true, { it.dynamicColor }, { s, v -> s.dynamicColor = v }),
            SettingCase("previewNoticeAcked", false, true, { it.previewNoticeAcked }, { s, v -> s.previewNoticeAcked = v }),
            SettingCase("refractionEnabled", true, false, { it.refractionEnabled }, { s, v -> s.refractionEnabled = v }),
            SettingCase("smartRefresh", true, false, { it.smartRefresh }, { s, v -> s.smartRefresh = v }),
            SettingCase("tabClickRefresh", true, false, { it.tabClickRefresh }, { s, v -> s.tabClickRefresh = v }),
            SettingCase("bottomBarRaise", true, false, { it.bottomBarRaise }, { s, v -> s.bottomBarRaise = v }),
            SettingCase("animationsEnabled", true, false, { it.animationsEnabled }, { s, v -> s.animationsEnabled = v }),
            SettingCase("predictiveBackEnabled", false, true, { it.predictiveBackEnabled }, { s, v -> s.predictiveBackEnabled = v }),
            SettingCase("danmakuEnabled", true, false, { it.danmakuEnabled }, { s, v -> s.danmakuEnabled = v }),
            SettingCase("adaptiveBuffering", false, true, { it.adaptiveBuffering }, { s, v -> s.adaptiveBuffering = v }),
            SettingCase("qualityPreference", 0, 80, { it.qualityPreference }, { s, v -> s.qualityPreference = v }),
            SettingCase("wifiQualityPreference", 0, 80, { it.wifiQualityPreference }, { s, v -> s.wifiQualityPreference = v }),
            SettingCase("cellularQualityPreference", 64, 80, { it.cellularQualityPreference }, { s, v -> s.cellularQualityPreference = v }),
            SettingCase("lowPower", false, true, { it.lowPower }, { s, v -> s.lowPower = v }),
            SettingCase("darkMode", 0, 1, { it.darkMode }, { s, v -> s.darkMode = v }),
            SettingCase("colorStyle", 2, 0, { it.colorStyle }, { s, v -> s.colorStyle = v }),
            SettingCase("customColor", 0xFF0D9488.toInt(), 0xFF00AA55.toInt(), { it.customColor }, { s, v -> s.customColor = v }),
            SettingCase("interfaceStyle", 0, 2, { it.interfaceStyle }, { s, v -> s.interfaceStyle = v }),
            SettingCase("homeChannels", app.islet.client.core.domain.HomeChannelPolicy.defaults, setOf("recommend", "cinema"), { it.homeChannels }, { s, v -> s.homeChannels = v }),
            SettingCase("homeChannelOrder", app.islet.client.core.domain.HomeChannelPolicy.defaultOrder,
                app.islet.client.core.domain.HomeChannelPolicy.defaultOrder.reversed(),
                { it.homeChannelOrder }, { s, v -> s.homeChannelOrder = v }),
            SettingCase("dynamicFeedTabs", app.islet.client.core.domain.DynamicTabPolicy.defaults,
                setOf("all", "video"),
                { it.dynamicFeedTabs }, { s, v -> s.dynamicFeedTabs = v }),
            SettingCase("dynamicFeedTabOrder", app.islet.client.core.domain.DynamicTabPolicy.defaultOrder,
                app.islet.client.core.domain.DynamicTabPolicy.defaultOrder.reversed(),
                { it.dynamicFeedTabOrder }, { s, v -> s.dynamicFeedTabOrder = v }),
            SettingCase("dynamicUpdateReminder", true, false, { it.dynamicUpdateReminder }, { s, v -> s.dynamicUpdateReminder = v }),
            SettingCase("homeCardStyle", 0, 1, { it.homeCardStyle }, { s, v -> s.homeCardStyle = v }),
            SettingCase("shadowsEnabled", true, false, { it.shadowsEnabled }, { s, v -> s.shadowsEnabled = v }),
            SettingCase("scrollTopEnabled", true, false, { it.scrollTopEnabled }, { s, v -> s.scrollTopEnabled = v }),
            SettingCase("scrollTopSide", 1, 0, { it.scrollTopSide }, { s, v -> s.scrollTopSide = v }),
            SettingCase("scrollTopPages", allScrollTopPages, setOf("home"), { it.scrollTopPages }, { s, v -> s.scrollTopPages = v }),
            SettingCase("blurEnabled", false, true, { it.blurEnabled }, { s, v -> s.blurEnabled = v }),
            SettingCase("vibrationEnabled", false, true, { it.vibrationEnabled }, { s, v -> s.vibrationEnabled = v }),
            SettingCase("danmakuScale", 1f, 1.2f, { it.danmakuScale }, { s, v -> s.danmakuScale = v }),
            SettingCase("danmakuSpeed", 1f, 1.2f, { it.danmakuSpeed }, { s, v -> s.danmakuSpeed = v }),
            SettingCase("autoRotate", true, false, { it.autoRotate }, { s, v -> s.autoRotate = v }),
            SettingCase("videoImmersiveStatusBar", false, true, { it.videoImmersiveStatusBar }, { s, v -> s.videoImmersiveStatusBar = v }),
            SettingCase("commentFontScale", 1.1f, 1.2f, { it.commentFontScale }, { s, v -> s.commentFontScale = v }),
            SettingCase("notifAsked", false, true, { it.notifAsked }, { s, v -> s.notifAsked = v }),
            SettingCase("danmakuOn", true, false, { it.danmakuOn }, { s, v -> s.danmakuOn = v }),
            SettingCase("danmakuScaleInline", 1f, 1.2f, { it.danmakuScaleInline }, { s, v -> s.danmakuScaleInline = v }),
            SettingCase("liveDanmakuScaleInline", 1f, 1.2f, { it.liveDanmakuScaleInline }, { s, v -> s.liveDanmakuScaleInline = v }),
            SettingCase("liveDanmakuScaleFullscreen", 1f, 1.2f, { it.liveDanmakuScaleFullscreen }, { s, v -> s.liveDanmakuScaleFullscreen = v }),
            SettingCase("danmakuScaleFullscreen", 1f, 1.2f, { it.danmakuScaleFullscreen }, { s, v -> s.danmakuScaleFullscreen = v }),
            SettingCase("danmakuArea", 0.25f, 0.7f, { it.danmakuArea }, { s, v -> s.danmakuArea = v }),
            SettingCase("danmakuSpeedPref", 1f, 1.2f, { it.danmakuSpeedPref }, { s, v -> s.danmakuSpeedPref = v }),
            SettingCase("danmakuOpacity", 0.8f, 0.7f, { it.danmakuOpacity }, { s, v -> s.danmakuOpacity = v }),
            SettingCase("danmakuStroke", 1.5f, 2f, { it.danmakuStroke }, { s, v -> s.danmakuStroke = v }),
            SettingCase("danmakuLowRefresh", true, false, { it.danmakuLowRefresh }, { s, v -> s.danmakuLowRefresh = v }),
            SettingCase("danmakuPortraitGuard", false, true, { it.danmakuPortraitGuard }, { s, v -> s.danmakuPortraitGuard = v }),
            SettingCase("danmakuDedupe", true, false, { it.danmakuDedupe }, { s, v -> s.danmakuDedupe = v }),
            SettingCase("danmakuSubtitleGuard", true, false, { it.danmakuSubtitleGuard }, { s, v -> s.danmakuSubtitleGuard = v }),
            SettingCase("danmakuBlockScroll", false, true, { it.danmakuBlockScroll }, { s, v -> s.danmakuBlockScroll = v }),
            SettingCase("danmakuBlockFixed", false, true, { it.danmakuBlockFixed }, { s, v -> s.danmakuBlockFixed = v }),
            SettingCase("danmakuBlockColor", false, true, { it.danmakuBlockColor }, { s, v -> s.danmakuBlockColor = v }),
            SettingCase("danmakuBlockAdvanced", false, true, { it.danmakuBlockAdvanced }, { s, v -> s.danmakuBlockAdvanced = v }),
            SettingCase("danmakuBlockCount", false, true, { it.danmakuBlockCount }, { s, v -> s.danmakuBlockCount = v }),
            SettingCase("danmakuBlockPureNumber", true, false, { it.danmakuBlockPureNumber }, { s, v -> s.danmakuBlockPureNumber = v }),
            SettingCase("danmakuBlockPureSymbol", true, false, { it.danmakuBlockPureSymbol }, { s, v -> s.danmakuBlockPureSymbol = v }),
            SettingCase("danmakuBlockPureEmote", true, false, { it.danmakuBlockPureEmote }, { s, v -> s.danmakuBlockPureEmote = v }),
            SettingCase("danmakuKeywordFilter", true, false, { it.danmakuKeywordFilter }, { s, v -> s.danmakuKeywordFilter = v }),
            SettingCase("danmakuKeywords", emptySet<String>(), setOf("过滤词"), { it.danmakuKeywords }, { s, v -> s.danmakuKeywords = v }),
            SettingCase("backgroundPip", false, true, { it.backgroundPip }, { s, v -> s.backgroundPip = v }),
            SettingCase("continueAfterVideoExit", false, true, { it.continueAfterVideoExit }, { s, v -> s.continueAfterVideoExit = v }),
            SettingCase("backgroundPlay", true, false, { it.backgroundPlay }, { s, v -> s.backgroundPlay = v }),
            SettingCase("stopOnVideoPageExit", true, false, { it.stopOnVideoPageExit }, { s, v -> s.stopOnVideoPageExit = v }),
            SettingCase("showDiscAfterVideo", false, true, { it.showDiscAfterVideo }, { s, v -> s.showDiscAfterVideo = v }),
            SettingCase("exitVideoControl", 1, 0, { it.exitVideoControl }, { s, v -> s.exitVideoControl = v }),
            SettingCase("discBreathEnabled", false, true, { it.discBreathEnabled }, { s, v -> s.discBreathEnabled = v }),
            SettingCase("discBreathCoverColor", false, true, { it.discBreathCoverColor }, { s, v -> s.discBreathCoverColor = v }),
            SettingCase("autoPlay", true, false, { it.autoPlay }, { s, v -> s.autoPlay = v }),
            SettingCase("autoPlayNext", false, true, { it.autoPlayNext }, { s, v -> s.autoPlayNext = v }),
            SettingCase("loopMode", 0, 2, { it.loopMode }, { s, v -> s.loopMode = v }),
            SettingCase("dynamicAutoPlay", false, true, { it.dynamicAutoPlay }, { s, v -> s.dynamicAutoPlay = v }),
            SettingCase("dynamicAutoPlayMuted", true, false, { it.dynamicAutoPlayMuted }, { s, v -> s.dynamicAutoPlayMuted = v }),
            SettingCase("dynamicAutoPlayQuality", 64, 80, { it.dynamicAutoPlayQuality }, { s, v -> s.dynamicAutoPlayQuality = v }),
            SettingCase("homeLargeAutoPlay", false, true, { it.homeLargeAutoPlay }, { s, v -> s.homeLargeAutoPlay = v }),
            SettingCase("homeLargeAutoPlayMuted", true, false, { it.homeLargeAutoPlayMuted }, { s, v -> s.homeLargeAutoPlayMuted = v }),
            SettingCase("homeLargeAutoPlayQuality", 64, 80, { it.homeLargeAutoPlayQuality }, { s, v -> s.homeLargeAutoPlayQuality = v }),
            SettingCase("bluetoothLatencyEnabled", false, true, { it.bluetoothLatencyEnabled }, { s, v -> s.bluetoothLatencyEnabled = v }),
            SettingCase("recommendWeb", false, true, { it.recommendWeb }, { s, v -> s.recommendWeb = v }),
            SettingCase("showIpLocation", true, false, { it.showIpLocation }, { s, v -> s.showIpLocation = v }),
            SettingCase("showViewerCount", true, false, { it.showViewerCount }, { s, v -> s.showViewerCount = v }),
            SettingCase("showHotSearch", true, false, { it.showHotSearch }, { s, v -> s.showHotSearch = v }),
            SettingCase("showSearchHistory", true, false, { it.showSearchHistory }, { s, v -> s.showSearchHistory = v }),
            SettingCase("showSearchDiscovery", true, false, { it.showSearchDiscovery }, { s, v -> s.showSearchDiscovery = v }),
            SettingCase("blockChargeVideo", false, true, { it.blockChargeVideo }, { s, v -> s.blockChargeVideo = v }),
            SettingCase("autoCheckUpdate", true, false, { it.autoCheckUpdate }, { s, v -> s.autoCheckUpdate = v }),
            SettingCase("onboardingAcked", false, true, { it.onboardingAcked }, { s, v -> s.onboardingAcked = v }),
            SettingCase("termsAckedVersion", "", "saved-value", { it.termsAckedVersion }, { s, v -> s.termsAckedVersion = v }),
            SettingCase("lastSeenVersion", "", "saved-value", { it.lastSeenVersion }, { s, v -> s.lastSeenVersion = v }),
            SettingCase("splashWallpaper", "", "saved-value", { it.splashWallpaper }, { s, v -> s.splashWallpaper = v }),
            SettingCase("mineBanner", "", "saved-value", { it.mineBanner }, { s, v -> s.mineBanner = v }),
            SettingCase("loudnessEq", false, true, { it.loudnessEq }, { s, v -> s.loudnessEq = v }),
            SettingCase("resumePlayback", true, false, { it.resumePlayback }, { s, v -> s.resumePlayback = v }),
            SettingCase("gestureBrightnessVolume", true, false, { it.gestureBrightnessVolume }, { s, v -> s.gestureBrightnessVolume = v }),
            SettingCase("gestureCenterFullscreen", true, false, { it.gestureCenterFullscreen }, { s, v -> s.gestureCenterFullscreen = v }),
            SettingCase("gestureBoostSwipe", true, false, { it.gestureBoostSwipe }, { s, v -> s.gestureBoostSwipe = v }),
            SettingCase("defaultPlaybackSpeed", 1f, 1.5f, { it.defaultPlaybackSpeed }, { s, v -> s.defaultPlaybackSpeed = v }),
            SettingCase("boostDefaultSpeed", 3f, 4f, { it.boostDefaultSpeed }, { s, v -> s.boostDefaultSpeed = v }),
            SettingCase("showFullscreenTime", true, false, { it.showFullscreenTime }, { s, v -> s.showFullscreenTime = v }),
            SettingCase("showFullscreenRecommendations", true, false, { it.showFullscreenRecommendations }, { s, v -> s.showFullscreenRecommendations = v }),
            SettingCase("showFullscreenActions", false, true, { it.showFullscreenActions }, { s, v -> s.showFullscreenActions = v }),
            SettingCase("showFullscreenQuickActions", true, false, { it.showFullscreenQuickActions }, { s, v -> s.showFullscreenQuickActions = v }),
            SettingCase("showCommentCount", true, false, { it.showCommentCount }, { s, v -> s.showCommentCount = v }),
            SettingCase("progressBarMode", 3, 0, { it.progressBarMode }, { s, v -> s.progressBarMode = v }),
            SettingCase("sponsorSkipMode", 2, 0, { it.sponsorSkipMode }, { s, v -> s.sponsorSkipMode = v }),
            SettingCase("hotDanmakuEnabled", false, true, { it.hotDanmakuEnabled }, { s, v -> s.hotDanmakuEnabled = v }),
            SettingCase("videoInteraction", false, true, { it.videoInteraction }, { s, v -> s.videoInteraction = v }),
            SettingCase("bluetoothLatencyMs", 100, 0, { it.bluetoothLatencyMs }, { s, v -> s.bluetoothLatencyMs = v }),
            SettingCase("sentHistoryEntry", true, false, { it.sentHistoryEntry }, { s, v -> s.sentHistoryEntry = v }),
            SettingCase("commentWordSearch", true, false, { it.commentWordSearch }, { s, v -> s.commentWordSearch = v }),
            SettingCase("commentAiBlockEnabled", false, true, { it.commentAiBlockEnabled }, { s, v -> s.commentAiBlockEnabled = v }),
            SettingCase("commentAiBlockStrength", 2, 3, { it.commentAiBlockStrength }, { s, v -> s.commentAiBlockStrength = v }),
            SettingCase("commentAiBlockReplyMode", 0, 1, { it.commentAiBlockReplyMode }, { s, v -> s.commentAiBlockReplyMode = v }),
            SettingCase("fontScale", 1f, 1.2f, { it.fontScale }, { s, v -> s.fontScale = v }),
            SettingCase("decoderMode", 1, 0, { it.decoderMode }, { s, v -> s.decoderMode = v }),
            SettingCase("codecPreference", "auto", "avc", { it.codecPreference }, { s, v -> s.codecPreference = v }),
            SettingCase("cdnService", "backup", "auto", { it.cdnService }, { s, v -> s.cdnService = v }),
            )
            val setters = SettingsRepository::class.java.methods
                .filter { it.name.startsWith("set") && it.parameterCount == 1 }
                .map { it.name.removePrefix("set").replaceFirstChar { c -> c.lowercaseChar() } }.toSet()
            assertEquals("每个可写设置都必须有默认值和往返测试", setters, cases.map { it.toString() }.toSet())
            return cases.map { arrayOf<Any>(it) }
        }
    }
}

class SettingCase<T>(
    private val name: String, private val default: T, private val changed: T,
    private val read: (SettingsRepository) -> T, private val write: (SettingsRepository, T) -> Unit,
) {
    override fun toString() = name
    fun verify() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences()
            val first = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals("默认值：$name", default, read(first))
            write(first, changed)
            first.flush()
            val expected = read(first)
            assertNotEquals("写入必须生效：$name", default, expected)
            val restored = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals("往返：$name", expected, read(restored))
        } finally { scope.cancel() }
    }
}
