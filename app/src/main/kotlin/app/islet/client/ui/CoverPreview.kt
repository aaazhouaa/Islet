package app.islet.client.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import coil.compose.AsyncImage
import com.aritxonly.teak.common.chrome.TeakPageChromeButton
import com.aritxonly.teak.common.chrome.teakPageChromeGlyphColor
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Download


/** B 站封面 CDN 的 URL 常带 `@xxxw_xxxh.jpg` 缩放后缀；去掉即原图，预览与保存都用它。 */
internal fun highResCoverUrl(url: String): String = url.substringBefore("@")

/**
 * 封面放大预览：居中圆角卡片浮层，宽度撑满（左右留 16dp）、高度按 16:9 自适应，
 * 图片下方居中一颗下载按钮；点击遮罩或返回键关闭。
 */
@Composable
internal fun VideoCoverPreviewDialog(
    visible: Boolean,
    coverUrl: String,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect {
            dialogWindow?.setDimAmount(0f)
            dialogWindow?.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT),
            )
            dialogWindow?.setWindowAnimations(0)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                // 点遮罩关闭；子节点（图片/按钮）各自消费自己的点击，
                // 不会误触发这里。不再在这里吞 Initial pass 事件——
                // 那会让覆盖在遮罩之上的按钮 clickable 收不到事件（下载失灵）。
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                }
                .systemBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                // 高度随图片真实宽高比自适应（先加载再取尺寸，再按屏宽等比缩放）。
                var imageAspectRatio by remember { mutableStateOf<Float?>(null) }
                AsyncImage(
                    // 去 CDN 缩放后缀拿高清原图，和下载保存的是同一份。
                    model = rememberImageRequest(highResCoverUrl(coverUrl)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val size = state.painter.intrinsicSize
                        imageAspectRatio = if (size.width > 0 && size.height > 0) {
                            size.width / size.height
                        } else null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        // 尺寸未知前先占 16:9，加载完按原图宽高比收缩高度，不裁切。
                        .aspectRatio(imageAspectRatio ?: 16f / 9f)
                        .clip(ContinuousCornerShape(20.dp))
                        // 吃掉点击，点图片不触发遮罩关闭。
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        },
                )
                Spacer(Modifier.height(24.dp))
                val glyph = teakPageChromeGlyphColor()
                TeakPageChromeButton(
                    shape = CircleShape,
                    elevation = 8.dp,
                    onClick = {
                        if (saving) return@TeakPageChromeButton
                        saving = true
                        scope.launch {
                            val (saved, total) = ImageSaver.save(context, listOf(highResCoverUrl(coverUrl)))
                            context.showToast(
                                if (saved == total) "封面已保存到相册" else "保存失败，请稍后重试",
                            )
                            saving = false
                            onDismiss()
                        }
                    },
                ) {
                    Box(
                        modifier = Modifier.width(56.dp).height(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Download,
                            contentDescription = "保存封面",
                            tint = glyph,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
