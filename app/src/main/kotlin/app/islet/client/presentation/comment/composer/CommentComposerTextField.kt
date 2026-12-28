package app.islet.client.ui
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.client.BrandPink
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CommentComposerTextField(
    content: CommentComposerContent, actions: CommentComposerActions, expanded: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val inputStyle = if (expanded) ComposerTextStyle.copy(fontSize = 14.sp, lineHeight = 20.sp) else ComposerTextStyle
    val draft = content.snapshot.draft
    val emotes = LocalRichTextDependencies.current.emotes
    LaunchedEffect(emotes) { emotes.ensure() }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val focusRequester = content.focusRequester
    var field by remember { mutableStateOf(TextFieldValue(draft, selection = TextRange(draft.length))) }
    LaunchedEffect(draft) {
        if (field.text != draft) field = TextFieldValue(draft, selection = TextRange(draft.length))
    }
    val transformation = remember(field.text, emotes.byText) {
        ComposerEmoteTransformation(field.text, emotes.byText)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (expanded) 12.dp else 13.dp, bottom = 13.dp,
                start = 16.dp,
                end = if (expanded) 16.dp else (8f + 64f).dp,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = field,
            onValueChange = { field = it; actions.setDraft(it.text) },
            visualTransformation = transformation,
            onTextLayout = { textLayout = it },
            singleLine = false,
            maxLines = 5,
            textStyle = inputStyle.copy(color = if (expanded) Color(0xFF202020) else colors.onBackground),
            cursorBrush = SolidColor(BrandPink),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { actions.focusChanged(it.isFocused) },
            decorationBox = { inner ->
                ComposerEmoteDecoration(
                    transformation = transformation,
                    layout = textLayout,
                    selection = field.selection.end,
                    placeholder = {
                        if (field.text.isEmpty()) {
                            val placeholderColor = if (expanded) {
                                Color(0xFF777777)
                            } else if (com.aritxonly.teak.common.theme.LocalTeakControlEmphasis.current) {
                                colors.onBackground.copy(alpha = 0.78f)
                            } else {
                                colors.onBackgroundVariant
                            }
                            val replyName = content.replyName
                            if (replyName == null) {
                                Text(
                                    text = "发一条友善的评论",
                                    color = placeholderColor,
                                    style = inputStyle,
                                    maxLines = if (expanded) 3 else 1,
                                )
                            } else {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(androidx.compose.ui.text.SpanStyle(color = placeholderColor)) {
                                            append("回复 @")
                                        }
                                        withStyle(androidx.compose.ui.text.SpanStyle(color = colors.primary)) {
                                            append(replyName)
                                        }
                                        withStyle(androidx.compose.ui.text.SpanStyle(color = placeholderColor)) {
                                            append("：")
                                        }
                                    },
                                    style = inputStyle,
                                    maxLines = if (expanded) 3 else 1,
                                )
                            }
                        }
                    },
                    inner = inner,
                )
            },
        )
    }
}