package app.islet.client.ui
import com.aritxonly.teak.common.theme.TeakUiStyle

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.islet.client.SpaceBanner
import app.islet.client.core.model.user.UserProfile
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MineHero(profile: UserProfile?, navigation: MineNavigation, wide: Boolean = false) {
    val context = LocalContext.current
    val settings = app.islet.client.feature.settings.presentation.LocalSettingsBindings.current
    val customUri = settings.mineBanner
    // 自定义头图的解码结果跟着 URI 走：换了图就重建状态，重新解码。
    var customBanner by remember(customUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(customUri) {
        customBanner = null
        if (customUri.isBlank()) return@LaunchedEffect
        // 本地图读不出来（URI 失效、文件被删）就当没设置，由账号头图兜底。
        customBanner = try {
            loadMineBannerBitmap(context, customUri)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
    }
    val pickBanner = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            settings.mineBanner = uri.toString()
        }
    }
    val hasCustomBanner = customUri.isNotBlank()
    val restoreDefaultBanner: () -> Unit = {
        settings.mineBanner = ""
        android.widget.Toast.makeText(context, "已恢复默认头图", android.widget.Toast.LENGTH_SHORT).show()
    }
    val banner = remember(profile?.mid) { MineBannerStateHolder() }
    LaunchedEffect(banner, profile?.mid, profile?.banner, profile?.bannerFallbacks) {
        banner.load(context, profile, profile?.mid)
    }
    val height = if (wide) 208.dp else 250.dp
    val classic = TeakUiStyle.isClassic
    val shape: androidx.compose.ui.graphics.Shape =
        TeakUiStyle.design.cardShape(ContinuousCornerShape(24.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bannerAspect = maxWidth / height
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().then(
                if (wide && !classic) Modifier.clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) else Modifier,
            ).combinedClickable(
                onClickLabel = "更换头图",
                onLongClickLabel = if (hasCustomBanner) "恢复默认头图" else null,
                onLongClick = if (hasCustomBanner) restoreDefaultBanner else null,
                onClick = {
                    pickBanner.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )) {
                // 头图只按图片自身比例裁切，不再套用收藏集装扮的裁切坐标：那套坐标是给竖长图用的，
                // 套到通栏头图上只会显示图片的一个角。
                // 自定义图在解码期间仍显示原头图，解码失败也落到原头图，所以只关心原头图是否已到。
                val bannerLoading = customBanner == null && banner.bitmap == null && !profile?.banner.isNullOrBlank()
                if (bannerLoading) {
                    // 头图还没回来：纯色底 + Miuix 默认加载动画，不再用扫光骨架。
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(bannerAspect)
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixLoadingRow(verticalPadding = 0.dp)
                    }
                } else {
                    SpaceBanner(customBanner ?: banner.bitmap, aspect = bannerAspect)
                }
                Box(Modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)))))
            }
            // 点击直接挂在整块头图上（包括卡片上沿的那 30dp），不再留一条点不动的缝；
            // 卡片是后画的兄弟节点，重叠区域的触摸会先给卡片，不会误触更换头图。
            Box(Modifier.fillMaxWidth().padding(top = height - 30.dp)
                .padding(horizontal = if (wide || classic) 0.dp else 14.dp)) {
                if (profile != null) MineProfileCard(profile, shape, navigation)
                else MineGuest(shape, navigation.onLogin)
            }
        }
    }
}

/** 和空间头图同一套解码尺寸：按屏幕宽、上限 1440，软件位图方便 [SpaceBanner] 直接绘制。 */
private suspend fun loadMineBannerBitmap(context: Context, uri: String): Bitmap? = withContext(Dispatchers.IO) {
    val request = ImageRequest.Builder(context)
        .data(Uri.parse(uri))
        .size(
            context.resources.displayMetrics.widthPixels.coerceIn(1, 1440),
            1440,
        )
        .scale(coil.size.Scale.FIT)
        .allowHardware(false)
        .build()
    val result = coil.Coil.imageLoader(context).execute(request)
    (result as? coil.request.SuccessResult)?.drawable?.toBitmap()?.takeIf { !it.isRecycled }
}