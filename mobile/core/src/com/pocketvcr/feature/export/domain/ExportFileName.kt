package com.pocketvcr.feature.export.domain

import com.pocketvcr.core.domain.tape.Tape
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val FileNameFallback = "tape"
private const val DatePartWidth = 2

/** The name an export is asked for, without its extension. `ExportFiles` makes it safe to write. */
internal fun exportFileName(tape: Tape): String {
  tape.name?.takeIf(String::isNotBlank)?.let { return it }
  val local = tape.shotAt.toLocalDateTime(TimeZone.currentSystemDefault())
  val month = local.month.ordinal + 1
  return "$FileNameFallback-${local.year}-${month.padded()}-${local.day.padded()}"
}

private fun Int.padded(): String = toString().padStart(DatePartWidth, '0')
