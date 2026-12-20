package app.islet.client.ui
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.material.TeakGlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页顶栏的搜索图标，替代原来的整条搜索框。
 *
 * 尺寸与 [HomeTopBarRight] 的消息按钮完全一致（40dp 圆钮 + 19dp 图标），
 * 并排时上下边对齐；经典样式由 [TeakGlassIconButton] 自己退化成无底图标。
 */
@Composable
internal fun HomeTopBarSearchIcon(actions: HomeTopBarActions, material: HomeTopBarMaterial) {
    TeakGlassIconButton(
        flatBackgroundAlpha = com.aritxonly.teak.common.material.TeakGlassDefaults.flatBackgroundAlpha(),
        onClick = actions.onSearch, size = 40.dp, recipe = material.recipe, backdrop = material.backdrop,
    ) {
        Icon(MiuixIcons.Search, contentDescription = "搜索",
            tint = MiuixTheme.colorScheme.onSurfaceContainer, modifier = Modifier.size(19.dp))
    }
}
