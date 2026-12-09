package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.AddPartsOutcome
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

private class Stopped(
  val add: AddPickedOutcome,
) : Exception()

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultAddPicked(
  private val addTape: AddTape,
  private val addParts: AddParts,
  private val prepare: PrepareParts,
  private val repository: TapeRepository,
) : AddPicked {
  override suspend fun invoke(
    videos: List<VideoRef>,
    onto: Tape?,
    label: NewLabel?,
  ): AddPickedOutcome {
    var started: AddPickedOutcome.Started? = null
    return try {
      val batch =
        prepare.add(onto?.id) {
          val begun = commit(videos, onto, label)
          started = begun
          begun.tape
        }
      started?.copy(batch = batch) ?: AddPickedOutcome.NothingAdded
    } catch (stopped: Stopped) {
      stopped.add
    }
  }

  private suspend fun commit(
    videos: List<VideoRef>,
    onto: Tape?,
    label: NewLabel?,
  ): AddPickedOutcome.Started {
    var tape = onto
    val held = onto?.parts?.size ?: 0
    var made = emptySet<PartId>()
    var madeTape: Tape? = null
    var index = 0
    var unreadable = 0
    while (tape == null && index < videos.size) {
      when (val outcome = addTape(videos[index], TapeReuse.Never, label)) {
        is AddTapeOutcome.Added -> {
          tape = outcome.tape
          made = outcome.tape.parts.mapTo(mutableSetOf()) { it.id }
          madeTape = outcome.tape
        }
        is AddTapeOutcome.Existing -> {
          error("AddTape gave an existing tape for ${TapeReuse.Never}")
        }
        AddTapeOutcome.Unreadable -> {
          unreadable++
        }
      }
      index++
    }
    val target = tape ?: throw Stopped(AddPickedOutcome.NothingAdded)
    val rest = videos.drop(index)
    val outcome = if (rest.isEmpty()) null else addParts(target, rest)
    if (outcome == AddPartsOutcome.TapeGone) throw Stopped(AddPickedOutcome.NothingAdded)
    val added = made + outcome?.added?.map { it.id }.orEmpty()
    return AddPickedOutcome.Started(
      tape = target.id,
      batch = null,
      added = added,
      held = held,
      unreadable = unreadable + ((outcome as? AddPartsOutcome.Unreadable)?.which?.size ?: 0),
      undo =
        madeTape?.let { made ->
          AddUndo {
            repository.remove(made.id)
            repository.discard(made)
          }
        },
    )
  }
}
