package app.islet.client
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun SpaceScreenBody(
    content: SpaceScreenContent, layout: SpaceScreenLayout, actions: SpaceScreenActions,
) {
    val banner = content.banner
    // 只等资料本身，不再等头图解码：头图没到就先画占位底色，
    // 否则资料已经回来却还要为一个纯装饰的图片再卡一帧，进入页面的空白会明显变长。
    val loading = content.snapshot.profile.space == null && content.snapshot.profile.loading
    val wideSpace = layout.wideSpace
    if (loading) {
        SpaceLoadingContent(content, layout, actions)
        return
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (wideSpace) SpaceWideProfilePane(content, layout, actions)
            Column(modifier = Modifier.fillMaxHeight().weight(1f)) {
                if (!wideSpace) SpaceCompactHeader(content, layout, actions)
                SpaceContentPager(content, layout, actions, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}
