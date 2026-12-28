package app.islet.client

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.presentation.course.CourseContent

/** 课程（PUGV）：季详情 + 课时列表；点课时进视频页播放（详情/播放/评论都走课程接口）。 */
class CourseActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val seasonId = intent.getLongExtra(EXTRA_SEASON_ID, 0L)
        val epId = intent.getLongExtra(EXTRA_EP_ID, 0L)
        if (seasonId <= 0L && epId <= 0L) {
            finish()
            return
        }
        setContent {
            app.islet.client.ui.PhotoViewerRoot(animationsEnabled = AppGraph.settings.animationsEnabled) {
                CourseContent(seasonId = seasonId, epId = epId, onBack = { finish() })
            }
        }
    }

    companion object {
        const val EXTRA_SEASON_ID = "app.islet.client.COURSE_SEASON_ID"
        const val EXTRA_EP_ID = "app.islet.client.COURSE_EP_ID"

        fun open(context: Context, seasonId: Long, epId: Long = 0L) {
            if (seasonId <= 0L && epId <= 0L) return
            context.startActivity(
                Intent(context, CourseActivity::class.java)
                    .putExtra(EXTRA_SEASON_ID, seasonId)
                    .putExtra(EXTRA_EP_ID, epId),
            )
        }
    }
}