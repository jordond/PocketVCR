package com.pocketvcr.core.domain.export

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportInputsOutcome
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.copies.held
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Tape = TapeId("tape")
private val Info = videoInfo(3.minutes)
private val CopySize = IntSize(1280, 720)

class DefaultExportInputsTest {
  private val prober = FakeVideoProber(ProbeOutcome.Playable(Info))
  private val copies = FakeTapeCopies()
  private val prepare = FakePrepareParts()
  private val downloads = FakeVideoDownloads()
  private val inputs = DefaultExportInputs(prepare, copies, prober, downloads)

  init {
    prepare.holding = { part -> copies.held(part, prober, downloads) }
  }

  private fun part(
    name: String,
    ready: Boolean = true,
  ): TapePart = wholeVideo(PartId(name), VideoRef.File("$name.mp4"), 3.minutes, ready = ready)

  private fun test(body: suspend TestScope.() -> Unit) = runTest(StandardTestDispatcher()) { body() }

  // Plays at [CopySize].
  private fun store(part: TapePart) {
    copies.store(part.video, Info)
    prober.outcomes[copies.copyOf(part.video)] = ProbeOutcome.Playable(Info.copy(displaySize = CopySize))
  }

  @Test
  fun made_fromTheOriginals_isTheOriginalsAndAsksNothing() =
    test {
      val laid = inputs.made(Tape, listOf(part("a")), ExportFrom.Originals) { error("nothing is made") }

      val ready = assertIs<ExportInputsOutcome.Ready>(laid)
      assertEquals(PlayedFile.Original, ready.parts.single().file)
      assertEquals(emptyList(), prober.probed)
      assertEquals(emptyList(), prepare.copied)
    }

  @Test
  fun made_fromTheCopies_laysEachFromItsStoredCopyAtTheCopysSize() =
    test {
      val a = part("a")
      val b = part("b")
      listOf(a, b).forEach(::store)
      val seen = mutableListOf<Float>()

      val laid =
        assertIs<ExportInputsOutcome.Ready>(inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it })

      assertEquals(listOf(copies.copyOf(a.video), copies.copyOf(b.video)), laid.parts.map { it.part.video })
      assertEquals(listOf(PlayedFile.Copy(CopySize), PlayedFile.Copy(CopySize)), laid.parts.map { it.file })
      assertEquals(emptyList(), prepare.copied)
      assertEquals(emptyList(), seen)
    }

  @Test
  fun made_fromTheCopies_keepsTheTrimOfEachPart() =
    test {
      val trimmed = part("a").copy(from = 10.seconds, to = 70.seconds)
      store(trimmed)

      val laid = assertIs<ExportInputsOutcome.Ready>(inputs.made(Tape, listOf(trimmed), ExportFrom.Copies) {})

      assertEquals(
        10.seconds,
        laid.parts
          .single()
          .part.from,
      )
      assertEquals(
        60.seconds,
        laid.parts
          .single()
          .part.length,
      )
    }

  @Test
  fun made_aVideoMarkedReadyWithNoCopy_hasItMadeAndAnnouncesEachCopyItWaitsFor() =
    test {
      val a = part("a", ready = true)
      val b = part("b", ready = true)
      prepare.onCopy = { store(it) }
      val seen = mutableListOf<Float>()

      val laid = inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it }

      assertIs<ExportInputsOutcome.Ready>(laid)
      assertEquals(listOf(a, b), prepare.copied)
      assertEquals(listOf(0f, 0.5f, 0.5f, 1f), seen)
    }

  @Test
  fun made_aCopyMadeFromAVideoThatHasChanged_isMadeAgain() =
    test {
      val a = part("a")
      copies.store(a.video, Info.copy(duration = 1.minutes))
      prepare.onCopy = { store(it) }

      val laid = inputs.made(Tape, listOf(a), ExportFrom.Copies) {}

      assertIs<ExportInputsOutcome.Ready>(laid)
      assertEquals(listOf(a), prepare.copied)
    }

  @Test
  fun made_aStoredCopyThatDoesNotPlay_isMadeAgain() =
    test {
      val a = part("a")
      store(a)
      prober.outcomes[copies.copyOf(a.video)] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      prepare.onCopy = { prober.outcomes[copies.copyOf(it.video)] = ProbeOutcome.Playable(Info) }

      val laid = inputs.made(Tape, listOf(a), ExportFrom.Copies) {}

      assertIs<ExportInputsOutcome.Ready>(laid)
      assertEquals(listOf(a), prepare.copied)
    }

  @Test
  fun made_aCopyThatCannotBeMade_failsWithItsReasonAndStopsAtThatVideo() =
    test {
      val a = part("a")
      val b = part("b")
      prepare.copyResult = CopyOutcome.Failed(MediaError.NoSpace)

      val laid = inputs.made(Tape, listOf(a, b), ExportFrom.Copies) {}

      assertEquals(ExportInputsOutcome.Failed(MediaError.NoSpace), laid)
      assertEquals(listOf(a), prepare.copied)
    }

  @Test
  fun made_aCopyThatFailsAfterEarlierCopiesReported_endsWithoutReportingOne() =
    test {
      val a = part("a")
      val b = part("b")
      prepare.onCopy = { made ->
        if (made.id == a.id) store(made) else prepare.copyResult = CopyOutcome.Failed(MediaError.NoSpace)
      }
      val seen = mutableListOf<Float>()

      val laid = inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it }

      assertEquals(ExportInputsOutcome.Failed(MediaError.NoSpace), laid)
      assertEquals(listOf(a, b), prepare.copied)
      assertTrue(seen.isNotEmpty() && seen.none { it >= 1f }, "reported $seen")
    }

  @Test
  fun made_aCopyThatHadToBeMade_isLaidFromTheCopyTheQueueGaveAtItsSize() =
    test {
      val a = part("a")
      prepare.copyResult = CopyOutcome.Prepared(VideoRef.File("made.mp4"), IntSize(640, 360), Info.duration)

      val laid = assertIs<ExportInputsOutcome.Ready>(inputs.made(Tape, listOf(a), ExportFrom.Copies) {})

      assertEquals(
        VideoRef.File("made.mp4"),
        laid.parts
          .single()
          .part.video,
      )
      assertEquals(PlayedFile.Copy(IntSize(640, 360)), laid.parts.single().file)
    }

  @Test
  fun made_aVideoThatCannotBeProbed_failsInsteadOfFallingBackToTheOriginal() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)
      prepare.copyResult = CopyOutcome.Failed(MediaError.Unreadable)

      val laid = inputs.made(Tape, listOf(part("a")), ExportFrom.Copies) {}

      assertEquals(ExportInputsOutcome.Failed(MediaError.Unreadable), laid)
    }

  @Test
  fun made_aCopyCutShort_isMadeAgain() =
    test {
      val a = part("a")
      copies.store(a.video, Info)
      prober.outcomes[copies.copyOf(a.video)] = ProbeOutcome.Playable(Info.copy(duration = 1.minutes))
      prepare.onCopy = { store(it) }

      val laid = inputs.made(Tape, listOf(a), ExportFrom.Copies) {}

      assertIs<ExportInputsOutcome.Ready>(laid)
      assertEquals(listOf(a), prepare.copied)
    }

  @Test
  fun made_whileACopyIsMade_reportsHowFarTheCopiesAre() =
    test {
      val a = part("a")
      val b = part("b")
      store(a)
      prepare.onCopy = { store(it) }
      val seen = mutableListOf<Float>()

      inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it }

      assertEquals(listOf(0.5f, 1f), seen)
    }

  @Test
  fun made_aMadeCopyThenAHeldOne_endsAtOne() =
    test {
      val a = part("a")
      val b = part("b")
      store(b)
      prepare.onCopy = { store(it) }
      val seen = mutableListOf<Float>()

      inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it }

      assertEquals(listOf(0f, 0.5f, 1f), seen)
    }

  @Test
  fun made_stepsOfTheCopies_areMappedToHowFarAndNeverGoBack() =
    test {
      val a = part("a")
      val b = part("b")
      prepare.onCopy = { store(it) }
      prepare.steps = { made ->
        if (made.id == a.id) {
          listOf(
            PrepareProgress.Copying(0.5f),
            PrepareProgress.Waiting,
            PrepareProgress.Downloading(1f),
            PrepareProgress.Copying(0f),
            PrepareProgress.Ready,
          )
        } else {
          listOf(PrepareProgress.Copying(0.5f), PrepareProgress.Ready)
        }
      }
      val seen = mutableListOf<Float>()

      inputs.made(Tape, listOf(a, b), ExportFrom.Copies) { seen += it }

      assertEquals(listOf(0f, 0.25f, 0.25f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.75f, 1f, 1f), seen)
      assertEquals(seen.sorted(), seen)
    }

  @Test
  fun found_fromTheCopies_usesTheStoredCopyAndTheOriginalForAVideoWithNone() =
    test {
      val a = part("a")
      val b = part("b")
      store(a)

      val laid = inputs.found(listOf(a, b), ExportFrom.Copies)

      assertEquals(PlayedFile.Copy(CopySize), laid[0].file)
      assertEquals(copies.copyOf(a.video), laid[0].part.video)
      assertEquals(PartToPlay.original(b).file, laid[1].file)
      assertEquals(b.video, laid[1].part.video)
      assertTrue(prepare.copied.isEmpty())
      assertTrue(copies.made.isEmpty())
    }

  @Test
  fun found_aTrimmedVideoWithNoCopyThatIsShorterNow_isFittedToWhatItMeasuresAsItsCopyWillBe() =
    test {
      val trimmed = part("a").copy(from = 10.seconds, to = 170.seconds)
      prober.outcomes[trimmed.video] = ProbeOutcome.Playable(Info.copy(duration = 2.minutes))

      val laid = inputs.found(listOf(trimmed), ExportFrom.Copies)

      assertEquals(PlayedFile.Original, laid.single().file)
      assertEquals(trimmed.fitted(2.minutes), laid.single().part)
      assertEquals(listOf(trimmed.video), prober.probed)
    }

  @Test
  fun found_aVideoWithNoCopyThatIsNotOnTheDevice_isLaidAsItIsStoredAndIsNotRead() =
    test {
      val away = part("a")
      downloads.pending[away.video] = PendingVideo(3.minutes)

      val laid = inputs.found(listOf(away), ExportFrom.Copies)

      assertEquals(away, laid.single().part)
      assertEquals(emptyList(), prober.probed)
      assertEquals(listOf(away.video), downloads.asked)
    }

  @Test
  fun found_aVideoThatIsGoneWithItsCopyHeld_isLaidFromTheCopy() =
    test {
      val gone = part("a")
      store(gone)
      prober.outcomes[gone.video] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val laid = inputs.found(listOf(gone), ExportFrom.Copies)

      assertEquals(PlayedFile.Copy(CopySize), laid.single().file)
      assertEquals(copies.copyOf(gone.video), laid.single().part.video)
    }

  @Test
  fun made_aVideoThatIsGoneWithItsCopyHeld_isTheCopyAndNothingIsMade() =
    test {
      val gone = part("a")
      store(gone)
      prober.outcomes[gone.video] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val laid = assertIs<ExportInputsOutcome.Ready>(inputs.made(Tape, listOf(gone), ExportFrom.Copies) {})

      assertEquals(
        copies.copyOf(gone.video),
        laid.parts
          .single()
          .part.video,
      )
      assertTrue(prepare.copied.isEmpty())
    }

  @Test
  fun found_fromTheOriginals_isTheOriginals() =
    test {
      val laid = inputs.found(listOf(part("a")), ExportFrom.Originals)

      assertEquals(PlayedFile.Original, laid.single().file)
    }

  // Shorter than the tape stored it, with its copy.
  private fun shorten(
    part: TapePart,
    to: kotlin.time.Duration,
  ) {
    val now = Info.copy(duration = to)
    prober.outcomes[part.video] = ProbeOutcome.Playable(now)
    copies.store(part.video, now)
    prober.outcomes[copies.copyOf(part.video)] = ProbeOutcome.Playable(now.copy(displaySize = CopySize))
  }

  @Test
  fun made_aTrimmedVideoThatIsShorterNow_isFittedToTheVideoAsThePlayerFitsIt() =
    test {
      val trimmed = part("a").copy(from = 10.seconds, to = 170.seconds)
      shorten(trimmed, to = 2.minutes)

      val laid = assertIs<ExportInputsOutcome.Ready>(inputs.made(Tape, listOf(trimmed), ExportFrom.Copies) {})

      assertEquals(trimmed.fitted(2.minutes).copy(video = copies.copyOf(trimmed.video)), laid.parts.single().part)
      assertEquals(
        2.minutes,
        laid.parts
          .single()
          .part.sourceLength,
      )
    }

  @Test
  fun found_aTrimmedVideoThatIsShorterNow_isFittedToTheVideoForTheEstimate() =
    test {
      val trimmed = part("a").copy(from = 10.seconds, to = 170.seconds)
      shorten(trimmed, to = 2.minutes)

      val laid = inputs.found(listOf(trimmed), ExportFrom.Copies)

      assertEquals(trimmed.fitted(2.minutes).copy(video = copies.copyOf(trimmed.video)), laid.single().part)
    }

  @Test
  fun made_asksForEachCopyUnderTheExportsOwnCover() =
    test {
      val a = part("a")
      val b = part("b")
      prepare.onCopy = ::store

      inputs.made(Tape, listOf(a, b), ExportFrom.Copies) {}

      assertEquals(listOf(CopyCover.Askers, CopyCover.Askers), prepare.covers)
    }
}
