package app.islet.client.core.domain

import app.islet.client.core.model.feed.FeedItem
import app.islet.client.core.model.video.VideoItem

/** 开启「屏蔽充电视频」后把充电专属条目整条移除；关闭时原样返回。 */
@JvmName("withoutChargeVideoItems")
fun List<VideoItem>.withoutChargeVideos(blocked: Boolean): List<VideoItem> =
    if (blocked) filterNot { it.isCharge } else this

@JvmName("withoutChargeFeedItems")
fun List<FeedItem>.withoutChargeVideos(blocked: Boolean): List<FeedItem> =
    if (blocked) filterNot { it.isCharge } else this
