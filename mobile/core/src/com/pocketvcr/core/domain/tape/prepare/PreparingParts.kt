package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Drops [part]'s entry that says it was stopped or that its copy failed, once it has what it wanted. Asks for
 * nothing.
 */
internal fun MutableStateFlow<List<PreparingPart>>.settle(part: PartId) {
  fun said(entry: PreparingPart) =
    entry.part == part && (entry.progress == PrepareProgress.Stopped || entry.progress is PrepareProgress.Failed)
  update { all -> all.filterNot(::said).withoutFinished() }
}

internal fun List<PreparingPart>.withoutFinished(): List<PreparingPart> {
  val done = groupBy { it.batch }.filterValues { parts -> parts.all { it.progress == PrepareProgress.Ready } }.keys
  return filter { it.batch !in done }
}
