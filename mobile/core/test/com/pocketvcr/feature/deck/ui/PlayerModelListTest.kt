package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.feature.library.ui.contents.RowKind
import com.pocketvcr.feature.library.ui.contents.SheetLine
import com.pocketvcr.feature.library.ui.contents.sheetLine
import com.pocketvcr.ui.components.TransportButton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val First = VideoRef.File("one.mp4")
private val Second = VideoRef.File("two.mp4")
private val Third = VideoRef.File("three.mp4")

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelListTest : PlayerModelTestBase() {
  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), TapeLength)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, TapeLength, null) })
    repository.current
      .single()
      .parts
      .forEach { repository.setReady(tape.id, it.id, true) }
    videos.forEach { copies.store(it, Playable.info) }
    return repository.current.single()
  }

  /** [copying] is the queue the player asks for copies, which a test of the rows only keeps from making any. */
  private fun TestScope.play(
    tape: Tape,
    copying: PrepareParts = queue,
  ): PlayerModel =
    newModel(copying = copying).also {
      it.insert(tape.id)
      runCurrent()
    }

  private val indexed: List<Int>
    get() = deck.calls.filterIsInstance<Call.IndexedTo>().map { it.part }

  @Test
  fun list_tapeOfOneWithAFailedAdd_hasNoTabAndDoesNotOpen() =
    test {
      val tape = tapeOf(First)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), tape.id, PartId("left-off"), PrepareProgress.Failed(MediaError.NoSpace)))
      val model = play(tape)

      model.list(true)

      assertNull(model.state.value.listTab)
      assertFalse(model.state.value.list.listed)
    }

  @Test
  fun listTab_tapeOfSeveral_saysWhichVideoPlaysOutOfThoseThatPlay() =
    test {
      val model = play(tapeOf(First, Second, Third))

      assertEquals(PlayerListTab(number = 1, of = 3), model.state.value.listTab)

      deck.update { it.copy(counter = 700.seconds) }
      runCurrent()
      assertEquals(PlayerListTab(number = 2, of = 3), model.state.value.listTab)
    }

  @Test
  fun listTab_tapeOfOne_isNone() =
    test {
      val model = play(tapeOf(First))

      assertNull(model.state.value.listTab)
    }

  @Test
  fun listTab_tapeWhoseOtherVideosAreGone_stillSaysItHoldsSeveral() =
    test {
      access.gone = setOf(Second, Third)

      val model = play(tapeOf(First, Second, Third))

      assertEquals(PlayerListTab(number = 1, of = 1), model.state.value.listTab)
    }

  @Test
  fun remoteIndex_tapeWithOneVideoGone_countsTheOnesThatPlay() =
    test {
      access.gone = setOf(Second)

      val model = play(tapeOf(First, Second, Third))

      assertEquals(3, model.state.value.videos)
      assertEquals(2, model.state.value.videoCount)
      assertEquals(RemoteIndex(number = 1, live = true), model.state.value.remoteIndex)
    }

  @Test
  fun remoteIndex_tapeWhoseOtherVideosAreGone_isDead() =
    test {
      access.gone = setOf(Second, Third)

      val model = play(tapeOf(First, Second, Third))

      assertEquals(RemoteIndex(number = 1, live = false), model.state.value.remoteIndex)
    }

  @Test
  fun remoteIndex_afterALoad_agreesWithTheDecksTabOnNumberAndCount() =
    test {
      access.gone = setOf(Second)

      val model = play(tapeOf(First, Second, Third))

      assertEquals(PlayerListTab(number = 1, of = 2), model.state.value.listTab)
      assertEquals(1, model.state.value.remoteIndex.number)
      assertEquals(2, model.state.value.videoCount)
    }

  @Test
  fun listTab_withNoTapeIn_isNone() =
    test {
      val tape = tapeOf(First, Second)
      val model = newModel()
      model.insert(tape.id)

      assertNull(model.state.value.listTab)
    }

  @Test
  fun list_open_showsTheRowsOfEveryVideoWithAPictureForEachThatCanBeSeen() =
    test {
      access.gone = setOf(Second)
      pictures.picture = BlankImageBitmap()
      val tape = tapeOf(First, Second, Third)
      val model = play(tape)

      model.list(true)
      runCurrent()

      assertTrue(model.state.value.list.listed)
      assertEquals(
        listOf(RowKind.Plays, RowKind.Gone, RowKind.Plays),
        model.state.value.list.rows
          .map { it.kind },
      )
      assertEquals(setOf(tape.parts[0].id, tape.parts[2].id), model.state.value.list.pictures.keys)
    }

  @Test
  fun list_tapeIn_hasItsPicturesBeforeTheListOpens() =
    test {
      pictures.picture = BlankImageBitmap()
      val tape = tapeOf(First, Second)
      val model = play(tape)

      assertEquals(tape.parts.map { it.id }.toSet(), model.state.value.list.pictures.keys)
    }

  @Test
  fun list_openOnATapeOfOne_staysShut() =
    test {
      val model = play(tapeOf(First))

      model.list(true)

      assertFalse(model.state.value.list.listed)
    }

  @Test
  fun list_open_putsAwayTheRemoteAndThePictureControls() =
    test {
      val model = play(tapeOf(First, Second))
      model.remote(true)

      model.list(true)
      assertFalse(model.state.value.remote)

      model.pictureControls(true)
      assertFalse(model.state.value.list.listed)
    }

  @Test
  fun back_withTheListOpen_closesItFirst() =
    test {
      val model = play(tapeOf(First, Second))
      model.list(true)

      model.back()
      runCurrent()

      assertFalse(model.state.value.list.listed)
      assertFalse(Call.Pressed(DeckButton.Eject) in deck.calls)
    }

  @Test
  fun choose_aVideoThatPlays_closesTheListAndWindsToItByItsNumberAmongThoseThatPlay() =
    test {
      access.gone = setOf(Second)
      val tape = tapeOf(First, Second, Third)
      val model = play(tape)
      model.list(true)

      model.choose(tape.parts[2].id)

      assertFalse(model.state.value.list.listed)
      assertEquals(listOf(1), indexed)
    }

  @Test
  fun choose_aVideoThatIsGone_doesNothing() =
    test {
      access.gone = setOf(Second)
      val tape = tapeOf(First, Second, Third)
      val model = play(tape)
      model.list(true)

      model.choose(tape.parts[1].id)

      assertTrue(model.state.value.list.listed)
      assertTrue(indexed.isEmpty())
    }

  @Test
  fun playingPart_followsTheDeck() =
    test {
      val tape = tapeOf(First, Second, Third)
      val model = play(tape)

      deck.update { it.copy(counter = 1300.seconds) }
      runCurrent()

      assertEquals(tape.parts[2].id, model.state.value.playingPart)
    }

  @Test
  fun press_whileTheListIsOpen_stillDrivesTheDeck() =
    test {
      val model = play(tapeOf(First, Second))
      model.list(true)

      model.press(TransportButton.PlayPause)

      assertTrue(Call.Pressed(DeckButton.Play) in deck.calls)
    }

  @Test
  fun rows_videoWhoseCopyFailedOrWasStopped_saysWhichAndNotThatItIsStillBeingMadeReady() =
    test {
      val tape = tapeOf(First, Second, Third)
      val unmade = tape.parts[1].id
      repository.setReady(tape.id, unmade, false)
      copies.stored -= copies.keyOf(Second)
      copies.live = Channel(Channel.UNLIMITED)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), tape.id, unmade, PrepareProgress.Failed(MediaError.NoSpace)))
      val model = play(repository.current.single(), FakePrepareParts())
      model.list(true)
      runCurrent()
      val failed = model.state.value.list.rows[1]

      prepare.current.value = listOf(PreparingPart(PrepareBatch(2), tape.id, unmade, PrepareProgress.Stopped))
      runCurrent()
      val stopped = model.state.value.list.rows[1]

      assertEquals(RowKind.Uncopied to SheetLine.Uncopied, failed.kind to failed.sheetLine(playing = false))
      assertEquals(RowKind.Stopped to SheetLine.Stopped, stopped.kind to stopped.sheetLine(playing = false))
    }

  @Test
  fun rows_videoMadeReadyAfterTheTapeWentIn_readsReadyForNextTimeAndTheNumbersStay() =
    test {
      val tape = tapeOf(First, Second, Third)
      repository.setReady(tape.id, tape.parts[1].id, false)
      copies.stored -= copies.keyOf(Second)
      copies.live = Channel(Channel.UNLIMITED)
      val model = play(repository.current.single(), FakePrepareParts())
      assertEquals(
        RowKind.Preparing,
        model.state.value.list.rows[1]
          .kind,
      )

      repository.setReady(tape.id, tape.parts[1].id, true)
      runCurrent()

      assertEquals(
        listOf(RowKind.Plays, RowKind.Later, RowKind.Plays),
        model.state.value.list.rows
          .map { it.kind },
      )
      assertEquals(
        listOf<Int?>(1, null, 2),
        model.state.value.list.rows
          .map { it.number },
      )
      assertEquals(listOf(tape.parts[0].id, tape.parts[2].id), model.state.value.playing)
    }

  @Test
  fun rows_videoStillBeingMadeReady_followsTheQueue() =
    test {
      val tape = tapeOf(First, Second)
      repository.setReady(tape.id, tape.parts[1].id, false)
      val model = play(repository.current.single())

      prepare.current.value =
        listOf(
          PreparingPart(PrepareBatch(1), tape.id, tape.parts[1].id, PrepareProgress.Copying(0.5f)),
        )
      runCurrent()

      assertEquals(
        0.5f,
        model.state.value.list.rows[1]
          .progress,
      )
    }

  @Test
  fun list_pictureThatCouldNotBeMade_isTriedAgainTheNextTimeTheListOpens() =
    test {
      val tape = tapeOf(First, Second)
      val model = play(tape)
      model.list(true)
      runCurrent()
      assertTrue(
        model.state.value.list.pictures
          .isEmpty(),
      )

      pictures.picture = BlankImageBitmap()
      model.list(false)
      model.list(true)
      runCurrent()

      assertEquals(2, model.state.value.list.pictures.size)
    }

  @Test
  fun list_open_asksForAtMostFourPicturesAtOnce() =
    test {
      val videos = List(7) { VideoRef.File("v$it.mp4") }
      val tape = tapeOf(*videos.toTypedArray())
      val gate = CompletableDeferred<Unit>()
      var running = 0
      var most = 0
      val slow =
        object : PartPictures {
          override suspend fun picture(part: TapePart): ImageBitmap? {
            running++
            most = maxOf(most, running)
            gate.await()
            running--
            return null
          }

          override suspend fun delete(part: PartId) = Unit

          override suspend fun deleteAllExcept(parts: Set<PartId>) = Unit
        }
      val model = newModel(slow)
      model.insert(tape.id)
      runCurrent()

      model.list(true)
      runCurrent()
      gate.complete(Unit)
      runCurrent()

      assertEquals(4, most)
    }

  @Test
  fun rows_videoMadeReadyWhileTheOthersWereBeingSourced_isKeptAsReadyForNextTime() =
    test {
      val tape = tapeOf(First, Second)
      repository.setReady(tape.id, tape.parts[1].id, false)
      copies.stored.clear()
      val copying =
        FakePrepareParts().also {
          it.copyGate = CompletableDeferred()
          it.copyResult =
            CopyOutcome.Prepared(copies.copyOf(First), IntSize(1920, 1080), tape.parts.first().sourceLength)
        }
      val model = play(repository.current.single(), copying)

      repository.setReady(tape.id, tape.parts[1].id, true)
      runCurrent()
      copying.copyGate?.complete(Unit)
      runCurrent()

      assertEquals(
        RowKind.Later,
        model.state.value.list.rows[1]
          .kind,
      )
    }
}
