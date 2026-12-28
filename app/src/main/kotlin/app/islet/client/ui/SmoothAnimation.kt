package app.islet.client.ui
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aritxonly.teak.common.chrome.TeakMotion
import kotlinx.coroutines.delay

/**
 * 通用的「数值补间」：target 变了就从**当前值**重新起跑。
 *
 * 这一点很关键：输入框上弹时如果中途点空白（要缩回），或者中途又换了目标，
 * 动画不会跳回起点再重来，而是接着当前位置滑向新目标，也就是"打断动画"。
 */
@Composable
fun rememberSmoothFloat(
    target: Float,
    durationMs: Float = 240f,
    easing: Easing = EaseOutQuint,
): Float {
    var value by remember { mutableFloatStateOf(target) }
    LaunchedEffect(target, durationMs) {
        val from = value
        if (from == target) return@LaunchedEffect
        if (!TeakMotion.enabled) {
            value = target
            return@LaunchedEffect
        }
        if (durationMs <= 0f) {
            value = target
            return@LaunchedEffect
        }
        val startNanos = System.nanoTime()
        while (true) {
            val p = ((System.nanoTime() - startNanos) / 1_000_000f / durationMs).coerceIn(0f, 1f)
            value = from + (target - from) * easing.transform(p)
            if (p >= 1f) break
            delay(8)
        }
        value = target
    }
    return value
}

/**
 * 真弹簧：用简单的阻尼谐振子逐帧积分，有真实的过冲与回弹。
 * target 变化时从当前值和当前速度继续，所以中途打断也连贯。
 */
@Composable
fun rememberSpringFloat(
    target: Float,
    stiffness: Float = 320f,
    damping: Float = 22f,
    mass: Float = 1f,
): Float {
    var value by remember { mutableFloatStateOf(target) }
    var velocity by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(target) {
        if (!TeakMotion.enabled) {
            value = target
            velocity = 0f
            return@LaunchedEffect
        }
        var last = System.nanoTime()
        while (true) {
            val now = System.nanoTime()
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            val accel = (-stiffness * (value - target) - damping * velocity) / mass
            velocity += accel * dt
            value += velocity * dt
            if (kotlin.math.abs(value - target) < 0.0006f &&
                kotlin.math.abs(velocity) < 0.006f
            ) {
                value = target
                velocity = 0f
                break
            }
            delay(8)
        }
    }
    return value
}

/** 标准减速（ease-out-quint），无回弹，适合位移。 */
val EaseOutQuint: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * 柔和减速：起手比 quint 缓一点，收尾更绵长，适合大面积面板的掀开/落回。
 * 仍然是先快后慢的非线性曲线，只是少了 quint 那种"猛地一冲"的观感。
 */
val EaseOutSoft: Easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** 果冻：终点冲过头约 12%，再回收。 */
val JellyEasing: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

private val toastLock = Any()
private var lastToast: Toast? = null
private var lastToastMessage: String? = null
private var lastToastAtMs = 0L

/** 短提示约 2 秒：这段时间内同一条文案已经在显示时不再重复弹。 */
private const val TOAST_DEDUPE_WINDOW_MS = 2_000L

/**
 * 全局唯一的 toast 入口。
 *
 * 新提示先取消上一条再显示：Android 每次 show() 都会往系统队列排一条，
 * 连续操作（连点点赞/取消）会把系统队列排满，提示滞后一条条播完。
 * 同一条文案在显示窗口内重复触发时直接忽略，避免反复弹出。
 */
fun Context.showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    if (message.isBlank()) return
    val appContext = applicationContext ?: this
    synchronized(toastLock) {
        val now = android.os.SystemClock.elapsedRealtime()
        // 同一条文案还在提示窗口内：忽略并续上窗口，连续重复触发不会隔两秒又弹一次。
        if (message == lastToastMessage && now - lastToastAtMs < TOAST_DEDUPE_WINDOW_MS) {
            lastToastAtMs = now
            return
        }
        lastToast?.cancel()
        lastToastMessage = message
        lastToastAtMs = now
        lastToast = Toast.makeText(appContext, message, duration).also { it.show() }
    }
}

fun Context.copyToClipboard(label: String, text: String) {
    val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}

