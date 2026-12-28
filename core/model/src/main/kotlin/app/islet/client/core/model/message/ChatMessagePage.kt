package app.islet.client.core.model.message

data class ChatMessagePage(val items: List<ChatMessage>, val next: Long?, val emotes: Map<String, String> = emptyMap(),
    /** 与 [emotes] 同键的尺寸（e_infos.size）；大表情靠它按大号显示。 */
    val emoteSizes: Map<String, Int> = emptyMap())
