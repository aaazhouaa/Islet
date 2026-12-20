package app.islet.client.feature.settings.application
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class SettingsMigrationTest {
    @Test fun legacyMigrationsRunOnceAndRetainSubsequentUserChoices() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences(linkedMapOf("quality" to 80, "decoder_mode" to 6, "dynamic_auto_play" to false))
            val first = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(0, first.qualityPreference)
            assertEquals(3, first.decoderMode)
            assertFalse(first.dynamicAutoPlay)
            first.qualityPreference = 120
            first.decoderMode = 1
            first.recommendWeb = true
            first.cdnService = "ali"
            val restored = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(120, restored.qualityPreference)
            assertEquals(1, restored.decoderMode)
            assertTrue(restored.recommendWeb)
            assertEquals("ali", restored.cdnService)
        } finally { scope.cancel() }
    }
    @Test fun freshInstallDefaultsCellularQualityTo720p() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences()
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            // 无线仍走自动；移动网络默认 720P(64)。
            assertEquals(0, state.wifiQualityPreference)
            assertEquals(64, state.cellularQualityPreference)
        } finally { scope.cancel() }
    }
    @Test fun legacyLowQualityAndFloatClampsArePreserved() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences(linkedMapOf("quality" to 32))
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(64, state.qualityPreference)
            // 拆分迁移继承已经归一化过的旧档位，两档都不能回退到「自动」。
            assertEquals(64, state.wifiQualityPreference)
            assertEquals(64, state.cellularQualityPreference)
            state.danmakuScaleInline = 10f
            state.danmakuArea = -1f
            state.defaultPlaybackSpeed = 9f
            assertEquals(2f, state.danmakuScaleInline)
            assertEquals(0.15f, state.danmakuArea)
            assertEquals(3f, state.defaultPlaybackSpeed)
            state.flush()
            val restored = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(2f, restored.danmakuScaleInline)
        } finally { scope.cancel() }
    }
    @Test fun sliderChangesMergeIntoOnePersistenceOperation() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences()
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            val before = prefs.applies
            state.danmakuScaleInline = 1.1f
            state.danmakuScaleFullscreen = 1.5f
            state.danmakuScaleInline = 1.7f
            assertEquals(before, prefs.applies)
            state.flush()
            assertEquals(before + 1, prefs.applies)
            assertEquals(1.7f, prefs.values["dm_scale_inline"])
            assertEquals(1.5f, prefs.values["dm_scale_fullscreen"])
        } finally { scope.cancel() }
    }
    @Test fun historyRetainsOrderDeduplicatesLimitsAndReadsLegacySet() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences(linkedMapOf("search_history" to linkedSetOf("old", "second")))
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(listOf("old", "second"), state.searchHistory)
            state.addSearchHistory("new")
            state.addSearchHistory("old")
            assertEquals(listOf("old", "new", "second"), state.searchHistory)
            repeat(20) { state.addSearchHistory("item$it") }
            assertEquals(12, state.searchHistory.size)
            assertEquals("item19", state.searchHistory.first())
            state.clearSearchHistory()
            assertTrue(state.searchHistory.isEmpty())
            assertFalse(prefs.contains("search_history"))
            assertFalse(prefs.contains("search_history_json"))
        } finally { scope.cancel() }
    }
    @Test fun interfaceStylePersistsAndLegacySearchToggleIsRemoved() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences(linkedMapOf("bottom_search" to true))
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertFalse(prefs.contains("bottom_search"))
            // 界面风格默认哔哩哔哩（0）；仅剩 0/1 两档并持久化，越界值收拢到 1。
            assertEquals(0, state.interfaceStyle)
            state.interfaceStyle = 1
            val restored = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(1, restored.interfaceStyle)
            restored.interfaceStyle = 8
            assertEquals(1, restored.interfaceStyle)
            restored.colorStyle = 8
            assertEquals(2, restored.colorStyle)
        } finally { scope.cancel() }
    }
    @Test fun legacySponsorSwitchMigratesToPromptOrOffButNeverAuto() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val on = MemorySettingsPreferences(linkedMapOf("sponsor_skip" to true))
            assertEquals(1, SettingsStateHolder.create(on, TestHistoryCodec, scope).sponsorSkipMode)
            val off = MemorySettingsPreferences(linkedMapOf("sponsor_skip" to false))
            assertEquals(0, SettingsStateHolder.create(off, TestHistoryCodec, scope).sponsorSkipMode)
            // 新装用户没有旧布尔键，走默认的「自动跳过」(2)，不被迁移写死成「提示」。
            val fresh = MemorySettingsPreferences()
            val state = SettingsStateHolder.create(fresh, TestHistoryCodec, scope)
            assertEquals(2, state.sponsorSkipMode)
            assertFalse(fresh.contains("sponsor_skip_mode"))
            state.sponsorSkipMode = 0
            assertEquals(0, SettingsStateHolder.create(fresh, TestHistoryCodec, scope).sponsorSkipMode)
        } finally { scope.cancel() }
    }
    @Test fun legacyOrderMigrationOnlyTouchesUntouchedOrder() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            // 老用户没动过顺序，存的就是旧默认值：跟着换成直播在首位。
            val untouched = MemorySettingsPreferences(
                linkedMapOf("home_channel_order" to "recommend,live,popular,bangumi,cinema"))
            val state = SettingsStateHolder.create(untouched, TestHistoryCodec, scope)
            assertEquals(listOf("live", "recommend", "popular", "bangumi", "cinema"), state.homeChannelOrder)
            // 自定义过顺序的不动，也不能被 normalizeOrder 改回去。
            val custom = MemorySettingsPreferences(
                linkedMapOf("home_channel_order" to "cinema,recommend,live"))
            val restored = SettingsStateHolder.create(custom, TestHistoryCodec, scope)
            assertEquals(listOf("cinema", "recommend", "live", "popular", "bangumi"), restored.homeChannelOrder)
            // 迁移只跑一次：用户之后改回旧顺序不会又被覆盖。
            restored.homeChannelOrder = listOf("recommend", "live", "popular", "bangumi", "cinema")
            val again = SettingsStateHolder.create(custom, TestHistoryCodec, scope)
            assertEquals(listOf("recommend", "live", "popular", "bangumi", "cinema"), again.homeChannelOrder)
        } finally { scope.cancel() }
    }

    @Test fun freshInstallUsesNewDefaultsWithoutBeingOverwrittenByMigrations() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val prefs = MemorySettingsPreferences()
            val state = SettingsStateHolder.create(prefs, TestHistoryCodec, scope)
            assertEquals(0, state.interfaceStyle)
            assertFalse(state.blurEnabled)
            assertTrue(state.bottomBarRaise)
            assertEquals(2, state.sponsorSkipMode)
            assertFalse(state.videoInteraction)
            assertFalse(state.dynamicAutoPlay)
            // 硬解默认「硬件解码」，读不到设置时播放仍按硬解启动。
            assertEquals(1, state.decoderMode)
            // 色彩风格只有自定义一档；自定义色默认青绿。
            assertEquals(2, state.colorStyle)
            assertEquals(0xFF0D9488.toInt(), state.customColor)
            // 本轮新默认值（弹幕画面防挡/显示区域/屏蔽词/自动连播）。
            assertFalse(state.danmakuBlockFixed)
            assertEquals(0.25f, state.danmakuArea)
            assertTrue(state.danmakuDedupe)
            assertTrue(state.danmakuSubtitleGuard)
            assertTrue(state.danmakuKeywordFilter)
            assertFalse(state.autoPlayNext)
            // 弹幕计数（高赞弹幕条）默认关闭。
            assertFalse(state.hotDanmakuEnabled)
            // 进度条常显默认「永久显示」。
            assertEquals(3, state.progressBarMode)
            // 全屏显示互动按钮默认关闭。
            assertFalse(state.showFullscreenActions)
            // 迁移不应把 blur / dynamic_auto_play / sponsor_skip_mode 写成旧默认值。
            assertFalse(prefs.contains("blur"))
            assertFalse(prefs.contains("dynamic_auto_play"))
            assertFalse(prefs.contains("sponsor_skip_mode"))
        } finally { scope.cancel() }
    }
}
