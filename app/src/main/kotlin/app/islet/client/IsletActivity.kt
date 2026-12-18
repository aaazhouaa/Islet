package app.islet.client
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import app.islet.client.core.domain.isTabletDevice

/**
 * 所有应用内 Activity 的公共外壳。
 *
 * 手机禁止通过系统旋转进入横屏：非视频全屏页面一律锁竖屏，避免页面出现
 * 只有平板才适配好的横屏布局。平板（含展开折叠屏）保持系统自由旋转。
 *
 * 视频页在全屏时由播放器自己写横屏朝向，全屏退出后再回到这里定义的 idle 朝向，
 * 所以基类只负责“非全屏”的默认值。
 */
abstract class IsletActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 日志要先于依赖装配：装配期的失败也要留得下来。
        app.islet.client.data.LogCollector.init(applicationContext)
        AppGraph.ensure(applicationContext)
        app.islet.client.playback.LiveActivities.add(this)
        applyWindowBackground()
        applyIdleOrientation()
    }

    override fun onDestroy() {
        app.islet.client.playback.LiveActivities.remove(this)
        super.onDestroy()
    }

    /**
     * 首帧窗口背景按 App 自己的深浅色铺好。
     *
     * 主题里的 `android:windowBackground` 只跟随系统深浅色，而 App 内可以强制深色/浅色；
     * 两者不一致时，新开的 Activity 在 Compose 画出第一帧之前会先露一帧系统底色——
     * 深色 App 里点评论区的视频链接，就是这一帧闪白。
     * 颜色直接取页面真正使用的色板，避免首帧与内容之间再跳一次色。
     */
    private fun applyWindowBackground() {
        val background = if (isDarkFor(resources)) hyperDarkColors().background else hyperLightColors().background
        window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
    }

    /**
     * 视频页专用：窗口底色恒为黑。
     *
     * 进入系统小窗时 Activity 的窗口会被重建一次，Compose 还没画出内容的那一帧露的就是这层底色。
     * 用页面色板铺底时（浅色主题接近白），转场看起来就是「先白一下再正常」。
     * 视频页无论页面主题如何，画面周围都是黑，窗口只需跟着播放器走。
     */
    protected fun applyVideoWindowBackground() {
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
    }

    /**
     * 系统栏统一入口：透明底色 + 图标明暗跟页面底色走。
     *
     * `enableEdgeToEdge()` 默认按**系统**深浅决定图标明暗，而 App 内可以强制深色/浅色。
     * 两者不一致时（系统浅色 + App 强制深色），状态栏图标会是黑的、压在深色页面上；
     * 三键导航下的导航栏则会画出一层浅色对比度保护，页面底部露出白条。
     */
    protected fun applyEdgeToEdge(
        statusBarStyle: SystemBarStyle = transparentBarStyle(),
        navigationBarStyle: SystemBarStyle = transparentBarStyle(),
    ) {
        enableEdgeToEdge(statusBarStyle, navigationBarStyle)
        window.isNavigationBarContrastEnforced = false
    }

    private fun transparentBarStyle(): SystemBarStyle =
        SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDarkFor(it) }

    /** 页面底色是否深色：App 设置优先，跟随系统时按传入的配置判断（uiMode 变化不重建 Activity）。 */
    protected open fun isDarkFor(resources: Resources): Boolean = when (AppGraph.settings.darkMode) {
        1 -> false
        2 -> true
        else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
    }

    /** 手机锁竖屏；平板/展开折叠屏不干预，保留系统旋转。 */
    protected open fun applyIdleOrientation() {
        val smallestWidthDp = resources.configuration.smallestScreenWidthDp
        if (smallestWidthDp <= 0 || isTabletDevice(smallestWidthDp)) return
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}