package app.islet.client.feature.vote.application

import app.islet.client.core.common.Outcome
import app.islet.client.core.common.messageOr
import app.islet.client.core.domain.VoteRepository
import app.islet.client.core.model.vote.VoteInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class VoteUiState(
    val info: VoteInfo? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val selected: Set<Int> = emptySet(),
    val submitting: Boolean = false,
    val actionError: String? = null,
)

internal class VoteStateHolder(private val repository: VoteRepository, private val voteId: Long) {
    private val mutable = MutableStateFlow(VoteUiState())
    val state = mutable.asStateFlow()
    private var closed = false
    private var revision = 0

    fun close() {
        closed = true
        revision++
    }

    suspend fun load() {
        if (closed) return
        val ticket = ++revision
        mutable.value = mutable.value.copy(loading = true, error = null, actionError = null)
        val result = repository.detail(voteId)
        if (closed || ticket != revision) return
        mutable.value = when (result) {
            is Outcome.Success -> VoteUiState(
                info = result.value,
                selected = result.value.myVotes,
            )
            is Outcome.Failure -> VoteUiState(error = result.error.messageOr("投票加载失败"))
        }
    }

    /** 单选替换上一项；多选最多 [VoteInfo.choiceCnt] 项。 */
    fun toggle(optIdx: Int) {
        val current = mutable.value
        val info = current.info ?: return
        if (current.submitting || info.myVotes.isNotEmpty()) return
        val selected = when {
            info.choiceCnt <= 1 -> setOf(optIdx)
            optIdx in current.selected -> current.selected - optIdx
            current.selected.size >= info.choiceCnt -> current.selected
            else -> current.selected + optIdx
        }
        mutable.value = current.copy(selected = selected, actionError = null)
    }

    suspend fun submit() {
        val current = mutable.value
        val info = current.info ?: return
        if (current.submitting || current.selected.isEmpty() || info.myVotes.isNotEmpty()) return
        mutable.value = current.copy(submitting = true, actionError = null)
        val result = repository.submit(voteId, current.selected.sorted())
        if (closed) return
        mutable.value = when (result) {
            is Outcome.Success -> current.copy(
                info = if (result.value.myVotes.isEmpty()) {
                    result.value.copy(myVotes = current.selected)
                } else result.value,
                submitting = false,
                selected = current.selected,
            )
            is Outcome.Failure -> current.copy(
                submitting = false,
                actionError = result.error.messageOr("投票失败"),
            )
        }
    }
}