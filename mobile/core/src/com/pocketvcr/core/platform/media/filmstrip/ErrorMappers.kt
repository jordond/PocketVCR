package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError

// Android takes a codec back from an app when another needs it. media3 has a code for that in playback, its
// PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED, but an export says it only in the message. A call on
// the codec after it was taken back fails with a message that names its Released state instead.
private const val ReclaimedCode = 4006

// media3's PlaybackException.ERROR_CODE_TIMEOUT: an old player took too long to let go of its codec.
private const val TimeoutCode = 1003

// media3's PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED. Sentry shows it failing on an empty queue inside
// media3's frame processor, a race that a new player does not meet again.
private const val FrameProcessingCode = 7001

// media3's PlaybackException.ERROR_CODE_UNSPECIFIED, given to an exception thrown inside the player itself. Sentry shows
// the same empty queue failing this way too.
private const val UnspecifiedCode = 1000

private val ReloadCodes = setOf(TimeoutCode, FrameProcessingCode, UnspecifiedCode)

// Android clears the app's cache when the device runs out of space, and the exports folder with it, so an export that
// finds its folder gone ran out of space.
private const val LostDestination = "parent directory does not exist"

private val ReclaimedMessages =
  listOf(
    "Released by resource manager",
    "at Released state",
    "during release()",
  )

private fun reclaimed(message: String): Boolean = ReclaimedMessages.any { it in message }

internal fun FilmstripError.toMediaError(): MediaError =
  when {
    this is FilmstripError.InterruptedByBackgrounding || reclaimed(message) -> MediaError.Interrupted
    LostDestination in message -> MediaError.NoSpace
    else -> kind()
  }

private fun FilmstripError.kind(): MediaError =
  when (this) {
    is FilmstripError.SourceUnreadable -> MediaError.Unreadable
    is FilmstripError.DecoderRejectedInput,
    is FilmstripError.SourceNotExportable,
    is FilmstripError.NoEncoder,
    is FilmstripError.UnsupportedResolution,
    -> MediaError.Unsupported
    is FilmstripError.InsufficientStorage -> MediaError.NoSpace
    else -> MediaError.Unknown(message)
  }

internal fun PlaybackError.toMediaError(): MediaError =
  when (this) {
    is PlaybackError.SourceUnreadable -> MediaError.Unreadable
    is PlaybackError.UnsupportedFormat,
    is PlaybackError.DecoderUnavailable,
    is PlaybackError.SourceNotExportable,
    -> MediaError.Unsupported
    is PlaybackError.Underlying -> if (reclaimed) MediaError.Interrupted else MediaError.Unknown(message)
    else -> MediaError.Unknown(message)
  }

/**
 * Whether the failure can be the decoder's and not the video's, so that loading the same video again may play it. The
 * codes are Android's: a failed decoder on iOS is not told apart from any other failure.
 */
internal val PlaybackError.mayClearOnReload: Boolean
  get() =
    when (this) {
      is PlaybackError.DecoderUnavailable -> true
      is PlaybackError.Underlying -> reclaimed || platformCode in ReloadCodes
      else -> false
    }

private val PlaybackError.Underlying.reclaimed: Boolean
  get() = platformCode == ReclaimedCode || reclaimed(message)
