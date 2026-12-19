package app.islet.client.core.model.course

/** 课程（PUGV）详情：正文与课时列表。 */
data class CourseDetail(
    val seasonId: Long,
    val title: String,
    val subtitle: String = "",
    val cover: String = "",
    val brief: String = "",
    val releaseInfo: String = "",
    val epCount: Int = 0,
    val upMid: Long = 0L,
    val upName: String = "",
    val upFace: String = "",
    val upBrief: String = "",
    val episodes: List<CourseEpisode> = emptyList(),
)

data class CourseEpisode(
    val epId: Long,
    val aid: Long,
    val cid: Long,
    val index: Int,
    val title: String,
    val cover: String = "",
    val durationSec: Int = 0,
    val canView: Boolean = true,
    val previewToast: String = "",
)