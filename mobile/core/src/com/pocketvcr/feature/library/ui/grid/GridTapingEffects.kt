package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.feature.library.ui.grid.components.videoPrint
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.moment
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.locals.LocalTapingSession
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.color
import com.pocketvcr.ui.sleeve.tapePrint
import com.pocketvcr.ui.taping.FlightCell
import com.pocketvcr.ui.taping.SeveralActions
import com.pocketvcr.ui.taping.SeveralRun
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

/**
 * Draws the grid's taping over every screen from [state] alone, so a tap, the bar and the system
 * picker all get the same effects. [onBegun] is told what a card of several was begun with.
 */
@Composable
internal fun GridTapingEffects(
  state: VideoGridModel.State,
  pending: PendingCells,
  targetName: String?,
  zone: TimeZone,
  onBegun: (TapingCard) -> Unit,
  actions: SeveralActions,
) {
  val tapingSession = LocalTapingSession.current
  val sleeve = state.sleeve
  val targetPrint = state.target?.tape?.let { tapePrint(it, zone, sleeve?.picture) }
  val label = state.newLabel
  val newSleeve = label?.sleeve ?: state.nextSleeve
  // From the Model, so the sleeve is right also when no cell is on the screen to say it.
  val sleevePrint =
    targetPrint
      ?: (
        sleeve?.first?.let { videoPrint(it, zone, newSleeve.color, sleeve.picture) } ?: pickerPrint(newSleeve, zone)
      ).labelled(label).copy(case = state.nextCase)
  LaunchedEffect(state.taping) { state.taping?.let(tapingSession::progress) }
  val dialogEndsTaping = state.overLimit?.endsTaping == true
  LaunchedEffect(dialogEndsTaping) { if (dialogEndsTaping) tapingSession.clear() }
  LaunchedEffect(state.taping != null) {
    val taping = state.taping ?: return@LaunchedEffect
    // Where the session survives a rotation it still has the run, and begun again it would start over.
    if (tapingSession.showing) return@LaunchedEffect
    // Where it does not, as on Android, the Model has what the card was begun with.
    // The cells' bounds are those of the old orientation, so it keeps the print and no flights.
    val kept = state.card
    val origins = if (kept == null) pending.take() else emptyList()
    val first = origins.firstOrNull()
    val drawn = if (targetPrint == null) first?.print?.picture else null
    val print = kept?.print ?: sleevePrint.copy(picture = drawn ?: sleevePrint.picture)
    if (kept == null) onBegun(TapingCard(print))
    val cells = origins.map { origin -> origin?.let { FlightCell(it.bounds, it.print.picture) } }
    val several = SeveralRun(count = taping, videos = taping.of, onto = targetName, cells = cells, actions = actions)
    tapingSession.beginMany(print, first?.bounds, several)
  }
  // A picture read after the card began, as for a cell off the screen, is printed when it arrives.
  LaunchedEffect(sleeve?.picture) {
    val picture = sleeve?.picture ?: return@LaunchedEffect
    tapingSession.picture(picture)
  }
  LaunchedEffect(state.opening) {
    if (state.opening != null) {
      pending.take().firstOrNull()?.let {
        tapingSession.begin(it.print.labelled(state.newLabel).copy(case = state.nextCase), it.bounds)
      }
    }
  }
}

/**
 * Writes the name and sleeve chosen in the preview sheet on a print the grid made for a new tape. A
 * named tape keeps its date on the second line, as the shelf prints it.
 */
private fun SleevePrint.labelled(label: NewLabel?): SleevePrint {
  if (label == null) return this
  val named = label.name
  return copy(
    name = named ?: name,
    secondLine = if (named != null) name else secondLine,
    sleeveColor = label.sleeve.color,
  )
}

// For videos from the system picker, which the grid does not list, so there is no video to read it from.
@Composable
private fun pickerPrint(
  sleeve: Sleeve,
  zone: TimeZone,
): SleevePrint {
  val made = remember(zone) { Clock.System.now().toTapeDate(zone) }
  return SleevePrint(made.date(), made.moment(), duration = "", sleeveColor = sleeve.color, picture = null)
}
