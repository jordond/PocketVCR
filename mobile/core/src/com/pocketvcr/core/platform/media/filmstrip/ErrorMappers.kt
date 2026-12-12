package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError

// Android takes a codec back from an app when another needs it. media3 has a code for that in playback, its
// PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED, but an export says it only in the message. A call on
// the codec after it was taken back fails with a message that names its Released state instead.
private const val ReclaimedCode = 4006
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

private val PlaybackError.Underlying.reclaimed: Boolean
  get() = platformCode == ReclaimedCode || reclaimed(message)
