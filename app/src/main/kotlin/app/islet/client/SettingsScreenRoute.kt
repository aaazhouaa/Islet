package app.islet.client
import app.islet.client.navigateToLiveRoom
import app.islet.client.navigateToHelp
import app.islet.client.navigateToCredits
import app.islet.client.navigateToChangelog
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.islet.client.ui.SettingsDependencies
import app.islet.client.ui.SettingsDestination
import app.islet.client.ui.SettingsNavigation
import app.islet.client.ui.SettingsScreen
import app.islet.client.ui.showToast

@Composable
internal fun SettingsScreenRoute(activity: ComponentActivity) {
    val dependencies = remember { SettingsDependencies(AppGraph::settingsCdnStateHolder, AppGraph.mineLayout, AppGraph.recommendationOptimizer) }
    SettingsScreen(AppGraph.settings,
        SettingsNavigation({ activity.finish() }, { AppGraph.logout(); activity.finish() },
            { destination -> openSettingsDestination(activity, destination) },
            { url -> openSettingsWebLink(activity, url) }, { activity.showToast(it) }),
        dependencies, AppGraph.api.isLoggedIn, AppGraph.settings.indexed,
        extensions = recommendationSettingsExtensions(dependencies.recommendation) { activity.showToast(it) },
    )
}

private fun openSettingsDestination(context: ComponentActivity, destination: SettingsDestination) {
    when (destination) {
        SettingsDestination.Update -> context.startActivity(Intent(context, UpdateActivity::class.java))
        SettingsDestination.Discussion -> openSettingsTelegramGroup(context)
        SettingsDestination.QqGroup -> openSettingsQqGroup(context)
        SettingsDestination.Changelog -> navigateToChangelog(context)
        SettingsDestination.Help -> navigateToHelp(context)
        SettingsDestination.Credits -> navigateToCredits(context)
        SettingsDestination.UpstreamProject -> openSettingsWebLink(context, "https://github.com/QxTeak/bdFun")
        SettingsDestination.Project -> openSettingsWebLink(context, "https://github.com/aaazhouaa/Islet")
        SettingsDestination.Logs -> openLogs(context)
        SettingsDestination.LivePreview -> navigateToLiveRoom(context)
    }
}

private fun openSettingsWebLink(context: ComponentActivity, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { context.showToast("无法打开链接") }
}

/** 与原入口相同：先尝试 Telegram；无客户端再交给系统。 */
private fun openSettingsTelegramGroup(context: ComponentActivity) {
    val uri = Uri.parse("https://t.me/+tQrDYf-hb702ZjM1")
    val telegram = Intent(Intent.ACTION_VIEW, uri).setPackage("org.telegram.messenger")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(telegram) }.isSuccess) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { context.showToast("无法打开链接") }
}

/** QQ 群：先走 mqqapi 打开群卡片，没装 QQ 就退回网页。 */
private fun openSettingsQqGroup(context: ComponentActivity) {
    val group = "852442572"
    val qqScheme = Uri.parse(
        "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$group&card_type=group&source=qrcode",
    )
    val qqIntent = Intent(Intent.ACTION_VIEW, qqScheme).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(qqIntent) }.isSuccess) return
    val web = Uri.parse("https://qun.qq.com/")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, web).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { context.showToast("无法打开 QQ，请确认已安装 QQ") }
}

/** 推荐保持独立存储，启动层仅向索引渲染器提供三项展示扩展。 */
private fun recommendationSettingsExtensions(
    optimizer: app.islet.client.core.application.RecommendationOptimizer,
    notify: (String) -> Unit,
): Map<String, @Composable (app.islet.client.core.model.settings.Setting) -> Unit> =
    listOf("recommendation_toggle", "recommendation_clear", "recommendation_error").associateWith {
        { entry -> app.islet.client.ui.SettingsRecommendationRow(entry, optimizer, notify) }
    }
