package com.pocketvcr.feature.player.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.deck.FakeDeck.Call
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.video.DownloadProgress
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.osd_index
import com.pocketvcr.testing.playable
import com.pocketvcr.testing.videoInfo
import com.pocketvcr.ui.contents.RowKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val A = VideoRef.File("a.mp4")
private val B = VideoRef.File("b.mp4")
private val C = VideoRef.File("c.mp4")

class PlayerModelPartsTest : PlayerModelTestBase() {
  private suspend fun severalVideos(
    vararg videos: VideoRef,
    frame: PictureRatio = PictureRatio(16, 9),
  ): Tape {
    val first = repository.addVideo(videos.first(), TapeLength, frame = frame)
    repository.addParts(first.id, videos.drop(1).map { NewPart(it, TapeLength, null) })
    repository.current
      .single()
      .parts
      .forEach { repository.setReady(first.id, it.id, true) }
    return repository.current.single()
  }

  private fun TestScope.play(
    tape: Tape,
    entry: PlayerEntry = PlayerEntry.FromShelf,
  ): PlayerModel =
    newModel(tape.id, entry).also {
      runCurrent()
    }

  private fun storeCopies(vararg videos: VideoRef) = videos.forEach { copies.store(it, PlayableProbe.info) }

  private fun ids(tape: Tape) = tape.parts.map { it.id }

  @Test
  fun insert_tapeOfSeveral_handsTheDeckEveryVideoFromItsCopy() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)

      play(tape)

      assertEquals(listOf(A, B, C).map(copies::copyOf), deck.inserted)
      assertEquals(List<PlayedFile>(3) { PlayedFile.Copy(PlayableProbe.info.displaySize) }, deck.insertedFiles)
      assertEquals(PictureRatio(16, 9), deck.frame)
    }

  @Test
  fun insert_tapeOfOneWholeVideo_playsTheOriginal() =
    test {
      val tape = severalVideos(A)

      play(tape)

      assertEquals(listOf<VideoRef>(A), deck.inserted)
      assertEquals(listOf<PlayedFile>(PlayedFile.Original), deck.insertedFiles)
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun insert_trimmedVideoOnATapeOfOne_playsItsCopy() =
    test {
      val tape = severalVideos(A)
      repository.setTrim(tape.id, tape.parts.single().id, from = 30.seconds, to = null)
      storeCopies(A)

      play(tape)

      assertEquals(listOf(copies.copyOf(A)), deck.inserted)
      assertEquals(30.seconds, deck.insertedParts.single().from)
    }

  @Test
  fun insert_videoThatIsGone_isSkippedAndTheOthersAreNumberedOneToN() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)
      access.gone = setOf(B)

      val model = play(tape)

      assertEquals(listOf(A, C).map(copies::copyOf), deck.inserted)
      val (a, b, c) = ids(tape)
      assertEquals(listOf(a, c), model.state.value.tape.playing)
      assertEquals(
        listOf<Int?>(1, null, 2),
        model.state.value.list.rows
          .map { it.number },
      )
      assertEquals(
        listOf(RowKind.Plays, RowKind.Gone, RowKind.Plays),
        model.state.value.list.rows
          .map { it.kind },
      )
      assertEquals(
        b,
        model.state.value.list.rows[1]
          .id,
      )
    }

  @Test
  fun insert_videoThatIsNotReady_isNotHanded() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      repository.setReady(tape.id, ids(tape).last(), false)

      play(tape)

      assertEquals(listOf(copies.copyOf(A)), deck.inserted)
    }

  @Test
  fun insert_videoThatCannotBeRead_isSkippedWithItsOwnNoteAndTheTapePlaysTheRest() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      prober.outcomes[B] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val model = play(tape)

      assertEquals(listOf(copies.copyOf(A)), deck.inserted)
      assertEquals(
        listOf(RowKind.Plays, RowKind.Skipped),
        model.state.value.list.rows
          .map { it.kind },
      )
      assertFalse(model.state.value.load.failed)
    }

  @Test
  fun insert_everyVideoGone_fails() =
    test {
      val tape = severalVideos(A, B)
      access.gone = setOf(A, B)

      val model = play(tape)

      assertTrue(model.state.value.load.failed)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun insert_copyThatIsMissing_isMadeAgainThroughTheQueueAndNotTrustedBecauseTheVideoIsReady() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A)

      play(tape)

      assertEquals(listOf<VideoRef>(B), copies.made)
      assertEquals(listOf(A, B).map(copies::copyOf), deck.inserted)
    }

  @Test
  fun insert_copyThatCannotBeMadeForAnyVideo_failsWithWhy() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      copies.stored.clear()
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))

      val model = play(tape)

      assertTrue(model.state.value.load.failed)
      assertEquals(MediaError.NoSpace, model.state.value.load.failure)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun cancelWait_whileTheCopyIsMade_stopsItAsItsOnlyAsker() =
    test {
      val tape = severalVideos(A, B)
      copies.live = Channel(Channel.UNLIMITED)
      val model = play(tape)
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0f), model.state.value.load.wait)
      assertEquals(1, copies.making)

      model.cancelWait()
      runCurrent()

      assertEquals(0, copies.making)
    }

  @Test
  fun insert_videoShorterThanItsStoredTrim_isFittedAndTheStoredTrimIsKept() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      val (a, _) = ids(tape)
      repository.setTrim(tape.id, a, from = null, to = 500.seconds)
      val shorter = videoInfo(120.seconds)
      prober.outcomes[A] = ProbeOutcome.Playable(shorter)
      prober.outcomes[copies.copyOf(A)] = ProbeOutcome.Playable(shorter)
      copies.store(A, shorter)

      play(tape)

      assertEquals(120.seconds, deck.insertedParts.first().sourceLength)
      assertNull(deck.insertedParts.first().to)
      assertEquals(
        500.seconds,
        repository.current
          .single()
          .parts
          .first()
          .to,
      )
    }

  @Test
  fun insert_tapeOfTwelve_probesEachVideoOnceAndItsCopyOnce() =
    test {
      val videos = List(12) { VideoRef.File("v$it.mp4") }
      val tape = severalVideos(*videos.toTypedArray())
      storeCopies(*videos.toTypedArray())

      play(tape)

      assertEquals(12, prober.probed.count { it in videos })
      assertEquals(12, prober.probed.count { it !in videos })
    }

  @Test
  fun insert_partsWithNoStoredSize_storeTheOriginalsSizeForEachAndKeepTheOthers() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)
      val (a, b, c) = ids(tape)
      repository.setDisplaySize(b, IntSize(640, 480))
      prober.outcome = playable(TapeLength, IntSize(1280, 720))
      prober.outcomes[copies.copyOf(A)] = playable(TapeLength, IntSize(100, 100))

      play(tape)

      val sizes =
        repository.current
          .single()
          .parts
          .associate { it.id to it.displaySize }
      assertEquals(mapOf(a to IntSize(1280, 720), b to IntSize(640, 480), c to IntSize(1280, 720)), sizes)
    }

  @Test
  fun insert_tapeWithAFrame_showsThePictureInTheFrameWhateverTheVideoIs() =
    test {
      val tape = severalVideos(A, frame = PictureRatio(4, 3))

      val model = newModel(tape.id)
      assertEquals(4f / 3f, model.state.value.tape.pictureAspect)
      runCurrent()

      assertEquals(4f / 3f, model.state.value.shownAspect)
      assertEquals(PictureRatio(4, 3), deck.frame)
    }

  @Test
  fun insert_tapeWhoseFrameIsProvisional_goesIntoTheDeckInTheShapeOfItsFirstVideo() =
    test {
      val tall = videoInfo(TapeLength, IntSize(1080, 1920))
      prober.outcomes[A] = ProbeOutcome.Playable(tall)
      val tape = repository.add(NewPart(A, TapeLength, recordedAt = null))
      assertTrue(tape.frameProvisional)

      val model = newModel(tape.id)
      runCurrent()

      assertEquals(PictureRatio(1080, 1920), deck.frame)
      assertEquals(PictureRatio(1080, 1920).aspect, model.state.value.shownAspect)
      assertFalse(repository.current.single().frameProvisional)
    }

  @Test
  fun retry_afterEveryVideoWasGone_readsTheListAgainAndPlays() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      access.gone = setOf(A, B)
      val model = play(tape)
      assertTrue(model.state.value.load.failed)
      access.gone = emptySet()

      model.retry()
      runCurrent()

      assertFalse(model.state.value.load.failed)
      assertEquals(listOf(A, B).map(copies::copyOf), deck.inserted)
    }

  @Test
  fun retry_withATapeInTheDeck_playsAndNeverLoadsTheDeckAgain() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      val model = play(tape)

      model.retry()
      runCurrent()

      assertEquals(1, deck.inserts)
      assertTrue(Call.Pressed(DeckButton.Play) in deck.calls)
    }

  @Test
  fun deckFailing_whileTheTapePlays_endsThePlayAndLoadsNothingAgain() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      val model = play(tape)
      become(Transport.Playing)

      deck.emit(DeckEvent.Failed(MediaError.Unreadable))
      runCurrent()

      assertTrue(model.state.value.load.failed)
      assertEquals(1, deck.inserts)
    }

  @Test
  fun insert_atPart_putsTheTapeInAtThatVideoWithOneInsertAndNoWindAfterIt() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)

      play(tape, PlayerEntry.AtPart(ids(tape)[2]))

      assertEquals(listOf(2), deck.startedAt)
      assertEquals(1, deck.inserts)
      assertTrue(deck.calls.filterIsInstance<Call.IndexedTo>().isEmpty())
    }

  @Test
  fun insert_atPartWithGoneVideosBefore_startsAtItsNumberAmongThoseThatPlay() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)
      access.gone = setOf(B)

      play(tape, PlayerEntry.AtPart(ids(tape)[2]))

      assertEquals(listOf(1), deck.startedAt)
    }

  @Test
  fun insert_atPartThatDoesNotPlay_startsAtTheFirstVideo() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)
      access.gone = setOf(B)

      play(tape, PlayerEntry.AtPart(ids(tape)[1]))

      assertEquals(listOf(0), deck.startedAt)
    }

  @Test
  fun insert_fromTheShelf_startsAtTheFirstVideo() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A, B)

      play(tape)

      assertEquals(listOf(0), deck.startedAt)
    }

  @Test
  fun insert_downloadThatFailsOnATapeOfSeveral_skipsThatVideoAndPlaysTheRestNumberedFromOne() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, C)
      downloads.pending[B] = PendingVideo(TapeLength)
      downloads.script = listOf(DownloadProgress.Failed)

      val model = play(tape)

      assertFalse(model.state.value.load.failed)
      assertEquals(listOf(A, C).map(copies::copyOf), deck.inserted)
      assertEquals(
        listOf(RowKind.Plays, RowKind.Skipped, RowKind.Plays),
        model.state.value.list.rows
          .map { it.kind },
      )
      assertEquals(
        listOf<Int?>(1, null, 2),
        model.state.value.list.rows
          .map { it.number },
      )
    }

  @Test
  fun insert_copyThatFailsOnATapeOfSeveral_skipsThatVideoAndPlaysTheRest() =
    test {
      val tape = severalVideos(A, B)
      storeCopies(A)
      copies.script = listOf(ExportProgress.Failed(MediaError.NoSpace))

      val model = play(tape)

      assertFalse(model.state.value.load.failed)
      assertEquals(listOf(copies.copyOf(A)), deck.inserted)
      assertEquals(
        RowKind.Skipped,
        model.state.value.list.rows
          .last()
          .kind,
      )
    }

  @Test
  fun insert_downloadThatFailsOnATapeOfOne_failsTheTape() =
    test {
      val tape = severalVideos(A)
      downloads.pending[A] = PendingVideo(TapeLength)
      downloads.script = listOf(DownloadProgress.Failed)

      val model = play(tape)

      assertTrue(model.state.value.load.failed)
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun insert_copyBeingMade_showsItsProgressAndPlaysIt() =
    test {
      val tape = severalVideos(A)
      repository.setTrim(tape.id, tape.parts.single().id, from = 30.seconds, to = null)
      val copy = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }

      val model = play(tape)
      assertEquals(
        PlayerWait.Reason.Copying,
        model.state.value.load.wait
          ?.reason,
      )

      copy.send(ExportProgress.Running(0.4f, null))
      runCurrent()
      assertEquals(PlayerWait(PlayerWait.Reason.Copying, 0.4f), model.state.value.load.wait)
      assertFalse(model.state.value.load.failed)

      copy.send(ExportProgress.Finished(copies.copyOf(A)))
      copy.close()
      runCurrent()

      assertNull(model.state.value.load.wait)
      assertEquals(listOf(copies.copyOf(A)), deck.inserted)
    }

  @Test
  fun eject_whileTheCopyIsMade_stopsItAndLeavesWithNoWaitShown() =
    test {
      val tape = severalVideos(A)
      repository.setTrim(tape.id, tape.parts.single().id, from = 30.seconds, to = null)
      copies.live = Channel(Channel.UNLIMITED)
      val model = play(tape)
      assertEquals(
        PlayerWait.Reason.Copying,
        model.state.value.load.wait
          ?.reason,
      )

      model.eject()
      runCurrent()

      assertNull(model.state.value.load.wait)
      assertEquals(0, copies.making)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertEquals(0, deck.inserts)
    }

  @Test
  fun trim_whileTheTapeIsStillLoading_doesNothing() =
    test {
      val tape = severalVideos(A, B)
      copies.live = Channel(Channel.UNLIMITED)
      val model = play(tape)

      model.trim(ids(tape)[0])
      runCurrent()

      assertTrue(model.events.value.isEmpty())
      assertEquals(0, deck.inserts)
    }

  @Test
  fun indexWord_windingToAVideo_isItsNumberFromOne() {
    assertEquals(Res.string.osd_index to 4, indexWord(Transport.FastForward, 3))
    assertNull(indexWord(Transport.Playing, 3))
    assertNull(indexWord(Transport.Rewind, null))
  }

  @Test
  fun listTab_whileWindingToAnotherVideo_staysOnTheOneUnderTheCounter() =
    test {
      val tape = severalVideos(A, B, C)
      storeCopies(A, B, C)
      val model = play(tape)

      deck.update { it.copy(transport = Transport.FastForward, indexTarget = 2) }
      runCurrent()

      assertEquals(2, model.state.value.deck.indexTarget)
      assertEquals(PlayerListTab(number = 1, of = 3), model.state.value.listTab)
    }

  @Test
  fun insert_copyInterrupted_leavesQuietlyWithoutADialogAndMakesNoLaterCopy() =
    test {
      val tape = severalVideos(A, B)
      val copying = FakePrepareParts().also { it.copyResult = CopyOutcome.Failed(MediaError.Interrupted) }

      val model =
        newModel(tape.id, copying = copying).also {
          runCurrent()
        }

      assertFalse(model.state.value.load.failed)
      assertNull(model.state.value.load.wait)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertEquals(1, copying.copied.size)
      assertEquals(1, repository.current.size)
    }

  @Test
  fun insert_copyThatSaysWaiting_showsWaitingAndIsNotFailed() =
    test {
      val tape = severalVideos(A, B)
      val copying = FakePrepareParts().also { it.copyGate = CompletableDeferred() }

      val model =
        newModel(tape.id, copying = copying).also {
          runCurrent()
        }

      assertEquals(PlayerWait(PlayerWait.Reason.Waiting, 0f), model.state.value.load.wait)
      assertFalse(model.state.value.load.failed)
    }
}
