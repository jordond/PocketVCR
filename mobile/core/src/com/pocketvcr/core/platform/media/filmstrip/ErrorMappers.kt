package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError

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
    else -> MediaError.Unknown(message)
  }

internal fun PlaybackError.toMediaError(): MediaError =
  when (this) {
    is PlaybackError.SourceUnreadable -> MediaError.Unreadable
    is PlaybackError.UnsupportedFormat,
    is PlaybackError.DecoderUnavailable,
    is PlaybackError.SourceNotExportable,
    -> MediaError.Unsupported
    else -> MediaError.Unknown(message)
  }
