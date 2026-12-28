package app.islet.client.feature.comment.application
import app.islet.client.core.common.Outcome
import app.islet.client.core.domain.CommentImageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal typealias CommentSender = suspend (String, String?) -> Boolean
internal data class CommentSendRequest(val text: String, val sender: CommentSender)
/** 一条带图评论最多带 9 张图（与 PiliPlus / 网页版一致）。 */
internal const val CommentComposerImageLimit = 9
internal data class CommentComposerUiState(
    val draft: String = "",
    val showEmoji: Boolean = false,
    val editing: Boolean = false,
    val sending: Boolean = false,
    val uploading: Boolean = false,
    /** 已选本地图片（content:// 地址），发送时才上传。 */
    val pendingImages: List<String> = emptyList(),
    val failed: Boolean = false,
    val syncToDynamic: Boolean = false,
    val showMentionPicker: Boolean = false,
    val mentions: Map<String, Long> = emptyMap(),
)

/** 页面实例拥有草稿；附件与发送使用旧入口的读取/清空顺序，不改成乐观草稿合并。 */
internal class CommentComposerStateHolder(private val images: CommentImageRepository) {
    private val mutable = MutableStateFlow(CommentComposerUiState())
    val state = mutable.asStateFlow()
    private var closed = false

    fun close() {
        closed = true
        mutable.update { it.copy(sending = false, uploading = false) }
    }
    fun setDraft(value: String) { if (!closed) mutable.update { it.copy(draft = value) } }
    fun appendEmoji(value: String) { if (!closed) mutable.update { it.copy(draft = it.draft + value) } }
    fun setEditing(value: Boolean) { if (!closed) mutable.update { it.copy(editing = value) } }
    fun showMentionPicker(show: Boolean) { if (!closed) mutable.update { it.copy(showMentionPicker = show) } }
    fun selectMention(name: String, mid: Long) {
        if (closed || name.isBlank() || mid <= 0) return
        mutable.update {
            it.copy(
                draft = it.draft + "@$name ", mentions = it.mentions + (name to mid),
                showMentionPicker = false, showEmoji = false,
            )
        }
    }
    fun toggleSyncToDynamic() { if (!closed) mutable.update { it.copy(syncToDynamic = !it.syncToDynamic) } }
    fun toggleEmoji() { if (!closed) mutable.update { it.copy(showEmoji = !it.showEmoji, editing = true) } }

    /**
     * 按「回复对象」记住草稿（issue #144）：同一个视频里给 A 打了一半的话，
     * 走开去回复 B、再回来找 A，输入框要把上次对 A 写的内容捞回来。
     */
    private val drafts = mutableMapOf<String, Pair<String, Map<String, Long>>>()
    private var activeKey: String? = "root"
    /** 图片被移除/收起后递增：在途上传的结果作废，不能把图片塞回来。 */
    private var imageGeneration = 0

    fun bindTarget(key: String) {
        if (closed || activeKey == key) return
        activeKey?.let { drafts[it] = mutable.value.draft to mutable.value.mentions }
        activeKey = key
        val saved = drafts[key]
        mutable.update {
            it.copy(
                draft = saved?.first.orEmpty(), mentions = saved?.second.orEmpty(),
                syncToDynamic = false, showMentionPicker = false,
            )
        }
        // 图片只能挂在根评论上（B 站不支持楼中楼带图）：切到回复某人时把图片一起丢掉。
        if (key != "root") clearImages()
    }

    /** 退出输入栏：先把当前草稿记在它对应的回复对象下面，再把界面状态清干净。 */
    fun saveAndDetach() {
        if (closed) return
        activeKey?.let { drafts[it] = mutable.value.draft to mutable.value.mentions }
        imageGeneration++
        mutable.update {
            it.copy(
                showEmoji = false, editing = false,
                pendingImages = emptyList(),
                uploading = false, failed = false, syncToDynamic = false, showMentionPicker = false,
            )
        }
    }

    /** 发送成功：这份草稿已经用掉，不能下次再被捞回来。 */
    private fun forgetActiveDraft() {
        activeKey?.let { drafts.remove(it) }
    }

    /**
     * 整体退出输入：草稿、图片、表情面板、编辑态一起清掉。
     * 退出后再打开不应该「记得」上一次的内容和回复对象（issue #144）。
     */
    fun reset() {
        if (closed) return
        saveAndDetach()
        drafts.clear()
        activeKey = "root"
        mutable.update { it.copy(draft = "", mentions = emptyMap()) }
    }

    fun dismiss(onDismissEditor: () -> Unit, onClearTarget: () -> Unit) {
        if (closed) return
        mutable.update { it.copy(showEmoji = false, editing = false, syncToDynamic = false, showMentionPicker = false) }
        onDismissEditor()
        // 焦点/IME 的同步回调可能刚提交文本，沿用原入口在收键盘后判断草稿的时机。
        val current = mutable.value
        if (current.draft.isBlank() && current.pendingImages.isEmpty()) onClearTarget()
    }

    /** 追加选中的本地图片（最多 [CommentComposerImageLimit] 张）；发送/上传期间不接受改动。 */
    fun selectImages(references: List<String>): Boolean {
        val current = mutable.value
        if (closed || current.sending || current.uploading || references.isEmpty()) return false
        val merged = (current.pendingImages + references).distinct().take(CommentComposerImageLimit)
        if (merged == current.pendingImages) return false
        mutable.update { it.copy(pendingImages = merged, failed = false) }
        return true
    }

    /** 移除第 [index] 张已选图片。 */
    fun removeImage(index: Int) {
        if (closed || mutable.value.sending || mutable.value.uploading) return
        val current = mutable.value.pendingImages
        if (index !in current.indices) return
        imageGeneration++
        mutable.update { it.copy(pendingImages = current.filterIndexed { i, _ -> i != index }) }
    }

    private fun clearImages() {
        if (closed) return
        imageGeneration++
        mutable.update { it.copy(pendingImages = emptyList(), uploading = false, failed = false) }
    }

    fun beginSend(sender: () -> CommentSender?): CommentSendRequest? {
        val current = mutable.value
        val value = current.draft.trim()
        if (closed || (value.isEmpty() && current.pendingImages.isEmpty()) || current.sending || current.uploading) return null
        val selected = sender()
        if (selected == null) {
            mutable.update { it.copy(failed = true) }
            return null
        }
        mutable.update { it.copy(sending = true, failed = false) }
        return CommentSendRequest(value, selected)
    }

    suspend fun send(request: CommentSendRequest): Boolean {
        if (closed) return false
        try {
            val references = mutable.value.pendingImages
            val generation = imageGeneration
            val pictures = if (references.isEmpty()) null else uploadAll(references, generation) ?: return false
            val ok = try {
                request.sender(request.text, pictures)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                false
            }
            currentCoroutineContext().ensureActive()
            if (closed) return false
            mutable.update { it.copy(sending = false) }
            if (ok) {
                forgetActiveDraft()
                mutable.update {
                    it.copy(
                        draft = "", pendingImages = emptyList(),
                        mentions = emptyMap(), syncToDynamic = false, showMentionPicker = false,
                    )
                }
            } else mutable.update { it.copy(failed = true) }
            return ok
        } finally {
            if (!closed) mutable.update { it.copy(sending = false, uploading = false) }
        }
    }

    /** 发送前上传全部待发图片；失败返回 null（保留图片可重试），取消继续传播。 */
    private suspend fun uploadAll(references: List<String>, generation: Int): String? {
        mutable.update { it.copy(uploading = true) }
        val result = try {
            images.upload(references)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
        currentCoroutineContext().ensureActive()
        if (closed) return null
        mutable.update { it.copy(uploading = false) }
        if (generation != imageGeneration) return null
        val payload = (result as? Outcome.Success)?.value
        if (payload == null) {
            mutable.update { it.copy(failed = true) }
            return null
        }
        return payload
    }
}
