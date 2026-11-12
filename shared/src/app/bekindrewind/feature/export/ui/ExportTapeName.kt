package app.bekindrewind.feature.export.ui

import androidx.compose.runtime.Composable
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.ui.components.date
import app.bekindrewind.ui.components.toTapeDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val FileNameFallback = "tape"
private const val DatePartWidth = 2

/** The tape's name, or its date when it has none. */
@Composable
internal fun Tape.displayName(): String = name ?: addedAt.toTapeDate(TimeZone.currentSystemDefault()).date()

/** The name an export is asked for, without its extension. `ExportFiles` makes it safe to write. */
internal fun exportFileName(tape: Tape): String {
  tape.name?.takeIf(String::isNotBlank)?.let { return it }
  val local = tape.addedAt.toLocalDateTime(TimeZone.currentSystemDefault())
  val month = local.month.ordinal + 1
  return "$FileNameFallback-${local.year}-${month.padded()}-${local.day.padded()}"
}

private fun Int.padded(): String = toString().padStart(DatePartWidth, '0')
