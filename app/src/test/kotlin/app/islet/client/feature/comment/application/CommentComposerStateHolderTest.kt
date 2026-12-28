package app.islet.client.feature.comment.application
import app.islet.client.core.common.*
import app.islet.client.core.domain.CommentImageRepository
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class CommentComposerStateHolderTest {
    private class Images : CommentImageRepository {
        val calls = mutableListOf<List<String>>()
        var action: suspend (List<String>) -> Outcome<String?> = { Outcome.Success("pictures:${it.joinToString("+")}") }
        override suspend fun upload(references: List<String>): Outcome<String?> {
            calls += references
            return action(references)
        }
    }

    @Test fun mentionsFollowReplyDraftAndClearAfterSending() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        holder.bindTarget("a")
        holder.selectMention("测试用户", 42L)
        holder.toggleSyncToDynamic()
        holder.bindTarget("b")
        assertFalse(holder.state.value.syncToDynamic)
        assertTrue(holder.state.value.mentions.isEmpty())
        holder.bindTarget("a")
        assertEquals("@测试用户 ", holder.state.value.draft)
        assertEquals(mapOf("测试用户" to 42L), holder.state.value.mentions)
        holder.toggleSyncToDynamic()
        val request = holder.beginSend { { _, _ -> true } }!!
        assertTrue(holder.send(request))
        assertFalse(holder.state.value.syncToDynamic)
        assertTrue(holder.state.value.mentions.isEmpty())
    }

    @Test fun emptyDraftDoesNotReadSenderAndMissingSenderMarksFailure() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        assertNull(holder.beginSend { error("空输入不能读取发送器") })
        holder.setDraft("text")
        assertNull(holder.beginSend { null })
        assertTrue(holder.state.value.failed); assertFalse(holder.state.value.sending)
        assertEquals("text", holder.state.value.draft)
    }

    @Test fun sendUploadsPendingImagesTogetherAndPassesPayload() = runBlocking {
        val images = Images(); val holder = CommentComposerStateHolder(images)
        assertTrue(holder.selectImages(listOf("one", "two")))
        val sent = mutableListOf<Pair<String, String?>>()
        val request = holder.beginSend { { text, pictures -> sent += text to pictures; true } }!!
        assertTrue(holder.send(request))
        assertEquals(listOf(listOf("one", "two")), images.calls)
        assertEquals(listOf("" to "pictures:one+two"), sent)
        assertTrue(holder.state.value.pendingImages.isEmpty())
        assertFalse(holder.state.value.sending); assertFalse(holder.state.value.uploading)
    }

    @Test fun sendCapturesTrimmedTextAndSenderButReadsImagesAtExecution() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        holder.selectImages(listOf("one")); holder.setDraft("  old text  ")
        val sent = mutableListOf<Pair<String, String?>>()
        val request = holder.beginSend { { text, pictures -> sent += text to pictures; true } }!!
        assertTrue(holder.state.value.sending)
        assertNull(holder.beginSend { error("发送中不能重复读取发送器") })
        holder.setDraft("new draft")
        assertFalse(holder.selectImages(listOf("two")))
        assertTrue(holder.send(request))
        assertEquals(listOf("old text" to "pictures:one"), sent)
        assertEquals("", holder.state.value.draft)
        assertTrue(holder.state.value.pendingImages.isEmpty())
    }

    @Test fun successfulSendUnconditionallyClearsDraftEditedWhileWaiting() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.setDraft("one")
        val gate = CompletableDeferred<Boolean>()
        val request = holder.beginSend { { _, _ -> gate.await() } }!!
        val job = async(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        holder.setDraft("edited during send"); gate.complete(true)
        assertTrue(job.await()); assertEquals("", holder.state.value.draft)
        assertFalse(holder.state.value.sending)
    }

    @Test fun falseOrThrownSendKeepsOriginalDraftAndImagesForRetry() = runBlocking {
        for (throws in listOf(false, true)) {
            val holder = CommentComposerStateHolder(Images())
            holder.selectImages(listOf("one")); holder.setDraft("  draft  ")
            val request = holder.beginSend { { _, _ -> if (throws) error("offline") else false } }!!
            assertFalse(holder.send(request)); assertEquals("  draft  ", holder.state.value.draft)
            assertEquals(listOf("one"), holder.state.value.pendingImages)
            assertTrue(holder.state.value.failed); assertFalse(holder.state.value.sending)
            assertNotNull(holder.beginSend { { _, _ -> true } })
            assertFalse(holder.state.value.failed)
        }
    }

    @Test fun failedImageUploadKeepsImagesMarksFailureAndSkipsSender() = runBlocking {
        for (result in listOf(Outcome.Success(null), Outcome.Failure(AppError.Network("offline")))) {
            val images = Images(); images.action = { result }
            val holder = CommentComposerStateHolder(images); holder.selectImages(listOf("one"))
            var senderCalled = false
            val request = holder.beginSend { { _, _ -> senderCalled = true; true } }!!
            assertFalse(holder.send(request))
            assertFalse(senderCalled)
            assertEquals(listOf("one"), holder.state.value.pendingImages)
            assertFalse(holder.state.value.uploading); assertTrue(holder.state.value.failed)
            assertFalse(holder.state.value.sending)
            images.action = { Outcome.Success("pictures:one") }
            val retry = holder.beginSend { { _, pictures -> pictures == "pictures:one" } }!!
            assertTrue(holder.send(retry))
            assertTrue(holder.state.value.pendingImages.isEmpty())
        }
    }

    @Test fun emptyEncodedPictureValueRemainsANonNullAttachment() = runBlocking {
        val images = Images(); images.action = { Outcome.Success("") }
        val holder = CommentComposerStateHolder(images); holder.selectImages(listOf("one"))
        val request = holder.beginSend { { text, pictures -> text.isEmpty() && pictures == "" } }!!
        assertTrue(holder.send(request))
    }

    @Test fun selectImagesCapsAtLimitAndDeduplicates() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        assertTrue(holder.selectImages((1..6).map { "img$it" }))
        assertTrue(holder.selectImages((7..12).map { "img$it" }))
        assertEquals((1..CommentComposerImageLimit).map { "img$it" }, holder.state.value.pendingImages)
        assertFalse(holder.selectImages(listOf("img1")))
    }

    @Test fun removeImageDropsOneAndIgnoresOutOfRange() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        holder.selectImages(listOf("one", "two", "three"))
        holder.removeImage(1)
        assertEquals(listOf("one", "three"), holder.state.value.pendingImages)
        holder.removeImage(9)
        assertEquals(listOf("one", "three"), holder.state.value.pendingImages)
    }

    @Test fun uploadInFlightBlocksImageEditsAndReportsUploading() = runBlocking {
        val gate = CompletableDeferred<Outcome<String?>>()
        val images = Images(); images.action = { gate.await() }
        val holder = CommentComposerStateHolder(images); holder.selectImages(listOf("one"))
        val request = holder.beginSend { { _, _ -> true } }!!
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        assertTrue(holder.state.value.uploading); assertTrue(holder.state.value.sending)
        holder.removeImage(0)
        assertFalse(holder.selectImages(listOf("two")))
        assertEquals(listOf("one"), holder.state.value.pendingImages)
        gate.complete(Outcome.Success("pictures:one")); job.join()
        assertTrue(holder.state.value.pendingImages.isEmpty())
        assertFalse(holder.state.value.uploading)
    }

    @Test fun uploadCancellationReleasesBusyWithoutFailure() = runBlocking {
        val gate = CompletableDeferred<Outcome<String?>>()
        val images = Images(); images.action = { gate.await() }
        val holder = CommentComposerStateHolder(images); holder.selectImages(listOf("one"))
        val request = holder.beginSend { { _, _ -> true } }!!
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        job.cancelAndJoin()
        assertFalse(holder.state.value.sending); assertFalse(holder.state.value.uploading)
        assertFalse(holder.state.value.failed)
        assertEquals(listOf("one"), holder.state.value.pendingImages)
        assertNotNull(holder.beginSend { { _, _ -> true } })
    }

    @Test fun cancellationPropagatesAndReleasesSendingWithoutShowingFailure() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.setDraft("draft")
        val gate = CompletableDeferred<Boolean>()
        val request = holder.beginSend { { _, _ -> gate.await() } }!!
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        job.cancelAndJoin(); assertTrue(job.isCancelled)
        assertFalse(holder.state.value.sending); assertFalse(holder.state.value.failed)
        assertEquals("draft", holder.state.value.draft)
        assertNotNull(holder.beginSend { { _, _ -> true } })
    }

    @Test fun blankDismissWithImageKeepsTargetAndImages() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.selectImages(listOf("one"))
        holder.setDraft("draft"); assertNull(holder.beginSend { null })
        holder.setDraft("  "); holder.toggleEmoji()
        val order = mutableListOf<String>()
        holder.dismiss({
            assertFalse(holder.state.value.showEmoji); assertFalse(holder.state.value.editing)
            order += "platform"
        }, {
            assertEquals(listOf("one"), holder.state.value.pendingImages)
            order += "target"
        })
        assertEquals(listOf("platform"), order)
        assertEquals(listOf("one"), holder.state.value.pendingImages)
        assertTrue(holder.state.value.failed)
    }

    @Test fun nonBlankDismissKeepsDraftTargetAndImages() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.selectImages(listOf("one"))
        holder.setDraft("draft"); holder.toggleEmoji()
        holder.dismiss({}, { error("有草稿时不能清回复目标") })
        assertEquals("draft", holder.state.value.draft)
        assertEquals(listOf("one"), holder.state.value.pendingImages)
        assertFalse(holder.state.value.showEmoji); assertFalse(holder.state.value.editing)
    }

    @Test fun dismissReadsDraftAfterSynchronousImeCommit() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.selectImages(listOf("one"))
        holder.dismiss({ holder.setDraft("IME committed") }, { error("刚提交的草稿要保留") })
        assertEquals("IME committed", holder.state.value.draft)
        assertEquals(listOf("one"), holder.state.value.pendingImages)
    }

    @Test fun switchingToReplyTargetDropsImagesButKeepsRootDraft() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        holder.setDraft("根评论草稿"); holder.selectImages(listOf("one"))
        holder.bindTarget("100:100:42")
        assertTrue(holder.state.value.pendingImages.isEmpty())
        assertEquals("", holder.state.value.draft)
        holder.bindTarget("root")
        assertEquals("根评论草稿", holder.state.value.draft)
        assertTrue(holder.state.value.pendingImages.isEmpty())
    }

    @Test fun saveAndDetachDropsImages() = runBlocking {
        val holder = CommentComposerStateHolder(Images())
        holder.selectImages(listOf("one")); holder.saveAndDetach()
        assertTrue(holder.state.value.pendingImages.isEmpty())
    }

    @Test fun closedComposerRejectsLateUploadAndFutureUiOrNetworkEvents() = runBlocking {
        val gate = CompletableDeferred<Outcome<String?>>()
        val images = Images(); images.action = { gate.await() }
        val holder = CommentComposerStateHolder(images); holder.selectImages(listOf("one"))
        val request = holder.beginSend { { _, _ -> true } }!!
        val job = launch(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        holder.close(); val closed = holder.state.value
        gate.complete(Outcome.Success("pictures:late")); job.join()
        holder.setDraft("late"); holder.appendEmoji("emoji"); holder.setEditing(true); holder.toggleEmoji()
        assertFalse(holder.selectImages(listOf("two"))); holder.removeImage(0)
        holder.dismiss({ error("已退出不能操作 UI") }, { error("已退出不能清目标") })
        assertNull(holder.beginSend { error("已退出不能读取发送器") })
        assertEquals(closed, holder.state.value); assertEquals(listOf(listOf("one")), images.calls)
    }

    @Test fun closedComposerSuppressesSuccessfulSendAndPreservesClosedSnapshot() = runBlocking {
        val holder = CommentComposerStateHolder(Images()); holder.setDraft("draft")
        val gate = CompletableDeferred<Boolean>()
        val request = holder.beginSend { { _, _ -> gate.await() } }!!
        val job = async(start = CoroutineStart.UNDISPATCHED) { holder.send(request) }
        holder.close(); val closed = holder.state.value
        gate.complete(true); assertFalse(job.await()); assertEquals(closed, holder.state.value)
        assertFalse(holder.send(request))
    }
}
