package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.media.MediaSource

internal class FilmstripSourceSizer(
  private val filmstrip: Filmstrip,
) : SourceSizer {
  override suspend fun sizeOf(source: MediaSource): IntSize? = filmstrip.probe(source).displaySize()
}
