package app.islet.client.ui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import app.islet.client.BrandPink
import app.islet.client.R
import app.islet.client.navigateToVideoByBvid
import app.islet.client.feature.video.presentation.VideoActionIcons
import app.islet.client.feature.video.presentation.VideoDescriptionLinks
import app.islet.client.feature.video.presentation.VideoMetadataAppearance
import app.islet.client.feature.video.presentation.VideoMetadataSlots
import kotlinx.coroutines.launch

internal class VideoMetadataAssembly(val appearance: VideoMetadataAppearance, val slots: VideoMetadataSlots)

/** 图片、资源及链接策略沿用app实现，视频模块只负责原有正文布局与交互。 */
@Composable
internal fun rememberVideoMetadataAssembly(): VideoMetadataAssembly {
    val context = LocalContext.current
    val icons = remember {
        VideoActionIcons(
            like = TeakIcon::like,
            dislike = { disliked ->
                if (disliked) R.drawable.comment_dislike_filled else R.drawable.comment_dislike
            },
            coin = TeakIcon.Coin,
            // 未收藏改用全屏播放器顶栏同款图标（fs_star），风格与互动栏其余项一致；
            // 已收藏保持实心 act_star，激活态区分不变。
            favorite = { favorited -> if (favorited) TeakIcon.Star else TeakIcon.PlayerStar },
            share = TeakIcon.Share,
            // 「下载」「稍后再看」从播放器「更多」面板搬到互动栏，沿用同语义的现成矢量资源。
            download = com.aritxonly.teak.common.icons.LucideIcons.ArrowDownToLine,
            watchLater = com.aritxonly.teak.common.icons.LucideIcons.Clock,
        )
    }
    val slots = remember(context) {
        VideoMetadataSlots(
            avatar = { face, modifier ->
                AsyncImage(model = rememberImageRequest(face), contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = modifier)
            },
            metric = { play, color, size -> MetricGlyph(play = play, color = color, size = size) },
            links = { text, linkColor ->
                val titles = rememberBiliLinkTitles(text)
                val linkContext = LocalContext.current
                val linkScope = rememberCoroutineScope()
                VideoDescriptionLinks(titles) { segment ->
                    linkifyText(segment, linkColor, titles,
                        onOpenVideo = { navigateToVideoByBvid(linkContext, it) },
                        onOpen = { url -> linkScope.launch { app.islet.client.openBiliOrExternal(linkContext, url) } })
                }
            },
            copyDescription = { text ->
                context.copyToClipboard("简介", text)
                context.showToast("已复制简介")
            },
            copyText = { text ->
                context.copyToClipboard("BV 号", text)
                context.showToast("已复制")
            },
        )
    }
    return VideoMetadataAssembly(VideoMetadataAppearance(BrandPink, icons), slots)
}
