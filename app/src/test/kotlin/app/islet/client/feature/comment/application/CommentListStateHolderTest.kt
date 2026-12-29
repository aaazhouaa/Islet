package app.islet.client.feature.comment.application
import app.islet.client.core.common.*
import app.islet.client.core.domain.*
import app.islet.client.core.model.comment.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CommentListStateHolderTest {
    private val query = CommentQuery("oid", 17, 9)
    private fun item(id: Long) = CommentItem(id, "UP", "", "正文", 0, 0, 1, 0, false, false)
    private class Fake : CommentContentRepository {
        var load: suspend (CommentQuery, Int) -> Outcome<CommentPage> = { _, page -> Outcome.Success(CommentPage(emptyList(), page, true, 0)) }
        val requests = mutableListOf<Pair<CommentQuery, Int>>()
        val offsets = mutableListOf<String>()
        override suspend fun page(query: CommentQuery, page: Int, offset: String): Outcome<CommentPage> {
            requests += query to page; offsets += offset; return load(query, page)
        }
        override suspend fun post(post: CommentPost): Outcome<CommentPostResult?> = error("unused")
        override suspend fun like(query: CommentQuery, rpid: Long, liked: Boolean): Outcome<Unit> = error("unused")
        override suspend fun report(query: CommentQuery, rpid: Long): Outcome<Unit> = error("unused")
        override suspend fun delete(query: CommentQuery, rpid: Long): Outcome<Unit> = error("unused")
        override suspend fun block(mid: Long): Outcome<Unit> = error("unused")
    }
    @Test fun nextOffsetIsPassedOnLoadMoreAndClearedOnReset() = runBlocking {
        val fake = Fake().apply { load = { _, page ->
            Outcome.Success(CommentPage(listOf(item(page.toLong())), page, page >= 3, 99,
                nextOffset = if (page == 1) "cursor-1" else "cursor-$page"))
        } }
        val holder = CommentListStateHolder(fake, query)
        holder.reset(); holder.loadMore(); holder.loadMore()
        assertEquals(listOf("", "cursor-1", "cursor-2"), fake.offsets)
        holder.reset()
        assertEquals("", fake.offsets.last())
    }
    @Test fun paginationDeduplicatesAndRetainsServerTotal() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(
            if (page == 1) listOf(item(1)) else listOf(item(1), item(2)), page, page == 2, 99)) } }
        val holder = CommentListStateHolder(fake, query)
        holder.reset(); holder.loadMore()
        assertEquals(listOf(1L, 2L), holder.state.value.items.map { it.rpid })
        assertEquals(99, holder.state.value.total)
        assertTrue(holder.state.value.end)
        assertEquals(listOf(1, 2), fake.requests.map { it.second })
    }
    @Test fun sortingInvalidatesOlderResponse() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val fake = Fake().apply { load = { q, page ->
            if (q.sortHot) gate.await()
            Outcome.Success(CommentPage(listOf(item(if (q.sortHot) 1 else 2)), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query)
        val old = launch(start = CoroutineStart.UNDISPATCHED) { holder.reset() }
        holder.reset(query.copy(sortHot = false))
        gate.complete(Unit); old.join()
        assertEquals(2L, holder.state.value.items.single().rpid)
        assertFalse(holder.state.value.query.sortHot)
    }
    @Test fun switchingRootRejectsOldThreadResults() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val fake = Fake().apply { load = { q, page ->
            if (q.root == 1L) gate.await()
            Outcome.Success(CommentPage(listOf(item(q.root)), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query)
        val old = launch(start = CoroutineStart.UNDISPATCHED) { holder.reset(query.copy(root = 1)) }
        holder.reset(query.copy(root = 2))
        gate.complete(Unit); old.join()
        assertEquals(2L, holder.state.value.items.single().rpid)
    }
    @Test fun cancelledPaginationCanBeRetriedWithoutInventingError() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, false, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        fake.load = { _, _ -> awaitCancellation() }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.loadMore() }
        job.cancelAndJoin()
        assertFalse(holder.state.value.loadingMore)
        assertNull(holder.state.value.error)
        assertEquals(1, holder.state.value.page)
    }
    @Test fun failedPageKeepsVisibleRowsAndCursor() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, false, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        fake.load = { _, _ -> Outcome.Failure(AppError.Network("offline")) }
        holder.loadMore()
        assertEquals(1L, holder.state.value.items.single().rpid)
        assertEquals(1, holder.state.value.page)
        assertFalse(holder.state.value.loadingMore)
    }
    @Test fun sentCommentIsPinnedFirstUntilTheNextServerReload() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, true, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        holder.prependLocal(item(77))
        assertEquals(listOf(77L, 1L), holder.state.value.items.map { it.rpid })
        assertEquals(10, holder.state.value.total)
        holder.reload()
        assertEquals(listOf(1L), holder.state.value.items.map { it.rpid })
        assertEquals(9, holder.state.value.total)
    }

    @Test fun localPreviewReplyStaysInsideItsRootAndSurvivesPagination() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(
            if (page == 1) listOf(item(1), item(2)) else listOf(item(3)), page, false, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        val reply = item(77).copy(extras = item(77).extras.copy(parent = 1L))
        assertTrue(holder.addLocalPreviewReply(1L, reply))
        val root = holder.state.value.items.first { it.rpid == 1L }
        assertEquals(1, root.replyCount)
        assertEquals(listOf(77L), root.previewReplies.map { it.rpid })
        assertTrue(holder.state.value.items.first { it.rpid == 2L }.previewReplies.isEmpty())
        holder.loadMore()
        assertEquals(listOf(77L), holder.state.value.items.first { it.rpid == 1L }.previewReplies.map { it.rpid })
        holder.reload()
        assertTrue(holder.state.value.items.first { it.rpid == 1L }.previewReplies.isEmpty())
    }

    @Test fun previewAppendDeleteAndReloadKeepServerOrderAndCounts() = runBlocking {
        val root = item(1).copy(replyCount = 2, extras = item(1).extras.copy(previewReplies = listOf(item(11), item(12))))
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(
            if (page == 1) listOf(root) else listOf(root, item(2)), page, page == 2, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertTrue(holder.addLocalPreviewReply(1, item(13)))
        assertTrue(holder.addLocalPreviewReply(1, item(13)))
        assertEquals(listOf(11L, 12L, 13L), holder.state.value.items.first().previewReplies.map { it.rpid })
        assertEquals(3, holder.state.value.items.first().replyCount)
        holder.loadMore()
        assertEquals(listOf(11L, 12L, 13L), holder.state.value.items.first().previewReplies.map { it.rpid })
        assertTrue(holder.removePreviewReply(1, 12))
        assertFalse(holder.removePreviewReply(1, 12))
        assertFalse(holder.removePreviewReply(2, 13))
        assertEquals(listOf(11L, 13L), holder.state.value.items.first().previewReplies.map { it.rpid })
        assertEquals(2, holder.state.value.items.first().replyCount)
        holder.reload()
        assertEquals(listOf(11L, 12L), holder.state.value.items.first().previewReplies.map { it.rpid })
        assertEquals(2, holder.state.value.items.first().replyCount)
    }

    @Test fun missingRootRejectsLocalPreviewInsteadOfInventingOne() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, true, 1)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertFalse(holder.addLocalPreviewReply(999L, item(77)))
        assertEquals(listOf(1L), holder.state.value.items.map { it.rpid })
    }

    @Test fun likeProjectionUpdatesCollapsedPreviewAsWellAsTopLevel() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(
            listOf(item(1).let { it.copy(extras = it.extras.copy(previewReplies = listOf(item(2)))) }), page, true, 1)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        holder.applyLike(2, true, 8)
        assertTrue(holder.state.value.items.single().previewReplies.single().liked)
        assertEquals(8, holder.state.value.items.single().previewReplies.single().like)
    }

    @Test fun viewportCallbackReadsCurrentPageAndFlagsAcrossThreePages() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(page.toLong())), page, page == 3, 99)) } }
        val holder = CommentListStateHolder(fake, query)
        val viewport = { holder.shouldLoadMore(9, 10) }
        assertFalse(viewport()); holder.reset()
        assertFalse(holder.shouldLoadMore(8, 10)); assertTrue(viewport())
        holder.loadMore(); assertTrue(viewport())
        holder.loadMore(); assertFalse(viewport())
        assertEquals(listOf(1, 2, 3), fake.requests.map { it.second })
        assertEquals(listOf(1L, 2L, 3L), holder.state.value.items.map { it.rpid })
    }

    @Test fun viewportBusyAndCancelAreReadLiveIncludingOriginalZeroLayoutCountBoundary() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, false, 99)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertTrue(holder.shouldLoadMore(-1, 0))
        fake.load = { _, _ -> awaitCancellation() }
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.loadMore() }
        assertFalse(holder.shouldLoadMore(9, 10))
        job.cancelAndJoin(); assertTrue(holder.shouldLoadMore(9, 10))
    }

    @Test fun closedListRejectsLatePageAndAllFutureMutations() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val fake = Fake().apply { load = { _, page -> gate.await(); Outcome.Success(CommentPage(listOf(item(2)), page, false, 99)) } }
        val holder = CommentListStateHolder(fake, query)
        val old = launch(start = CoroutineStart.UNDISPATCHED) { holder.reload() }
        holder.close(); val closed = holder.state.value
        assertFalse(closed.loading); assertFalse(closed.loadingMore)
        gate.complete(Unit); old.join()
        holder.reset(query.copy(root = 8)); holder.reload(); holder.loadMore()
        holder.applyLike(2, true, 10); holder.remove(2); holder.close()
        assertEquals(closed, holder.state.value)
        assertFalse(holder.shouldLoadMore(9, 10)); assertEquals(1, fake.requests.size)
    }

    @Test fun closeDuringPaginationReleasesBusyAndRetainsVisibleRows() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(item(1)), page, false, 9)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        val gate = CompletableDeferred<Unit>()
        fake.load = { _, page -> gate.await(); Outcome.Success(CommentPage(listOf(item(2)), page, true, 9)) }
        val old = launch(start = CoroutineStart.UNDISPATCHED) { holder.loadMore() }
        holder.close(); val closed = holder.state.value
        assertFalse(closed.loadingMore); assertEquals(1, closed.page)
        gate.complete(Unit); old.join(); assertEquals(closed, holder.state.value)
    }

    @Test fun cancellationSwallowedByRepositoryCannotPublishPage() = runBlocking {
        val fake = Fake().apply { load = { _, page ->
            try { awaitCancellation() } catch (_: CancellationException) { }
            Outcome.Success(CommentPage(listOf(item(1)), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query)
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.reset() }
        job.cancelAndJoin()
        assertTrue(holder.state.value.items.isEmpty()); assertFalse(holder.state.value.loading)
    }

    private fun ai(id: Long) = CommentItem(id, "大肥鱼", "", "主人今天也在看呢", 0, 0, 1, 0, false, false)
    private val blockOn = { CommentAiBlockConfig(enabled = true, strength = STRENGTH_STANDARD) }

    @Test fun aiCommentsAreFilteredOutButPinnedOnesStay() = runBlocking {
        val pinned = ai(9).copy(isTop = true)
        val fake = Fake().apply { load = { _, page ->
            Outcome.Success(CommentPage(listOf(item(1), ai(2), pinned), page, true, 3))
        } }
        val holder = CommentListStateHolder(fake, query, blockOn); holder.reset()
        assertEquals(listOf(1L, 9L), holder.state.value.items.map { it.rpid })
        assertTrue(holder.state.value.end)
    }

    @Test fun fullyFilteredPageContinuesToTheNextOne() = runBlocking {
        val fake = Fake().apply { load = { _, page ->
            val rows = if (page < 3) listOf(ai(page.toLong()), ai(page.toLong() + 100)) else listOf(item(7))
            Outcome.Success(CommentPage(rows, page, page == 3, 40))
        } }
        val holder = CommentListStateHolder(fake, query, blockOn); holder.reset()
        assertEquals(listOf(7L), holder.state.value.items.map { it.rpid })
        assertEquals(3, holder.state.value.page)
        assertEquals(listOf(1, 2, 3), fake.requests.map { it.second })
    }

    @Test fun filteringStopsAfterBoundedSkipsInsteadOfPagingForever() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(ai(page.toLong())), page, false, 99)) } }
        val holder = CommentListStateHolder(fake, query, blockOn); holder.reset()
        assertTrue(holder.state.value.items.isEmpty())
        assertTrue(holder.state.value.end)
        assertEquals(4, fake.requests.size)
    }

    @Test fun missingReplyPreviewIsFetchedFromThreadFirstPage() = runBlocking {
        val root = item(1).copy(replyCount = 5)
        val fake = Fake().apply { load = { q, page ->
            if (q.root == 1L) Outcome.Success(CommentPage(
                listOf(item(11), item(12), item(13), item(14)), 1, false, 5))
            else Outcome.Success(CommentPage(listOf(root), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        val filled = holder.state.value.items.single()
        assertEquals(listOf(11L, 12L, 13L), filled.previewReplies.map { it.rpid })
        assertEquals(5, filled.replyCount)
        assertEquals(1L, fake.requests.last().first.root)
        assertTrue(fake.requests.last().first.sortHot)
    }

    @Test fun everyMissingPreviewOnThePageIsFilledNotJustFirstFew() = runBlocking {
        val roots = (1..8).map { item(it.toLong()).copy(replyCount = 1) }
        val fake = Fake().apply { load = { q, page ->
            if (q.root > 0L) Outcome.Success(CommentPage(listOf(item(100 + q.root)), 1, true, 1))
            else Outcome.Success(CommentPage(roots, page, true, 8))
        } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertEquals(8, holder.state.value.items.count { it.previewReplies.isNotEmpty() })
    }

    @Test fun singlePreviewIsFilledUpToTwoWhenMoreRepliesExist() = runBlocking {
        val root = item(1).copy(replyCount = 8, extras = item(1).extras.copy(previewReplies = listOf(item(11))))
        val fake = Fake().apply { load = { q, page ->
            if (q.root == 1L) Outcome.Success(CommentPage(listOf(item(11), item(12), item(13)), 1, false, 8))
            else Outcome.Success(CommentPage(listOf(root), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertEquals(listOf(11L, 12L, 13L), holder.state.value.items.single().previewReplies.map { it.rpid })
    }

    @Test fun completePreviewsAreNotRefetched() = runBlocking {
        val two = item(1).copy(replyCount = 2, extras = item(1).extras.copy(previewReplies = listOf(item(11), item(12))))
        val one = item(2).copy(replyCount = 1, extras = item(2).extras.copy(previewReplies = listOf(item(21))))
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(two, one), page, true, 2)) } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        assertTrue(fake.requests.none { it.first.root > 0L })
        assertEquals(listOf(11L, 12L), holder.state.value.items.first().previewReplies.map { it.rpid })
    }

    @Test fun listIsPublishedBeforePreviewFetchCompletes() = runBlocking {
        val root = item(1).copy(replyCount = 1)
        val gate = CompletableDeferred<Unit>()
        val fake = Fake().apply { load = { q, page ->
            if (q.root == 1L) {
                gate.await()
                Outcome.Success(CommentPage(listOf(item(11)), 1, true, 1))
            } else Outcome.Success(CommentPage(listOf(root), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query)
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.reset() }
        assertEquals(listOf(1L), holder.state.value.items.map { it.rpid })
        assertTrue(holder.state.value.items.single().previewReplies.isEmpty())
        gate.complete(Unit); job.join()
        assertEquals(listOf(11L), holder.state.value.items.single().previewReplies.map { it.rpid })
    }

    @Test fun failedPreviewFetchKeepsCommentWithoutPreview() = runBlocking {
        val root = item(1).copy(replyCount = 5)
        val fake = Fake().apply { load = { q, page ->
            if (q.root == 1L) Outcome.Failure(AppError.Network("offline"))
            else Outcome.Success(CommentPage(listOf(root), page, true, 1))
        } }
        val holder = CommentListStateHolder(fake, query); holder.reset()
        val kept = holder.state.value.items.single()
        assertTrue(kept.previewReplies.isEmpty())
        assertEquals(5, kept.replyCount)
    }

    @Test fun threadPageDoesNotFetchNestedPreviews() = runBlocking {
        val reply = item(2).copy(replyCount = 1)
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(listOf(reply), page, true, 1)) } }
        val holder = CommentListStateHolder(fake, query.copy(root = 1L)); holder.reset()
        assertEquals(listOf(1L), fake.requests.map { it.first.root })
        assertTrue(holder.state.value.items.single().previewReplies.isEmpty())
    }

    @Test fun blockSettingIsReadAtFetchTimeNotAtFactoryTime() = runBlocking {
        val fake = Fake().apply { load = { _, page -> Outcome.Success(CommentPage(
            if (page == 1) listOf(item(1)) else listOf(ai(2), item(3)), page, false, 9)) } }
        var config = CommentAiBlockConfig()
        val holder = CommentListStateHolder(fake, query) { config }
        holder.reset()
        config = CommentAiBlockConfig(enabled = true, strength = STRENGTH_STANDARD)
        holder.loadMore()
        assertEquals(listOf(1L, 3L), holder.state.value.items.map { it.rpid })
    }
}
