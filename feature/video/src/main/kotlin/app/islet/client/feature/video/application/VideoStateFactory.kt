package app.islet.client.feature.video.application

import app.islet.client.core.common.AppError
import app.islet.client.core.common.Outcome
import app.islet.client.core.domain.*
import app.islet.client.core.model.video.VideoItem

/** 仓储由组装壳提供；每次创建独立页面控制器，不保存页面或平台对象。 */
class VideoStateFactory(
    private val entries: VideoEntryRepository,
    private val videos: VideoRepository,
    private val playback: VideoPlaybackRepository,
    private val metadata: VideoMetadataRepository,
    private val actions: VideoActionsRepository,
    private val history: PlaybackHistoryRepository,
    private val sponsors: SponsorRepository,
    private val chargeVideoBlocked: () -> Boolean = { false },
) {
    fun entry(snapshot: VideoItem?) = VideoEntryStateHolder(entries, snapshot)
    /** 连播前确认队列里的下一条还能取到详情（已删除/私密/充电专属会失败），避免开出一个空视频页。 */
    suspend fun playableError(bvid: String): AppError? =
        (videos.videoDetail(bvid) as? Outcome.Failure)?.error
    fun detail(related: List<VideoItem>) = VideoDetailStateHolder(videos, related, playback, chargeVideoBlocked)
    fun interaction() = VideoInteractionStateHolder(actions)
    fun metadata() = VideoMetadataStateHolder(metadata)
    fun tracking() = PlaybackTrackingStateHolder(history, sponsors)
}
