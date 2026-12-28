package app.islet.client.infra.bili

import app.islet.client.core.domain.*

class BiliCommentContentRepository(private val backend: BiliBackend) : CommentContentRepository {
    override suspend fun page(query: CommentQuery, page: Int, offset: String) = biliOutcome {
        if (query.root > 0) backend.repliesByOid(query.oid, query.type, query.root, page, query.upMid, !query.sortHot)
        else backend.commentsMainByOid(
            query.oid, query.type, page, query.upMid,
            mode = if (query.sortHot) 3 else 2, offset = offset,
        )
    }
    override suspend fun post(post: CommentPost) = biliOutcome {
        backend.addCommentByOid(
            post.query.oid, post.query.type, post.text, post.root, post.parent,
            post.pictures, post.atNameToMid, post.syncToDynamic, post.query.upMid,
        )
    }
    override suspend fun like(query: CommentQuery, rpid: Long, liked: Boolean) = biliOutcome {
        backend.likeCommentByOid(query.oid, query.type, rpid, liked); Unit
    }
    override suspend fun report(query: CommentQuery, rpid: Long) = biliOutcome {
        backend.reportCommentByOid(query.oid, query.type, rpid); Unit
    }
    override suspend fun delete(query: CommentQuery, rpid: Long) = biliOutcome {
        backend.deleteCommentByOid(query.oid, query.type, rpid); Unit
    }
    override suspend fun block(mid: Long) = biliOutcome { backend.blockUser(mid); Unit }
}
