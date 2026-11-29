package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.platform.background.BackgroundCover
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * Replays [script] for a part, or readies it when it has none, or throws what is in [throws].
 */
internal class FakePrepareVideo : PrepareVideo {
  data class Request(
    val tape: TapeId,
    val part: TapePart,
    val rule: CopyRule,
  )

  val requests = mutableListOf<Request>()
  val script = mutableMapOf<PartId, List<PrepareProgress>>()
  val throws = mutableMapOf<PartId, Throwable>()
  val covers = mutableListOf<BackgroundCover?>()

  var onPrepared: (TapePart) -> Unit = {}

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      covers += cover
      requests += Request(tape, part, rule)
      throws[part.id]?.let { throw it }
      emitAll((script[part.id] ?: listOf(PrepareProgress.Ready)).asFlow())
      onPrepared(part)
    }
}
