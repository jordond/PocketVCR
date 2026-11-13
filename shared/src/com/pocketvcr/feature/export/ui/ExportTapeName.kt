package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Composable
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.toTapeDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val FileNameFallback = "tape"
private const val DatePartWidth = 2

/** The tape's name, or its date when it has none. */
@Composable
internal fun Tape.displayName(): String = name ?: shotAt.toTapeDate(TimeZone.currentSystemDefault()).date()

/** The name an export is asked for, without its extension. `ExportFiles` makes it safe to write. */
internal fun exportFileName(tape: Tape): String {
  tape.name?.takeIf(String::isNotBlank)?.let { return it }
  val local = tape.shotAt.toLocalDateTime(TimeZone.currentSystemDefault())
  val month = local.month.ordinal + 1
  return "$FileNameFallback-${local.year}-${month.padded()}-${local.day.padded()}"
}

private fun Int.padded(): String = toString().padStart(DatePartWidth, '0')
