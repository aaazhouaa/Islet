package app.islet.client.presentation.article

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.ArticleActivity
import app.islet.client.core.model.article.ArticleBlock
import app.islet.client.core.model.article.ArticleDetail
import app.islet.client.core.model.article.ArticleImage
import app.islet.client.feature.article.application.ArticleStateHolder
import app.islet.client.feature.article.application.ArticleUiState
import app.islet.client.navigateToSpace
import app.islet.client.navigateToVideoByBvid
import app.islet.client.openBiliOrExternal
import app.islet.client.ui.CommentScreen
import app.islet.client.ui.CommentScreenLayout
import app.islet.client.ui.CommentScreenRequest
import app.islet.client.ui.TeakLoading
import app.islet.client.ui.rememberImageRequest
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun LazyListScope.articleHeader(state: ArticleUiState, onRetry: () -> Unit) {
    val detail = state.detail
    if (detail == null) {
        item("article-status") { ArticleStatus(state.loading, state.error, onRetry) }
        return
    }
    item("article-title") { ArticleTitle(detail) }
    detail.blocks.forEachIndexed { index, block ->
        item("article-block-$index") { ArticleBlockItem(block) }
    }
    item("article-comment-divider") {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                color = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.15f),
            )
            Text(
                text = if (detail.reply > 0) "评论 ${app.islet.client.core.common.formatCount(detail.reply)}" else "评论",
                modifier = Modifier.padding(horizontal = 12.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
internal fun ArticleScreen(
    cvid: Long,
    state: ArticleUiState,
    controller: ArticleStateHolder,
    commentRoot: Long = 0L,
    commentTarget: Long = 0L,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val detail = state.detail
    CommentScreen(
        request = CommentScreenRequest(
            aid = 0L,
            upMid = detail?.authorMid ?: 0L,
            title = detail?.title ?: "专栏",
            bvid = "",
            commentOid = cvid.toString(),
            commentType = 12,
            focusRootRpid = commentRoot,
            focusTargetRpid = commentTarget,
        ),
        onBack = onBack,
        layout = CommentScreenLayout(
            bare = true,
            topInset = 4.dp,
            bottomPadding = 96.dp,
            trackBackProgress = true,
            flatList = true,
            compactHeaderSpacing = true,
            scrollTop = true,
            immersiveStatusBar = true,
        ),
        header = { articleHeader(state, onRetry = { scope.launch { controller.load() } }) },
        showCommentCount = false,
    )
}

@Composable
private fun ArticleStatus(loading: Boolean, error: String?, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            TeakLoading(size = 34.dp)
        } else if (error != null) {
            Text(error, fontSize = 13.sp, color = MiuixTheme.colorScheme.onBackgroundVariant)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "重试",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onRetry() }.padding(8.dp),
            )
        }
    }
}

@Composable
private fun ArticleTitle(detail: ArticleDetail) {
    val colors = MiuixTheme.colorScheme
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
        Text(
            text = detail.title,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (detail.authorFace.isNotBlank()) {
                AsyncImage(
                    model = rememberImageRequest(detail.authorFace),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(32.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = detail.authorName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    modifier = if (detail.authorMid > 0) {
                        Modifier.clickable { navigateToSpace(context, detail.authorMid) }
                    } else Modifier,
                )
                Text(
                    text = listOfNotNull(
                        formatArticleDate(detail.publishTime),
                        detail.view.takeIf { it > 0 }?.let { "${app.islet.client.core.common.formatCount(it)} 阅读" },
                        detail.reply.takeIf { it > 0 }?.let { "${app.islet.client.core.common.formatCount(it)} 评论" },
                    ).joinToString(" · "),
                    fontSize = 11.sp,
                    color = colors.onBackgroundVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ArticleBlockItem(block: ArticleBlock) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openLink: (String) -> Unit = remember(scope, context) {
        { url -> scope.launch { openBiliOrExternal(context, url) } }
    }
    when (block) {
        is ArticleBlock.Paragraph -> ArticleParagraph(block, openLink)
        is ArticleBlock.Images -> ArticleImages(block)
        is ArticleBlock.Video -> ArticleLinkCard(
            label = "视频 ${block.bvid}",
            onClick = { navigateToVideoByBvid(context, block.bvid) },
        )
        is ArticleBlock.Dynamic -> ArticleLinkCard(
            label = "动态",
            onClick = { openLink("https://www.bilibili.com/opus/${block.id}") },
        )
        is ArticleBlock.Article -> ArticleLinkCard(
            label = "专栏 cv${block.cvid}",
            onClick = { ArticleActivity.open(context, block.cvid) },
        )
        is ArticleBlock.Vote -> ArticleLinkCard(
            label = "投票",
            onClick = { openLink("https://t.bilibili.com/vote/h5/index?vote_id=${block.voteId}") },
        )
        is ArticleBlock.Code -> ArticleCode(block)
        ArticleBlock.Divider -> HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = MiuixTheme.colorScheme.onBackgroundVariant.copy(alpha = 0.15f),
        )
    }
}

@Composable
private fun ArticleParagraph(block: ArticleBlock.Paragraph, onOpenLink: (String) -> Unit) {
    val colors = MiuixTheme.colorScheme
    val heading = block.heading
    val fontSize = when (heading) {
        1 -> 21.sp
        2 -> 18.sp
        3 -> 16.sp
        else -> 15.sp
    }
    val lineHeight = if (heading > 0) fontSize * 1.35f else 24.sp
    val annotated: AnnotatedString = remember(block, colors.primary) {
        buildAnnotatedString {
            block.runs.forEachIndexed { index, run ->
                val runStyle = SpanStyle(
                    fontWeight = if (run.bold || heading > 0) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                )
                if (run.link.isNotEmpty()) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "article-link-$index",
                            styles = TextLinkStyles(
                                style = runStyle.copy(color = colors.primary),
                            ),
                            linkInteractionListener = { onOpenLink(run.link) },
                        ),
                    ) {
                        withStyle(runStyle) { append(run.text) }
                    }
                } else {
                    withStyle(runStyle) { append(run.text) }
                }
            }
        }
    }
    Text(
        text = annotated,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = if (heading > 0) 8.dp else 4.dp)
            .then(if (block.quote) Modifier.padding(start = 8.dp) else Modifier),
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = colors.onBackground,
    )
}

@Composable
private fun ArticleImages(block: ArticleBlock.Images) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        block.images.forEach { image ->
            ArticleImageItem(image)
        }
    }
}

@Composable
private fun ArticleImageItem(image: ArticleImage) {
    if (image.url.isBlank()) return
    val ratio = if (image.width > 0.0 && image.height > 0.0) {
        (image.width / image.height).toFloat().coerceIn(0.5f, 3f)
    } else 16f / 9f
    AsyncImage(
        model = rememberImageRequest(image.url),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .aspectRatio(ratio),
    )
    if (image.caption.isNotBlank()) {
        Text(
            text = image.caption,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun ArticleLinkCard(label: String, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.sp, color = colors.primary)
    }
}

@Composable
private fun ArticleCode(block: ArticleBlock.Code) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainer)
            .padding(10.dp),
    ) {
        Text(
            text = block.text,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontFamily = FontFamily.Monospace,
            color = colors.onBackground,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

private fun formatArticleDate(seconds: Long): String {
    if (seconds <= 0L) return ""
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(seconds * 1000L))
    }.getOrDefault("")
}