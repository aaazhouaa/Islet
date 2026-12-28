package app.islet.client.core.domain

import org.junit.Assert.*
import org.junit.Test

class PlaybackNetworkRecoveryPolicyTest {
    @Test fun transientNetworkFailuresRetryTwiceWithBackoff() {
        for (code in listOf("ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT")) {
            assertEquals(1000L, playbackNetworkRetryDelay(code, 0))
            assertEquals(3000L, playbackNetworkRetryDelay(code, 1))
            assertNull(playbackNetworkRetryDelay(code, 2))
        }
    }
    @Test fun httpAndCodecFailuresKeepOriginalRecoveryPath() {
        for (code in listOf("ERROR_CODE_IO_BAD_HTTP_STATUS", "ERROR_CODE_DECODING_FAILED", "unknown")) {
            assertNull(playbackNetworkRetryDelay(code, 0))
        }
    }

    @Test fun expiredPlayUrlDetectedOnlyForForbiddenHttpStatus() {
        assertTrue(isPlaybackSourceExpiredFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 403))
        assertTrue(isPlaybackSourceExpiredFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 410))
        assertFalse(isPlaybackSourceExpiredFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 404))
        assertFalse(isPlaybackSourceExpiredFailure("ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", 403))
        assertFalse(isPlaybackSourceExpiredFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", null))
    }

    @Test fun decodeAndParseFailuresRetryOnceBeforeSourceFallback() {
        assertEquals(600L, playbackDecodeRetryDelay("ERROR_CODE_DECODING_FAILED", null, 0))
        assertEquals(600L, playbackDecodeRetryDelay("ERROR_CODE_PARSING_CONTAINER_MALFORMED", null, 0))
        assertNull(playbackDecodeRetryDelay("ERROR_CODE_DECODING_FAILED", null, 1))
        for (code in listOf("ERROR_CODE_IO_BAD_HTTP_STATUS", "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", "unknown")) {
            assertNull(playbackDecodeRetryDelay(code, 404, 0))
        }
        assertNull(playbackDecodeRetryDelay("ERROR_CODE_IO_BAD_HTTP_STATUS", 403, 0))
    }
}
