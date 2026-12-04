package com.pocketvcr.core.platform.media.copies

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.TapeExporter
import com.pocketvcr.core.platform.storage.SystemDirectories
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.core.platform.video.Unstamped
import com.pocketvcr.core.platform.video.VideoSourceStamp
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private class WritingExporter : TapeExporter {
  var calls = 0
  val started = Channel<Unit>(Channel.UNLIMITED)
  var gate: CompletableDeferred<Unit>? = null
  var failWith: MediaError? = null
  var waitFirst = false
  var writes = true
  val outputs = mutableListOf<String>()

  override fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress> =
    flow {
      calls++
      if (waitFirst) emit(ExportProgress.Waiting)
      val file = File((output as VideoRef.File).path)
      outputs += file.name
      if (writes) file.writeText("partial")
      started.trySend(Unit)
      gate?.await()
      val failure = failWith
      if (failure != null) emit(ExportProgress.Failed(failure)) else emit(ExportProgress.Finished(output))
    }

  override fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> = error("not an export")

  override suspend fun estimate(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Long? = null

  override suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
  ): Int? = null

  override suspend fun wholeVideoShortSide(
    parts: List<PartToPlay>,
    from: ExportFrom,
  ): Int? = null

  override suspend fun writtenHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    leader: Boolean,
  ): Int? = null
}

class DefaultTapeCopiesTest {
  private val directory = createTempDirectory("copies").toFile()
  private val exporter = WritingExporter()
  private val identity = FakeVideoIdentity()
  private var sourceStamp: String? = "10-20"
  private val copies =
    DefaultTapeCopies(
      exporter,
      identity,
      VideoSourceStamp { sourceStamp },
      Dispatchers.IO,
      SystemDirectories(FileSystem.SYSTEM),
    ) {
      onDirectory?.invoke()
      PlatformFile(directory)
    }

  // Runs once, the next time the copies look up their directory.
  private var onDirectory: (() -> Unit)? = null
    get() = field.also { field = null }
  private val video: VideoRef = VideoRef.File("a.mp4")
  private val other: VideoRef = VideoRef.File("b.mp4")
  private val info = VideoInfo(1.minutes, IntSize(1920, 1080), frameRate = 30f)

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  private fun names() = directory.list().orEmpty().sorted()

  private fun wholeName() = copyFileName(identity.key(video), "${info.copyStamp().value}-$sourceStamp")

  private suspend fun make(
    video: VideoRef = this.video,
    info: VideoInfo = this.info,
  ) = copies.make(video, info).toList()

  private fun blocking(body: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(10.seconds) { body() } }

  @Test
  fun copyFileName_isTheHashedKeyAndTheStamp() {
    val name = copyFileName(VideoKey("file:/some/where/a.mp4"), "1800f-1920x1080-1-2")

    assertTrue(Regex("[0-9a-f]{16}-1800f-1920x1080-1-2\\.mp4").matches(name), name)
    assertEquals(name, copyFileName(VideoKey("file:/some/where/a.mp4"), "1800f-1920x1080-1-2"))
  }

  @Test
  fun make_writesTheCopyAndFindReturnsIt() =
    blocking {
      val result = make()

      val done = result.last() as ExportProgress.Finished
      assertEquals(done.output, copies.find(video, info))
      assertEquals(1, names().size)
      assertTrue(names().single().endsWith(".mp4"))
    }

  @Test
  fun make_noDirectoryYet_makesItAndWritesTheCopy() =
    blocking {
      directory.deleteRecursively()

      val result = make()

      assertIs<ExportProgress.Finished>(result.last(), result.toString())
      assertEquals(1, names().size)
    }

  @Test
  fun make_copyCannotBePutInPlace_endsFailedAndDoesNotThrow() =
    blocking {
      exporter.writes = false

      val result = make()

      assertIs<ExportProgress.Failed>(result.last(), result.toString())
      assertEquals(emptyList(), names())
      assertNull(copies.find(video, info))
    }

  @Test
  fun make_directoryCannotBeMade_endsFailedAndDoesNotThrow() =
    blocking {
      directory.deleteRecursively()
      directory.writeText("not a directory")

      val result = make()

      assertIs<ExportProgress.Failed>(result.last(), result.toString())
      assertEquals(0, exporter.calls)
      directory.delete()
    }

  @Test
  fun find_aVideoWhoseLengthSizeOrFileChanged_isNull() =
    blocking {
      make()

      assertNull(copies.find(video, info.copy(duration = 2.minutes)))
      assertNull(copies.find(video, info.copy(displaySize = IntSize(1280, 720))))
      sourceStamp = "10-21"
      assertNull(copies.find(video, info))
      sourceStamp = "10-20"
      assertNotNull(copies.find(video, info))
    }

  @Test
  fun find_aLengthAMillisecondOff_stillFindsTheCopy() =
    blocking {
      make()

      assertNotNull(copies.find(video, info.copy(duration = 1.minutes + 1.milliseconds)))
    }

  @Test
  fun find_aCopyThatIsStillBeingMade_isNotFoundAndIsWrittenAside() =
    blocking {
      exporter.gate = CompletableDeferred()
      val job = launch { make() }
      exporter.started.receive()

      assertNull(copies.find(video, info))
      assertFalse(copies.holds(video))
      assertNull(copies.storedFor(video))
      assertEquals(CopyFileKind.Aside, copyFileKind(names().single()))

      exporter.gate?.complete(Unit)
      job.join()
      assertEquals(CopyFileKind.Whole, copyFileKind(names().single()))
      assertTrue(copies.holds(video))
    }

  @Test
  fun make_handsTheExporterANameThatEndsAsACopyDoes_soThePlatformCanReadItBack() =
    blocking {
      make()

      assertTrue(exporter.outputs.single().endsWith(".part.mp4"), exporter.outputs.single())
    }

  @Test
  fun asideFileName_isNeverTakenForAWholeCopy_andAWholeCopyIsNeverTakenForAnAsideOne() {
    val whole = copyFileName(VideoKey("file:/some/where/a.mp4"), "1800f-1920x1080-1-2")
    val aside = asideFileName(whole)

    assertEquals(whole.removeSuffix(".mp4") + ".part.mp4", aside)
    assertEquals(CopyFileKind.Whole, copyFileKind(whole))
    assertEquals(CopyFileKind.Aside, copyFileKind(aside))
    assertEquals(CopyFileKind.Whole, copyFileKind(copyFileName(VideoKey("a"), "1800f-1920x1080-$Unstamped")))
  }

  @Test
  fun copyFileKind_theNameACopyWasOnceWrittenUnderOrNoCopysName_isNeither() {
    val whole = copyFileName(VideoKey("a"), "1f-1x1-1-2")

    assertNull(copyFileKind("$whole.part"))
    assertNull(copyFileKind("1234.mp4"))
    assertNull(copyFileKind(whole.removeSuffix(".mp4")))
    assertNull(copyFileKind(whole.replaceFirst('-', '_')))
  }

  @Test
  fun holds_anAsideFileLeftWhereAWholeCopyWouldBe_isFalseWhetherOrNotTheVideoCanBeStamped() =
    blocking {
      val whole = wholeName()
      File(directory, asideFileName(whole)).writeText("x")
      File(directory, "$whole.part").writeText("x")

      assertFalse(copies.holds(video))
      assertNull(copies.find(video, info))
      sourceStamp = null
      assertFalse(copies.holds(video))
      assertNull(copies.storedFor(video))
    }

  @Test
  fun make_overFilesLeftAsideByAnEarlierRun_leavesOnlyTheWholeCopy() =
    blocking {
      val whole = wholeName()
      File(directory, asideFileName(whole)).writeText("stale")
      File(directory, "$whole.part").writeText("stale")

      make()

      assertEquals(listOf(whole), names())
    }

  @Test
  fun delete_whileTheCopyIsBeingMade_takesAnOldAsideNameAndLeavesTheFileBeingWritten() =
    blocking {
      val whole = wholeName()
      File(directory, "$whole.part").writeText("stale")
      exporter.gate = CompletableDeferred()
      val job = launch { make() }
      exporter.started.receive()

      copies.delete(video)

      assertEquals(listOf(asideFileName(whole)), names())
      exporter.gate?.complete(Unit)
      job.join()
      assertEquals(listOf(whole), names())
    }

  @Test
  fun delete_whenNothingIsMakingTheCopy_takesWholeAndAsideFilesOldAndNew() =
    blocking {
      make()
      File(directory, asideFileName(wholeName())).writeText("stale")
      File(directory, "${wholeName()}.part").writeText("stale")

      copies.delete(video)

      assertEquals(emptyList(), names())
    }

  @Test
  fun make_ofAChangedVideo_keepsTheOldCopyUntilTheNewOneIsInPlace() =
    blocking {
      make()
      val changed = info.copy(duration = 2.minutes)
      exporter.gate = CompletableDeferred()
      val job = launch { make(info = changed) }
      exporter.started.receive()

      assertNotNull(copies.find(video, info))

      exporter.gate?.complete(Unit)
      job.join()
      assertNull(copies.find(video, info))
      assertNotNull(copies.find(video, changed))
      assertEquals(1, names().size)
    }

  @Test
  fun make_cancelled_leavesNothingBehind() =
    blocking {
      exporter.gate = CompletableDeferred()
      val job = launch { make() }
      exporter.started.receive()

      job.cancel()
      job.join()

      assertEquals(emptyList(), names())
    }

  @Test
  fun make_thatFails_leavesNothingBehind() =
    blocking {
      exporter.failWith = MediaError.NoSpace

      val result = make()

      assertEquals(ExportProgress.Failed(MediaError.NoSpace), result.last())
      assertEquals(emptyList(), names())
    }

  @Test
  fun make_ofACopyAnotherCallerIsMaking_waitsForItAndFinishesWithThatCopy() =
    blocking {
      exporter.gate = CompletableDeferred()
      val first = launch { make() }
      exporter.started.receive()
      val waiting = CompletableDeferred<Unit>()
      val second = async { copies.make(video, info).onEach { waiting.complete(Unit) }.toList() }
      waiting.await()

      exporter.gate?.complete(Unit)
      first.join()
      val joined = second.await()

      assertEquals(1, exporter.calls)
      assertEquals(ExportProgress.Waiting, joined.first())
      assertEquals(copies.find(video, info), (joined.last() as ExportProgress.Finished).output)
    }

  @Test
  fun delete_removesEveryStampOfThatVideoAndNoOtherVideo() =
    blocking {
      make()
      make(info = info.copy(duration = 2.minutes))
      make(other)
      assertEquals(2, names().size)

      copies.delete(video)

      assertEquals(1, names().size)
      assertNotNull(copies.find(other, info))
    }

  @Test
  fun deleteAllExcept_keepsTheListedVideosAndSweepsAHalfWrittenFileNothingIsMaking() =
    blocking {
      make()
      make(other)
      val left =
        listOf(
          "0000000000000000-1f-1x1-x.part.mp4",
          "0000000000000000-1f-1x1-x.mp4.part",
          asideFileName(wholeName()),
          "${wholeName()}.part",
          "1234.mp4",
        ).map { File(directory, it).apply { writeText("x") } }

      copies.deleteAllExcept(setOf(identity.key(video)))

      assertNotNull(copies.find(video, info))
      assertNull(copies.find(other, info))
      assertEquals(emptyList(), left.filter { it.exists() })
      assertEquals(listOf(wholeName()), names())
    }

  @Test
  fun deleteAllExcept_leavesTheFileOfACopyThatIsBeingMade() =
    blocking {
      exporter.gate = CompletableDeferred()
      val job = launch { make() }
      exporter.started.receive()

      copies.deleteAllExcept(emptySet())

      assertEquals(listOf(asideFileName(wholeName())), names())
      exporter.gate?.complete(Unit)
      job.join()
    }

  @Test
  fun deleteAllExcept_aMakeThatStartsDuringTheSweep_waitsForItAndKeepsItsCopy() =
    blocking {
      var made: Job? = null
      var result: List<ExportProgress> = emptyList()
      onDirectory = {
        made = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) { result = make() }
        assertTrue(exporter.started.tryReceive().isFailure, "the make was not held off")
      }

      copies.deleteAllExcept(emptySet())
      made?.join()

      assertIs<ExportProgress.Finished>(result.last(), "$result")
      assertEquals(listOf(wholeName()), names())
    }

  @Test
  fun delete_aMakeThatStartsDuringTheSweep_waitsForItAndKeepsItsCopy() =
    blocking {
      var made: Job? = null
      var result: List<ExportProgress> = emptyList()
      onDirectory = {
        made = launch(Dispatchers.IO, start = CoroutineStart.UNDISPATCHED) { result = make() }
        assertTrue(exporter.started.tryReceive().isFailure, "the make was not held off")
      }

      copies.delete(video)
      made?.join()

      assertIs<ExportProgress.Finished>(result.last(), "$result")
      assertEquals(listOf(wholeName()), names())
    }

  @Test
  fun aVideoThePlatformCannotReachNow_isNotFoundAndNotCopied_whileOneItCannotStampIsStable() =
    blocking {
      make()
      sourceStamp = null

      assertNull(copies.find(video, info))
      assertEquals(ExportProgress.Failed(MediaError.Unreadable), make().last())
      assertEquals(1, exporter.calls)

      sourceStamp = Unstamped
      make()
      assertEquals(2, exporter.calls)
      make()
      assertEquals(2, exporter.calls)
      assertNotNull(copies.find(video, info))
    }

  @Test
  fun make_behindAnExport_passesTheExportersWaitingOnSoAPlayerCanShowIt() =
    blocking {
      exporter.waitFirst = true

      val result = make()

      assertEquals(ExportProgress.Waiting, result.first())
      assertIs<ExportProgress.Finished>(result.last())
    }

  @Test
  fun holds_isTrueOnlyForAWholeCopyOfThatVideoWhateverItWasMadeFrom() =
    blocking {
      assertFalse(copies.holds(video))
      make()
      assertTrue(copies.holds(video))
      assertFalse(copies.holds(other))
    }

  @Test
  fun holds_aCopyOfAVideoThatHasBeenEditedSince_isFalse() =
    blocking {
      make()

      sourceStamp = "10-21"

      assertFalse(copies.holds(video))
      sourceStamp = "10-20"
      assertTrue(copies.holds(video))
    }

  @Test
  fun holds_aVideoThePlatformCannotReachNow_isStillTrueForTheCopyMadeWhenItCould() =
    blocking {
      make()

      sourceStamp = null

      assertTrue(copies.holds(video))
      assertNotNull(copies.storedFor(video))
    }

  @Test
  fun holds_aVideoThatIsStampedAsHavingNothingToTellItBy_missesTheCopyMadeUnderItsStamp() =
    blocking {
      make()

      sourceStamp = Unstamped

      assertFalse(copies.holds(video))
    }

  @Test
  fun storedFor_isTheCopyThatFindGives() =
    blocking {
      assertNull(copies.storedFor(video))
      make()

      assertEquals(copies.find(video, info), copies.storedFor(video))
      assertNull(copies.storedFor(other))
    }
}
