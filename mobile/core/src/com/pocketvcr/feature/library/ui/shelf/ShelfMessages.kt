package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarDuration
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cannot_play_sent
import com.pocketvcr.resources.change_failed
import com.pocketvcr.resources.purchase_arrived
import com.pocketvcr.resources.purchase_arrived_action
import com.pocketvcr.resources.purchase_arrived_pack
import com.pocketvcr.resources.shelf_found
import com.pocketvcr.resources.shelf_found_untrimmed
import com.pocketvcr.resources.shelf_removed
import com.pocketvcr.resources.shelf_removed_last_copy
import com.pocketvcr.resources.shelf_removed_undo
import com.pocketvcr.resources.shelf_unreadable
import com.pocketvcr.resources.shelf_usage_counts_notice
import com.pocketvcr.resources.shelf_usage_counts_settings
import com.pocketvcr.resources.taping_all_failed
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * Reads the words in composition, so an event can be said from where it is handled.
 */
@Stable
internal class ShelfMessages(
  private val snackbars: SnackbarHostState,
  private val unreadableText: String,
  private val noneCouldBePlayed: String,
  private val arrivedText: String,
  private val packArrived: String,
  private val seeIt: String,
  private val usageCountsNotice: String,
  private val usageCountsSettings: String,
  private val failedText: String,
  private val sentText: String,
) {
  fun reportSent() {
    snackbars.show(SnackbarMessage(text = sentText))
  }

  fun failed() {
    snackbars.show(SnackbarMessage(text = failedText))
  }

  fun noticed(notice: ShelfNotice) {
    val text =
      when (notice) {
        ShelfNotice.NoneCouldBePlayed -> noneCouldBePlayed
        ShelfNotice.VideoCouldNotBePlayed -> unreadableText
      }
    snackbars.show(SnackbarMessage(text = text))
  }

  fun arrived(
    item: StoreItem,
    onSee: () -> Unit,
  ) {
    snackbars.show(
      SnackbarMessage(
        text = if (item is StoreItem.OfPack) packArrived else arrivedText,
        actionLabel = seeIt,
        onAction = onSee,
        duration = SnackbarDuration.Long,
      ),
    )
  }

  fun usageCounts(onSettings: () -> Unit) {
    snackbars.show(
      SnackbarMessage(
        text = usageCountsNotice,
        actionLabel = usageCountsSettings,
        onAction = onSettings,
        duration = SnackbarDuration.Long,
      ),
    )
  }
}

@Composable
internal fun rememberShelfMessages(snackbars: SnackbarHostState): ShelfMessages {
  val unreadable = stringResource(Res.string.shelf_unreadable)
  val noneCouldBePlayed = stringResource(Res.string.taping_all_failed)
  val arrived = stringResource(Res.string.purchase_arrived)
  val packArrived = stringResource(Res.string.purchase_arrived_pack)
  val seeIt = stringResource(Res.string.purchase_arrived_action)
  val usageCountsNotice = stringResource(Res.string.shelf_usage_counts_notice)
  val usageCountsSettings = stringResource(Res.string.shelf_usage_counts_settings)
  val failed = stringResource(Res.string.change_failed)
  val sent = stringResource(Res.string.cannot_play_sent)
  return remember(
    snackbars,
    unreadable,
    noneCouldBePlayed,
    arrived,
    packArrived,
    seeIt,
    usageCountsNotice,
    usageCountsSettings,
    failed,
    sent,
  ) {
    ShelfMessages(
      snackbars,
      unreadable,
      noneCouldBePlayed,
      arrived,
      packArrived,
      seeIt,
      usageCountsNotice,
      usageCountsSettings,
      failed,
      sent,
    )
  }
}

/**
 * Keeps an Undo up for each tape in [offered] for as long as the Model offers it. The Model keeps the
 * time, so a shelf that is come back to shows it again. A change of [offeredAgain] pins each again,
 * since a failed Undo may be offered again before the screen saw it go.
 */
@Composable
internal fun RemovedOffers(
  offered: List<Tape>,
  offeredAgain: Int,
  snackbars: SnackbarHostState,
  onUndo: (Tape) -> Unit,
  lastCopies: Set<TapeId> = emptySet(),
) {
  val text = stringResource(Res.string.shelf_removed)
  val lastCopyText = stringResource(Res.string.shelf_removed_last_copy)
  val actionLabel = stringResource(Res.string.shelf_removed_undo)
  val shown = remember(snackbars) { mutableSetOf<TapeId>() }
  val pinnedFor = remember(snackbars) { intArrayOf(offeredAgain) }
  LaunchedEffect(snackbars, offered, offeredAgain, lastCopies) {
    val ids = offered.mapTo(mutableSetOf()) { it.id }
    (shown - ids).forEach { snackbars.drop(RemovedKey(it)) }
    if (pinnedFor[0] != offeredAgain) {
      pinnedFor[0] = offeredAgain
      shown.clear()
    }
    offered.filter { it.id !in shown }.forEach { tape ->
      snackbars.pin(
        SnackbarMessage(
          text = if (tape.id in lastCopies) lastCopyText else text,
          actionLabel = actionLabel,
          onAction = { onUndo(tape) },
          key = RemovedKey(tape.id),
          timeout = Duration.INFINITE,
        ),
      )
    }
    shown.clear()
    shown += ids
  }
}

/**
 * Keeps an Undo up while the Model offers one for [found]. A change of [offeredAgain] pins it again, as for
 * [RemovedOffers].
 */
@Composable
internal fun FoundOffer(
  found: ReplacedVideo?,
  offeredAgain: Int,
  snackbars: SnackbarHostState,
  onUndo: () -> Unit,
) {
  val text = stringResource(Res.string.shelf_found)
  val untrimmed = stringResource(Res.string.shelf_found_untrimmed)
  val actionLabel = stringResource(Res.string.shelf_removed_undo)
  LaunchedEffect(snackbars, found, offeredAgain) {
    if (found == null) {
      snackbars.drop(FoundKey)
    } else {
      snackbars.pin(
        SnackbarMessage(
          text = if (found.trimCleared) untrimmed else text,
          actionLabel = actionLabel,
          onAction = onUndo,
          key = FoundKey,
          timeout = Duration.INFINITE,
        ),
      )
    }
  }
}

private const val FoundKey = "shelf-found"

private data class RemovedKey(
  val tape: TapeId,
)
