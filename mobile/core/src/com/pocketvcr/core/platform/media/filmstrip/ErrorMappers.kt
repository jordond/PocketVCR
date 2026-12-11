package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError

// Android takes a codec back from an app when another needs it. media3 has a code for that in playback, its
// PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED, but an export says it only in the message.
private const val ReclaimedCode = 4006
private const val ReclaimedMessage = "Released by resource manager"

internal fun FilmstripError.toMediaError(): MediaError =
  when (this) {
    is FilmstripError.SourceUnreadable -> MediaError.Unreadable
    is FilmstripError.DecoderRejectedInput,
    is FilmstripError.SourceNotExportable,
    is FilmstripError.NoEncoder,
    is FilmstripError.UnsupportedResolution,
    -> MediaError.Unsupported
    is FilmstripError.InsufficientStorage -> MediaError.NoSpace
    is FilmstripError.InterruptedByBackgrounding -> MediaError.Interrupted
    else -> if (ReclaimedMessage in message) MediaError.Interrupted else MediaError.Unknown(message)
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
  get() = platformCode == ReclaimedCode || ReclaimedMessage in message
