package com.nuvio.tv.ui.screens.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStartupRecoveryTest {
    @Test
    fun firstFrameTimeoutExceedsPlaybackConnectTimeout() {
        assertTrue(PlayerRuntimeController.FIRST_FRAME_TIMEOUT_MS > PlayerPlaybackNetworking.CONNECT_TIMEOUT_MS)
    }

    @Test
    fun permanentSourceAndFormatErrorsSkipRetries() {
        listOf(
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
        ).forEach { code ->
            val error = PlaybackException(null, null, code)
            assertFalse(error.errorCodeName, isRetryablePlaybackError(error))
        }
    }

    @Test
    fun transientIoErrorsStillRetry() {
        listOf(
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
        ).forEach { code ->
            val error = PlaybackException(null, null, code)
            assertTrue(error.errorCodeName, isRetryablePlaybackError(error))
        }
    }
}
