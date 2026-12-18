package app.islet.client.ui
import app.islet.client.core.model.comment.CommentExtras
import app.islet.client.core.model.comment.CommentItem
import org.junit.Assert.assertEquals
import org.junit.Test

class CommentThreadMergeTest {
    private fun reply(id: Long, parent: Long) = CommentItem(
        rpid = id, uname = "u$id", avatar = "", message = "m$id", like = 0, ctime = 0, level = 0,
        replyCount = 0, isUp = false, isTop = false, extras = CommentExtras(parent = parent),
    )

    @Test fun localReplyGoesDirectlyBelowTheReplyItAnswers() {
        val merged = mergeThreadReplies(
            server = listOf(reply(2, 1), reply(3, 1)),
            local = listOf(reply(55, 2)),
            deleted = emptySet(),
        )
        assertEquals(listOf(2L, 55L, 3L), merged.map { it.rpid })
    }

    @Test fun replyToRootIsAppendedToTheEnd() {
        val merged = mergeThreadReplies(
            server = listOf(reply(2, 1), reply(3, 1)),
            local = listOf(reply(55, 1)),
            deleted = emptySet(),
        )
        assertEquals(listOf(2L, 3L, 55L), merged.map { it.rpid })
    }

    @Test fun multipleLocalRepliesKeepParentOrdering() {
        val merged = mergeThreadReplies(
            server = listOf(reply(2, 1)),
            local = listOf(reply(55, 2), reply(56, 55)),
            deleted = emptySet(),
        )
        assertEquals(listOf(2L, 55L, 56L), merged.map { it.rpid })
    }

    @Test fun deletedRowsDisappearAndServerCopyOfLocalIsNotDuplicated() {
        val merged = mergeThreadReplies(
            server = listOf(reply(2, 1), reply(3, 1)),
            local = listOf(reply(3, 1), reply(55, 1)),
            deleted = setOf(55L),
        )
        assertEquals(listOf(2L, 3L), merged.map { it.rpid })
    }

    private fun chained(id: Long, parent: Long, root: Long = 1L, dialog: Long = 0L) = CommentItem(
        rpid = id, uname = "u$id", avatar = "", message = "m$id", like = 0, ctime = 0, level = 0,
        replyCount = 0, isUp = false, isTop = false, extras = CommentExtras(parent = parent, root = root, dialog = dialog),
    )

    @Test fun dialogueRepliesGroupsTheWholeDialogEvenWhenTheParentIsNotLoaded() {
        // 回归：4 的 parent=99 不在列表里，按 dialog 仍能拉出锚点和兄弟。
        val replies = listOf(
            chained(2, 1, dialog = 2), chained(3, 2, dialog = 2), chained(4, 99, dialog = 2), chained(5, 1, dialog = 5),
        )
        val chain = dialogueReplies(replies, replies.first { it.rpid == 4L })
        assertEquals(listOf(2L, 3L, 4L), chain.map { it.rpid })
    }

    @Test fun dialogueRepliesFallsBackToParentWalkWhenDialogIsMissing() {
        val replies = listOf(chained(2, 1), chained(3, 2), chained(4, 3), chained(5, 1), chained(6, 5))
        val chain = dialogueReplies(replies, replies.first { it.rpid == 4L })
        assertEquals(listOf(2L, 3L, 4L), chain.map { it.rpid })
    }

    @Test fun dialogueRepliesKeepsOtherDialogsOut() {
        val replies = listOf(
            chained(2, 1, dialog = 2), chained(3, 2, dialog = 2), chained(5, 1, dialog = 5), chained(6, 5, dialog = 5),
        )
        val chain = dialogueReplies(replies, replies.first { it.rpid == 3L })
        assertEquals(listOf(2L, 3L), chain.map { it.rpid })
    }

    @Test fun dialogueRepliesKeepsTheTargetWhenNothingElseOfTheDialogIsLoaded() {
        val replies = listOf(chained(2, 1), chained(4, 3))
        val chain = dialogueReplies(replies, replies.first { it.rpid == 4L })
        assertEquals(listOf(4L), chain.map { it.rpid })
    }

    @Test fun dialogueRepliesGroupsDescendantsOfTheSameMissingAnchor() {
        // dialog 缺失且父级不在列表时，该父级就是锚点，同锚点的兄弟要一起出现。
        val replies = listOf(chained(4, 3), chained(6, 3), chained(5, 1))
        val chain = dialogueReplies(replies, replies.first { it.rpid == 6L })
        assertEquals(listOf(4L, 6L), chain.map { it.rpid })
    }
}
