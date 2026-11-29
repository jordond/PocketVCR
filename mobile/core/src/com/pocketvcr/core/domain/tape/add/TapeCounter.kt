package com.pocketvcr.core.domain.tape.add

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.domain.library.LibraryGrant
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.DurationBucket
import com.pocketvcr.core.model.analytics.PickFrom
import com.pocketvcr.core.model.analytics.TapeEdit
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration

private val Log = Logger.withTag("TapeCounter")

/**
 * Counts videos going onto a tape: how many, how long together and whether any stands upright, each as a bucket or a
 * flag, and then the tape made or added to. Never which videos. Reads the tape after the add, in the app's scope, so
 * the add never waits for it.
 */
@Inject
internal class TapeCounter(
  private val analytics: Analytics,
  private val repository: TapeRepository,
  private val library: LibraryGrant,
  private val scope: CoroutineScope,
) {
  /**
   * Null [parts] is every video on [tape].
   */
  fun added(
    tape: TapeId,
    parts: Set<PartId>?,
    created: Boolean,
  ) {
    scope.launch {
      nullOnFailure(Log, "Counting the videos failed") {
        val added =
          repository
            .tape(tape)
            .first()
            ?.parts
            .orEmpty()
            .filter { parts == null || it.id in parts }
        if (added.isNotEmpty()) count(added, created)
      }
    }
  }

  private fun count(
    added: List<TapePart>,
    created: Boolean,
  ) {
    val source =
      when {
        !created -> PickFrom.AddToTape
        library.access() == LibraryAccess.PickerOnly -> PickFrom.SystemPicker
        else -> PickFrom.Grid
      }
    val count = CountBucket.of(added.size)
    analytics.track(
      AnalyticsEvent.VideosPicked(
        source = source,
        count = count,
        totalDuration = DurationBucket.of(added.fold(Duration.ZERO) { sum, part -> sum + part.sourceLength }),
        hasPortrait = added.any { part -> part.displaySize?.let { it.height > it.width } == true },
      ),
    )
    analytics.track(if (created) AnalyticsEvent.TapeCreated(count) else AnalyticsEvent.TapeEdited(TapeEdit.VideosAdded))
  }
}
