package com.pocketvcr.core.domain.tape.sleeve

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.labelOutdated
import kotlinx.coroutines.flow.first

/**
 * Hands [picture] to every tape, or none when it is null. Given a [repository], it records the first video as the
 * source of a picture it updates on a tape whose label is out of date, as the real one does.
 */
internal class FakeTapeLabels(
  var picture: ImageBitmap? = null,
  private val repository: TapeRepository? = null,
) : TapeLabels {
  val made = mutableListOf<TapeId>()
  val updated = mutableListOf<TapeId>()

  override suspend fun picture(tape: Tape): ImageBitmap? {
    made += tape.id
    return picture
  }

  override suspend fun update(id: TapeId): ImageBitmap? {
    updated += id
    val tape = repository?.tape(id)?.first()
    if (picture != null && tape != null &&
      tape.labelOutdated
    ) {
      repository.setLabelOrigin(id, tape.parts.first().asLabelOrigin())
    }
    return picture
  }
}
