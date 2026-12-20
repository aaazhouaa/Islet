package app.islet.client
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.ui.EmojiPanel
import com.aritxonly.teak.common.chrome.TeakChromeDefaults
import com.aritxonly.teak.common.chrome.TeakComposerBackground
import com.aritxonly.teak.common.material.LocalTeakBackdrop
import com.aritxonly.teak.common.material.LocalTeakMaterialSpec
import com.aritxonly.teak.common.material.TeakGlassRecipes
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PrivateChatComposer(content: PrivateChatComposerContent, actions: PrivateChatComposerActions) {
    val showEmoji = content.showEmoji
    val uploading = content.uploading
    val onPickEmoji = actions.onPickEmoji
    val colors = MiuixTheme.colorScheme
    val recipe = TeakGlassRecipes.floatingNavigation(LocalTeakMaterialSpec.current.fineTuning)
    val backdrop = LocalTeakBackdrop.current
    val material = PrivateChatComposerMaterial(recipe, backdrop)
    val density = LocalDensity.current
    val imeDp = with(density) {
        WindowInsets.ime.getBottom(density).toDp().value
    }
    val navDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    val raiseDp = if (AppGraph.settings.bottomBarRaise) {
        TeakChromeDefaults.RaisedBottomBarExtra.value
    } else {
        0f
    }
    // 键盘收起时 IME 高度会一路降到导航栏高度，阈值必须带上抬高量：
    // 否则一到 navDp 就翻到 navDp + raiseDp，输入框会向上跳一下。
    val animatedBottom = maxOf(imeDp, navDp + raiseDp)


    Box(Modifier.fillMaxWidth()) {
        TeakComposerBackground()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = animatedBottom.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            AnimatedVisibility(
                visible = showEmoji,
                enter = expandVertically(tween(280, easing = app.islet.client.ui.EaseOutSoft)) +
                    fadeIn(tween(200)),
                exit = shrinkVertically(tween(240, easing = app.islet.client.ui.EaseOutSoft)) +
                    fadeOut(tween(160)),
            ) {
                EmojiPanel(
                    onPick = onPickEmoji,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            PrivateChatComposerRow(content, actions, material)
            if (uploading) {
                Text(
                    text = "图片上传中…",
                    color = colors.onBackgroundVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 5.dp),
                )
            }
        }
    }
}
