package app.islet.client.feature.video.presentation

import app.islet.client.core.common.formatCount
import com.aritxonly.teak.common.icons.ResourceGlyph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun Modifier.videoActionPressInput(
    state: VideoActionPressStateHolder, onClick: () -> Unit,
): Modifier = pointerInput(Unit) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startX = down.position.x
        val startY = down.position.y
        // 所有按钮按住期间都保持压满状态；长按标记在按下时就重置，
        // 否则上一次三连后的快速点按可能被抬手逻辑吞掉。
        state.isPressing = true
        state.longPressFired = false
        state.longPressStarted = false
        state.press = 1f
        var canceled = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            // 父级翻页/滚动一旦接管，就不再算点击。
            if (change.isConsumed ||
                kotlin.math.abs(change.position.x - startX) > touchSlop ||
                kotlin.math.abs(change.position.y - startY) > touchSlop
            ) {
                canceled = true
                break
            }
        }
        state.isPressing = false
        if (!canceled && !state.longPressFired && !state.longPressStarted) onClick()
    }
}

@Composable
internal fun VideoActionVisual(
    modifier: Modifier, label: String, value: Long, iconRes: Int,
    onClick: () -> Unit, state: VideoActionPressStateHolder, animatedTint: Color,
    chargeColor: Color, charge: TripleChargeStateHolder? = null,
) {
    Column(
        modifier = modifier
            // 不要 clip：外扩的圆环需要画出图标框之外。宽度交给父级的 weight，
            // 七项等宽时固定 58dp 会相互挤压。
            .videoActionPressInput(state, onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(25.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (charge != null) {
                // 进度只在绘制阶段读取，蓄力时只重绘这一圈，不带着整项重组。
                val ringColor = chargeColor
                Canvas(Modifier.size(25.dp)) {
                    val progress = charge.progress
                    if (progress <= 0f) return@Canvas
                    val stroke = 1.8.dp.toPx()
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        val s = 1f - 0.09f * state.press
                        scaleX = s
                        scaleY = s
                        clip = true
                        val radius = 2.8.dp.toPx() * state.press
                        renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
                    },
                contentAlignment = Alignment.Center,
            ) {
                ResourceGlyph(
                    res = iconRes,
                    tint = animatedTint,
                    size = 19.dp,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (value > 0) formatCount(value) else label,
            color = animatedTint,
            // 七项等宽后每项只有 ~46dp，「稍后再看」四个字用 11sp 会被截断。
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
