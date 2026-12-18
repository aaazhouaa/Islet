package app.islet.client.playback

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import java.lang.ref.WeakReference

/** 进程内存活的应用内页面：进入小窗前要把同一任务里的其它页面结束掉。 */
internal object LiveActivities {
    private val activities = mutableListOf<WeakReference<Activity>>()

    fun add(activity: Activity) {
        activities.removeAll { it.get() == null || it.get() === activity }
        activities.add(WeakReference(activity))
    }

    fun remove(activity: Activity) {
        activities.removeAll { it.get() == null || it.get() === activity }
    }

    /** 结束同一任务里除 [keep] 以外的页面。 */
    fun finishOthersInTask(taskId: Int, keep: Activity) {
        activities.mapNotNull { it.get() }
            .filter { it !== keep && it.taskId == taskId && !it.isFinishing }
            .forEach { page -> runCatching { page.finish() } }
    }

    /** 除 [keep] 外是否还有未结束的应用内页面。 */
    fun hasOtherActivePage(keep: Activity): Boolean = activities.any { ref ->
        val page = ref.get()
        page != null && page !== keep && !page.isFinishing && !page.isDestroyed
    }
}

/**
 * 进入系统小窗。
 *
 * 视频页和首页等页面同在一个任务里。任务里还有别的未结束页面时，系统会把视频页搬进
 * 一个新的 pinned 子任务，原任务（首页）留在最近任务里，小窗旁边就多一张应用卡片。
 * 先把同任务的其它页面结束掉，任务里只剩视频页，系统就会把整个任务切成 pinned；
 * pinned 任务不进最近任务，与 PiliPlus「小窗就是应用本身」一致。
 *
 * `finish()` 是同步打到系统服务端的（ActivityRecord 当场置 finishing），所以紧接着的
 * enterPictureInPictureMode 看到的就是只有视频页的任务，不需要等页面真正销毁。
 * 系统若仍按多页面处理，行为只是退回改动前（多一张卡片），不会影响小窗本身。
 */
internal fun Activity.enterPictureInPictureAloneInTask(params: PictureInPictureParams): Boolean {
    if (isInPictureInPictureMode) return true
    // 不支持画中画的设备直接失败：不能为了进小窗先把同任务的页面结束掉。
    if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
    LiveActivities.finishOthersInTask(taskId, this)
    return runCatching { enterPictureInPictureMode(params) }.getOrDefault(false)
}