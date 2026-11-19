package com.pocketvcr.feature.deck.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.FakeExportActivity
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakePrepareVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.HeldCopy
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PlayWait
import com.pocketvcr.core.domain.tape.PlayedFile
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.files.DownloadProgress
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.held
import com.pocketvcr.feature.library.domain.DefaultPrepareParts
import com.pocketvcr.feature.library.domain.DefaultPrepareVideo
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.queueOf
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val A = VideoRef.File("a.mp4")
private val B = VideoRef.File("b.mp4")
private val Length = 10.minutes
private val Small = VideoInfo(Length, IntSize(1920, 1080), 30f)
private val Large = VideoInfo(Length, IntSize(3840, 2160), 30f)

class DefaultSourcePartsTest {
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber(ProbeOutcome.Playable(Small))
  private val copies = FakeTapeCopies()
  private val prepare = FakePrepareParts()
  private val access = FakeVideoAccess()
  private val downloads = FakeVideoDownloads()
  private val waits = mutableListOf<PlayWait?>()

  private fun sources(
    with: VideoProber = prober,
    queue: PrepareParts = prepare,
  ) = DefaultSourceParts(with, downloads, copies, queue, DefaultTapeAvailability(access))

  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), Length)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, Length, null) })
    repository.current
      .single()
      .parts
      .forEach { repository.setReady(tape.id, it.id, true) }
    return repository.current.single()
  }

  private suspend fun DefaultSourceParts.of(tape: Tape) = this(tape) { waits += it }

  @Test
  fun invoke_tapeOfOneWholeVideoUnder1080p_isTheOriginalAndMakesNoCopy() =
    runTest {
      val result = sources().of(tapeOf(A))

      val ready = assertIs<SourcedTape.Ready>(result)
      assertEquals(listOf<PlayedFile>(PlayedFile.Original), ready.parts.map { it.file })
      assertEquals(emptyList(), copies.made)
    }

  @Test
  fun invoke_tapeOfSeveralWithCopies_isEachCopyWithItsOwnProbedSize() =
    runTest {
      copies.store(A, Small)
      copies.store(B, Small)

      val ready = assertIs<SourcedTape.Ready>(sources().of(tapeOf(A, B)))

      assertEquals(listOf(A, B).map(copies::copyOf), ready.parts.map { it.part.video })
      assertEquals(List<PlayedFile>(2) { PlayedFile.Copy(IntSize(1920, 1080)) }, ready.parts.map { it.file })
    }

  @Test
  fun invoke_probeThatThrows_leavesThatVideoUnplayedAndTheOthersPlay() =
    runTest {
      copies.store(A, Small)
      copies.store(B, Small)
      val throwing =
        object : VideoProber {
          override suspend fun probe(video: VideoRef): ProbeOutcome =
            if (video == B) error("boom") else ProbeOutcome.Playable(Small)
        }
      val tape = tapeOf(A, B)

      val ready = assertIs<SourcedTape.Ready>(sources(throwing).of(tape))

      assertEquals(listOf(copies.copyOf(A)), ready.parts.map { it.part.video })
      assertEquals(setOf(tape.parts[1].id), ready.unplayed)
    }

  @Test
  fun invoke_videoThatIsGone_isGoneAndNotUnplayed() =
    runTest {
      copies.store(A, Small)
      access.gone = setOf(B)
      val tape = tapeOf(A, B)

      val ready = assertIs<SourcedTape.Ready>(sources().of(tape))

      assertEquals(setOf(tape.parts[1].id), ready.gone)
      assertEquals(emptySet(), ready.unplayed)
    }

  @Test
  fun invoke_videoShorterThanItsTrim_isFittedToTheProbedLength() =
    runTest {
      val shorter = VideoInfo(120.seconds, IntSize(1920, 1080), 30f)
      prober.outcomes[A] = ProbeOutcome.Playable(shorter)
      copies.store(A, shorter)
      val tape = tapeOf(A)
      repository.setTrim(tape.id, tape.parts.single().id, from = null, to = 500.seconds)

      val ready = assertIs<SourcedTape.Ready>(sources().of(repository.current.single()))

      assertEquals(
        120.seconds,
        ready.parts
          .single()
          .part.sourceLength,
      )
      assertNull(
        ready.parts
          .single()
          .part.to,
      )
    }

  @Test
  fun invoke_copyThatCannotBeMade_failsWithWhy() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      prepare.copyResult = CopyOutcome.Failed(MediaError.NoSpace)

      val result = sources().of(tapeOf(A))

      assertEquals(SourcedTape.Failed(MediaError.NoSpace), result)
      assertEquals(1, prepare.copied.size)
    }

  @Test
  fun invoke_copyMadeByTheQueue_showsWaitingThenItsFractionAndEndsWithNoWait() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      prepare.steps = { listOf(PrepareProgress.Copying(0.5f)) }
      prepare.copyResult = CopyOutcome.Prepared(copies.copyOf(A), IntSize(1920, 1080), Small.duration)

      assertIs<SourcedTape.Ready>(sources().of(tapeOf(A)))

      assertEquals(listOf(PlayWait.Waiting, PlayWait.Copying(0.5f)), waits.filterNotNull())
      assertNull(waits.last())
    }

  @Test
  fun invoke_joinedCopyThatSaysWaitingAgain_neverTakesTheShownFigureBack() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      prepare.steps =
        {
          listOf(
            PrepareProgress.Copying(0.5f),
            PrepareProgress.Waiting,
            PrepareProgress.Copying(0.2f),
            PrepareProgress.Copying(0.7f),
          )
        }
      prepare.copyResult = CopyOutcome.Prepared(copies.copyOf(A), IntSize(1920, 1080), Small.duration)

      assertIs<SourcedTape.Ready>(sources().of(tapeOf(A)))

      assertEquals(
        listOf(PlayWait.Waiting, PlayWait.Copying(0.5f), PlayWait.Copying(0.7f)),
        waits.filterNotNull(),
      )
    }

  @Test
  fun invoke_copyAlreadyHeld_isGivenWithNoWait() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      prepare.holding = { HeldCopy(copies.copyOf(it.video), IntSize(1920, 1080), it.sourceLength) }

      assertIs<SourcedTape.Ready>(sources().of(tapeOf(A)))

      assertEquals(listOf<PlayWait?>(null), waits)
      assertEquals(emptyList(), prepare.copied)
    }

  @Test
  fun invoke_untrimmedPartOfATapeOfSeveralWithNoCopy_isPreparedAsAlwaysCopiedAndPlaysFromItsCopy() =
    runTest {
      val video = FakePrepareVideo().also { it.onPrepared = { part -> copies.store(part.video, Small) } }
      val queue =
        queueOf(video, repository, copies, prober, FakeExportBackground(), backgroundScope, downloads = downloads)
      runCurrent()
      copies.store(A, Small)
      val tape = tapeOf(A, B)
      video.script[tape.parts[1].id] = listOf(PrepareProgress.Ready)

      val result = sources(queue = queue).of(tape)
      runCurrent()

      assertEquals(listOf(CopyRule.Always), video.requests.map { it.rule })
      val ready = assertIs<SourcedTape.Ready>(result)
      assertEquals(List<PlayedFile>(2) { PlayedFile.Copy(IntSize(1920, 1080)) }, ready.parts.map { it.file })
      assertEquals(copies.copyOf(B), ready.parts[1].part.video)
    }

  @Test
  fun invoke_leavingWhileAnotherAskerWaitsForTheSameCopy_goesOnAndTheOtherGetsIt() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      val live = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }
      val queue =
        queueOf(
          DefaultPrepareVideo(repository, downloads, prober, copies, FakeExportActivity(), FakeExportBackground()),
          repository,
          copies,
          prober,
          FakeExportBackground(),
          backgroundScope,
          downloads = downloads,
        )
      runCurrent()
      val tape = tapeOf(A)
      val part = tape.parts.single()
      val player = backgroundScope.launch { sources(queue = queue).of(tape) }
      runCurrent()
      val other = backgroundScope.async { queue.copyFor(tape.id, part) }
      runCurrent()

      player.cancel()
      runCurrent()

      assertEquals(1, copies.making)
      live.send(ExportProgress.Finished(copies.copyOf(A)))
      live.close()
      runCurrent()
      assertIs<CopyOutcome.Prepared>(other.await())
    }

  @Test
  fun invoke_leavingWithNoOtherAsker_stopsTheCopy() =
    runTest {
      prober.outcome = ProbeOutcome.Playable(Large)
      copies.live = Channel(Channel.UNLIMITED)
      val queue =
        queueOf(
          DefaultPrepareVideo(repository, downloads, prober, copies, FakeExportActivity(), FakeExportBackground()),
          repository,
          copies,
          prober,
          FakeExportBackground(),
          backgroundScope,
          downloads = downloads,
        )
      runCurrent()
      val tape = tapeOf(A)
      val player = backgroundScope.launch { sources(queue = queue).of(tape) }
      runCurrent()
      assertEquals(1, copies.making)

      player.cancel()
      runCurrent()

      assertEquals(0, copies.making)
    }

  @Test
  fun invoke_copyThatIsInterrupted_failsTheTapeAndMakesNoLaterCopy() =
    runTest {
      prepare.copyResult = CopyOutcome.Failed(MediaError.Interrupted)

      val result = sources().of(tapeOf(A, B))

      assertEquals(SourcedTape.Failed(MediaError.Interrupted), result)
      assertEquals(1, prepare.copied.size)
    }

  @Test
  fun invoke_copyTheQueueAdoptedWhenThePlayerLeaves_endsTheWaitAtOnceAndGoesOnForTheNextInsert() =
    runTest {
      copies.store(B, Small)
      val live = Channel<ExportProgress>(Channel.UNLIMITED).also { copies.live = it }
      val tape = tapeOf(A, B)
      val queue =
        queueOf(
          DefaultPrepareVideo(repository, downloads, prober, copies, FakeExportActivity(), FakeExportBackground()),
          repository,
          copies,
          prober,
          FakeExportBackground(),
          backgroundScope,
          downloads = downloads,
        )
      runCurrent()
      assertEquals(1, copies.making)
      val player = backgroundScope.launch { sources(queue = queue).of(tape) }
      runCurrent()
      assertEquals(PlayWait.Waiting, waits.filterNotNull().first())

      player.cancel()
      runCurrent()

      assertNull(waits.last())
      assertEquals(1, copies.making)
      live.send(ExportProgress.Finished(copies.copyOf(A)))
      live.close()
      runCurrent()
      waits.clear()
      val again = assertIs<SourcedTape.Ready>(sources(queue = queue).of(tape))
      assertEquals(List<PlayedFile>(2) { PlayedFile.Copy(IntSize(1920, 1080)) }, again.parts.map { it.file })
      assertEquals(listOf<PlayWait?>(), waits.filterNotNull())
    }

  @Test
  fun invoke_videoInICloudWhoseCopyIsHeld_playsTheCopyAndNeitherFetchesNorReadsTheVideo() =
    runTest {
      copies.store(A, Small)
      copies.store(B, Small)
      val tape = tapeOf(A, B)
      downloads.pending[B] = PendingVideo(Length)
      downloads.script = listOf(DownloadProgress.Failed)
      prepare.holding = { part -> copies.held(part, prober, downloads) }

      val ready = assertIs<SourcedTape.Ready>(sources().of(tape))

      assertEquals(listOf(A, B).map(copies::copyOf), ready.parts.map { it.part.video })
      assertEquals(emptySet(), ready.unplayed)
      assertEquals(0, prober.probed.count { it == B })
      assertEquals(0, waits.count { it is PlayWait.Downloading })
      assertEquals(mapOf(tape.parts[0].id to Length, tape.parts[1].id to Length), ready.probed)
    }

  @Test
  fun invoke_tapeOfOneOver1080pInICloudWhoseCopyIsHeld_playsTheCopyAndFetchesNothing() =
    runTest {
      copies.store(A, Large)
      val tape = tapeOf(A)
      downloads.pending[A] = PendingVideo(Length)
      downloads.script = listOf(DownloadProgress.Failed)

      val ready = assertIs<SourcedTape.Ready>(sources().of(tape))

      assertEquals(listOf(copies.copyOf(A)), ready.parts.map { it.part.video })
      assertEquals(0, waits.count { it is PlayWait.Downloading })
      assertEquals(emptyList(), downloads.downloaded)
    }

  @Test
  fun invoke_asksOnceOfEachVideoWhetherItIsOnTheDevice() =
    runTest {
      copies.store(A, Small)
      val tape = tapeOf(A, B)
      downloads.pending[A] = PendingVideo(Length)
      downloads.pending[B] = PendingVideo(Length)

      sources().of(tape)

      assertEquals(listOf(A, B), downloads.asked.sortedBy { it.toString() })
      assertEquals(listOf<VideoRef>(B), downloads.downloaded)
    }

  @Test
  fun invoke_videoInICloudWithNoCopy_isStillFetched() =
    runTest {
      copies.store(A, Small)
      val tape = tapeOf(A, B)
      downloads.pending[B] = PendingVideo(Length)

      sources().of(tape)

      assertEquals(listOf<VideoRef>(B), downloads.downloaded)
    }

  @Test
  fun invoke_aTrimmedVideoThatIsShorterNow_isFittedToItWhenItPlaysFromItsCopy() =
    runTest {
      val shorter = Small.copy(duration = 5.minutes)
      prober.outcomes[A] = ProbeOutcome.Playable(shorter)
      copies.store(A, shorter)
      copies.store(B, Small)
      val tape = tapeOf(A, B)
      repository.setTrim(tape.id, tape.parts[0].id, from = 1.minutes, to = 8.minutes)

      val ready = assertIs<SourcedTape.Ready>(sources().of(repository.current.single()))

      val played = ready.parts.first().part
      assertEquals(5.minutes, played.sourceLength)
      assertNull(played.to)
      assertEquals(1.minutes, played.from)
    }
}
