package app.islet.client.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackFailureKindTest {
    @Test fun expiredSourceOnlyForForbiddenHttpStatus() {
        assertEquals(PlaybackFailureKind.ExpiredSource,
            classifyPlaybackFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 403))
        assertEquals(PlaybackFailureKind.ExpiredSource,
            classifyPlaybackFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 410))
        assertEquals(PlaybackFailureKind.HttpStatus,
            classifyPlaybackFailure("ERROR_CODE_IO_BAD_HTTP_STATUS", 404))
    }

    @Test fun transientNetworkFailures() {
        assertEquals(PlaybackFailureKind.Network,
            classifyPlaybackFailure("ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", null))
        assertEquals(PlaybackFailureKind.Network,
            classifyPlaybackFailure("ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT", null))
    }

    @Test fun decodingAndParsingFailures() {
        assertEquals(PlaybackFailureKind.Decoding, classifyPlaybackFailure("ERROR_CODE_DECODING_FAILED", null))
        assertEquals(PlaybackFailureKind.Parsing, classifyPlaybackFailure("ERROR_CODE_PARSING_CONTAINER_MALFORMED", null))
    }

    @Test fun otherIoAndUnknown() {
        assertEquals(PlaybackFailureKind.SourceMissing, classifyPlaybackFailure("ERROR_CODE_IO_FILE_NOT_FOUND", null))
        assertEquals(PlaybackFailureKind.Io, classifyPlaybackFailure("ERROR_CODE_IO_UNSPECIFIED", null))
        assertEquals(PlaybackFailureKind.Unknown, classifyPlaybackFailure("ERROR_CODE_UNSPECIFIED", null))
        assertEquals(PlaybackFailureKind.Unknown, classifyPlaybackFailure("weird", null))
    }
}
