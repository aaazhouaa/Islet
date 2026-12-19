package app.islet.client

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import app.islet.client.presentation.vote.VoteContent

/** 动态/评论里的投票：原生选项与参与，关闭后回到原页面。 */
class VoteActivity : IsletActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyEdgeToEdge()
        val voteId = intent.getLongExtra(EXTRA_VOTE_ID, 0L)
        if (voteId <= 0L) {
            finish()
            return
        }
        setContent { VoteContent(voteId = voteId, onBack = { finish() }) }
    }

    companion object {
        const val EXTRA_VOTE_ID = "app.islet.client.VOTE_ID"

        fun open(context: Context, voteId: Long) {
            if (voteId <= 0L) return
            context.startActivity(
                Intent(context, VoteActivity::class.java).putExtra(EXTRA_VOTE_ID, voteId),
            )
        }
    }
}