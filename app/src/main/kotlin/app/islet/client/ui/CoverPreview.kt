package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp


/** B 站封面 CDN 的 URL 常带 `@xxxw_xxxh.jpg` 缩放后缀；去掉即原图，预览与保存都用它。 */
internal fun highResCoverUrl(url: String): String = url.substringBefore("@")

/** 列表封面加载完顺手记一份缩略图，查看器打开时共享元素入场立刻有图可用。 */
internal fun putCoverThumb(coverUrl: String, drawable: android.graphics.drawable.Drawable?) {
    PhotoThumbCache.put(highResCoverUrl(coverUrl), drawable?.toPhotoBitmapOrNull())
}

/** 封面缩略图在窗口里的矩形，长按打开查看器时作为共享元素入场起点。 */
internal class CoverAnchor {
    private var coordinates: LayoutCoordinates? = null

    fun attach(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    val bounds: Rect?
        get() = coordinates?.takeIf { it.isAttached }?.boundsInRoot()
}

internal fun Modifier.coverAnchor(anchor: CoverAnchor): Modifier = onPlaced { anchor.attach(it) }

/**
 * 长按封面打开评论区同款图片查看器：全屏黑底、点按/下滑关闭、长按菜单保存到相册。
 * 查看与保存都用去掉 CDN 缩放后缀的高清原图。
 */
@Composable
internal fun rememberCoverPreviewOpener(): CoverPreviewOpener {
    val photo = LocalPhotoViewer.current
    val density = LocalDensity.current
    return remember(photo, density) { CoverPreviewOpener(photo, density) }
}

internal class CoverPreviewOpener(
    private val photo: PhotoViewerStateHolder,
    private val density: Density,
) {
    fun open(coverUrl: String, anchor: CoverAnchor?, radius: Dp) {
        val url = highResCoverUrl(coverUrl)
        if (url.isBlank()) return
        val origin = anchor?.bounds
        photo.open(
            images = listOf(url),
            index = 0,
            origin = origin,
            originRadiusPx = with(density) { radius.toPx() },
            origins = listOf(origin),
            animate = false,
        )
    }
}
