package app.islet.client

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import app.islet.client.feature.settings.presentation.SettingsBindings
import app.islet.client.ui.HomeTopBar
import app.islet.client.ui.HomeTopBarActions
import app.islet.client.ui.HomeTopBarContent
import app.islet.client.ui.HomeTopBarSearch
import app.islet.client.ui.SearchOverlay
import app.islet.client.ui.SearchPresentationStateHolder
import app.islet.client.ui.TeakBareTheme
import com.aritxonly.teak.common.chrome.LocalTopBarScrollProgress
import com.aritxonly.teak.common.chrome.LocalTeakPageScrollState
import com.aritxonly.teak.common.chrome.rememberTeakPageScrollState

/**
 * 独立搜索页：从评论等页面进入，返回键回到原页面，不会清理原 Activity 栈。
 */
class SearchActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val keyword = intent?.getStringExtra(EXTRA_KEYWORD).orEmpty()
        setContent {
            SearchScreen(settings = AppGraph.settings, initialKeyword = keyword, onBack = { finish() })
        }
    }

    companion object {
        const val EXTRA_KEYWORD = "search_keyword"
    }
}

@Composable
private fun SearchScreen(settings: SettingsBindings, initialKeyword: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf(initialKeyword) }
    var submitted by remember { mutableStateOf(initialKeyword.ifBlank { null }) }
    val ui = remember { SearchPresentationStateHolder(settings.searchHistory) }
    val chrome = rememberTeakPageScrollState()

    val submit: (String) -> Unit = { word ->
        if (word.isNotEmpty()) {
            settings.addSearchHistory(word)
            submitted = word
            keyboard?.hide()
        }
    }
    // 输入本身就是站内视频链接时直接打开视频（原首页搜索框的行为），否则才当关键词搜。
    val submitTyped = rememberSearchLinkSubmitter(context, submit)

    TeakBareTheme(settings) { _, materialColors ->
        val background = materialColors.background
        BackHandler(onBack = onBack)
        Box(Modifier.fillMaxSize().background(background)) {
            Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalTeakPageScrollState provides chrome,
                    LocalTopBarScrollProgress provides chrome.materialProgress,
                ) {
                    SearchOverlay(
                        settings = settings,
                        submitted = submitted,
                        query = query,
                        onPickKeyword = { word ->
                            query = word
                            submit(word)
                        },
                        onOpenVideo = { navigateToVideo(context, it) },
                        onOpenUser = { navigateToSpace(context, it.mid) },
                        controllerFactory = { AppGraph.searchStateHolder() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            HomeTopBar(
                content = HomeTopBarContent(profile = null),
                search = HomeTopBarSearch(
                    active = true,
                    query = query,
                    resultsVisible = submitted != null,
                ),
                actions = HomeTopBarActions(
                    onSearch = {},
                    onOpenMessages = {},
                    onOpenProfile = {},
                    onQueryChange = { query = it },
                    onSubmitSearch = { submitTyped(query.trim()) },
                    onCancelSearch = onBack,
                    onClearQuery = { query = "" },
                    onOpenSearchPage = { submitted = null },
                ),
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}
