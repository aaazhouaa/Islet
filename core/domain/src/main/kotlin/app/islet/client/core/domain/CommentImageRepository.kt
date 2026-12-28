package app.islet.client.core.domain

import app.islet.client.core.common.Outcome

interface CommentImageRepository {
    /** 按顺序上传一组本地图片，返回可直接作为 pictures 字段的 JSON 数组；任一张失败返回 null。 */
    suspend fun upload(references: List<String>): Outcome<String?>
}
