package app.islet.client
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.islet.client.ui.TeakLoading
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 资料请求完成前的占位页。
 *
 * 这里不再只画一个居中转圈：头图区先按最终尺寸铺出来，下面按真实资料区的排布
 * 画头像/昵称/分段骨架，进入空间页就不会先看到一整块空白，资料到达后原地长成正文。
 */
@Composable
internal fun SpaceLoadingContent(
    content: SpaceScreenContent, layout: SpaceScreenLayout, actions: SpaceScreenActions,
) {
    val banner = content.banner
    Column(modifier = Modifier.fillMaxSize()) {
        SpaceBanner(bitmap = banner.bitmap)
        if (layout.wideSpace) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                TeakLoading(size = 44.dp)
            }
        } else {
            SpaceLoadingProfileSkeleton()
        }
    }
}

@Composable
private fun SpaceLoadingProfileSkeleton() {
    val colors = MiuixTheme.colorScheme
    val placeholder = colors.surfaceContainerHigh
    Column(modifier = Modifier.fillMaxWidth().background(colors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(placeholder))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(Modifier.width(140.dp).height(18.dp).clip(RoundedCornerShape(9.dp)).background(placeholder))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.72f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(placeholder))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            repeat(4) {
                Box(Modifier.width(56.dp).height(28.dp).clip(RoundedCornerShape(14.dp)).background(placeholder))
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            TeakLoading(size = 36.dp)
        }
    }
}