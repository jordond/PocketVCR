package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.files.OverlappingFileSystem
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.PartPictureNames
import dev.jordond.filmstrip.InternalFilmstripApi
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.export.ExportSpec
import dev.jordond.filmstrip.media.ColorSpace
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.media.PlatformImage
import dev.jordond.filmstrip.still.FrameRenderer
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val Parts = 16
private const val FrameWidth = 16
private const val FrameHeight = 12

private const val JpegFirstByte = 0xFF.toByte()

/** A real picture needs Skia's native library, which a JVM test does not load, so this only tells a JPEG from what is not one. */
private fun decodeJpeg(bytes: ByteArray): ImageBitmap {
  require(bytes.firstOrNull() == JpegFirstByte) { "not a picture" }
  return BlankImageBitmap()
}

/**
 * Renders a blank frame, throws [failure] when a test sets it, or waits to be cancelled once
 * [waits] is set. Before either of those it writes half a picture to [partial], as a renderer
 * that was stopped while it wrote would leave.
 */
private class BlankFrames : FrameRenderer {
  var failure: Exception? = null
  var waits = false
  var partial: File? = null
  val waiting = CompletableDeferred<Unit>()

  @OptIn(InternalFilmstripApi::class)
  override suspend fun frame(
    composition: Composition,
    at: Duration,
    heightPx: Int?,
    exportSpec: ExportSpec,
  ): FrameResult {
    if (failure != null || waits) partial?.writeBytes(byteArrayOf(JpegFirstByte))
    failure?.let { throw it }
    if (waits) {
      waiting.complete(Unit)
      awaitCancellation()
    }
    val image = BufferedImage(FrameWidth, FrameHeight, BufferedImage.TYPE_INT_RGB)
    return FrameResult.Success(PlatformImage(image), at, ColorSpace.Bt709)
  }

  override fun frames(
    composition: Composition,
    at: List<Duration>,
    heightPx: Int?,
    exportSpec: ExportSpec,
  ): Flow<FrameResult> = error("a part's picture is one frame")
}

class StoredPartPicturesTest {
  private val root = createTempDirectory("part-pictures").toFile()
  private val directory = File(root, "cache/parts")
  private val frames = BlankFrames()
  private val files = OverlappingFileSystem()
  private val writers = AtomicInteger()
  private val pictures =
    StoredPartPictures(
      frames,
      DirectVideoSourceResolver,
      Dispatchers.IO,
      files.directories,
      ::decodeJpeg,
      newWriter = { "w${writers.getAndIncrement()}" },
    ) { PlatformFile(directory) }

  @AfterTest
  fun tearDown() {
    root.deleteRecursively()
  }

  private fun part(id: String): TapePart = wholeVideo(PartId(id), VideoRef.File(File(root, "$id.mp4").path), 1.minutes)

  private fun fileOf(part: TapePart) = File(directory, PartPictureNames.of(part))

  /** The file the make numbered [writer] (counted from 0) writes [part]'s picture under. */
  private fun asideOf(
    part: TapePart,
    writer: Int,
  ) = File(directory, PartPictureNames.asideOf(part, "w$writer"))

  private fun names() = directory.list().orEmpty().toList()

  private fun blocking(body: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(10.seconds) { body() } }

  @Test
  fun picture_manyPartsAtOnceAndNoDirectory_makesEveryPicture() =
    blocking {
      val made = List(Parts) { index -> async(Dispatchers.IO) { pictures.picture(part("p$index")) } }.awaitAll()

      assertEquals(Parts, made.filterNotNull().size)
      assertEquals(Parts, names().size)
      assertTrue(files.madeTooLate > 0, "the pictures did not race for the directory")
    }

  @Test
  fun picture_storedAlready_isReadAndNotMadeAgain() =
    blocking {
      assertNotNull(pictures.picture(part("a")))
      frames.failure = IllegalStateException("made again")

      assertNotNull(pictures.picture(part("a")))
    }

  @Test
  fun picture_ofANewTrim_deletesThePictureOfTheOldOneAndNoOtherParts() =
    blocking {
      val old = part("a")
      pictures.picture(old)
      pictures.picture(part("b"))

      pictures.picture(old.copy(from = 30.seconds))

      assertEquals(2, names().size)
      assertFalse(fileOf(old).exists())
      assertTrue(fileOf(part("b")).exists())
    }

  @Test
  fun deleteAllExcept_deletesThePicturesOfOtherParts() =
    blocking {
      pictures.picture(part("a"))
      pictures.picture(part("b"))

      pictures.deleteAllExcept(setOf(PartId("b")))

      assertEquals(listOf(fileOf(part("b")).name), names())
    }

  @Test
  fun picture_directoryCannotBeMade_isNull() =
    blocking {
      directory.parentFile.mkdirs()
      directory.writeText("not a directory")

      assertNull(pictures.picture(part("a")))
    }

  @Test
  fun picture_frameThrowsWithHalfAPictureWritten_isNullAndLeavesNoFile() =
    blocking {
      directory.mkdirs()
      frames.partial = asideOf(part("a"), writer = 0)
      frames.failure = IllegalStateException("no frame")

      assertNull(pictures.picture(part("a")))
      assertEquals(emptyList(), names())
    }

  @Test
  fun picture_storedFileIsNotAPicture_isNullAndIsMadeAgainTheNextTime() =
    blocking {
      assertNotNull(pictures.picture(part("a")))
      fileOf(part("a")).writeText("not a picture")

      assertNull(pictures.picture(part("a")))
      assertEquals(emptyList(), names())
      assertNotNull(pictures.picture(part("a")))
    }

  @Test
  fun picture_cancelledWhileItIsMade_doesNotAnswerAndLeavesNoFile() =
    blocking {
      directory.mkdirs()
      frames.partial = asideOf(part("a"), writer = 0)
      frames.waits = true
      var answered = false
      val asked =
        launch(Dispatchers.IO) {
          pictures.picture(part("a"))
          answered = true
        }
      frames.waiting.await()

      asked.cancelAndJoin()

      assertFalse(answered)
      assertEquals(emptyList(), names())
    }

  @Test
  fun picture_whileItIsBeingMade_isNotFoundUnderItsNameHalfWritten() =
    blocking {
      directory.mkdirs()
      frames.partial = asideOf(part("a"), writer = 0)
      frames.waits = true
      val asked = launch(Dispatchers.IO) { pictures.picture(part("a")) }
      frames.waiting.await()

      assertFalse(fileOf(part("a")).exists())
      assertEquals(listOf(asideOf(part("a"), writer = 0).name), names())
      asked.cancelAndJoin()
    }

  @Test
  fun picture_madeWhileAnEarlierMakeOfItIsCancelled_isKeptAndReadWithoutMakingAgain() =
    blocking {
      directory.mkdirs()
      frames.partial = asideOf(part("a"), writer = 0)
      frames.waits = true
      val earlier = launch(Dispatchers.IO) { pictures.picture(part("a")) }
      frames.waiting.await()
      frames.waits = false
      frames.partial = null
      assertNotNull(pictures.picture(part("a")))

      earlier.cancelAndJoin()

      assertEquals(listOf(fileOf(part("a")).name), names())
      frames.failure = IllegalStateException("made again")
      assertNotNull(pictures.picture(part("a")))
    }

  @Test
  fun deleteAllExcept_takesAPictureLeftAsideButNotOneBeingWritten() =
    blocking {
      directory.mkdirs()
      val left = File(directory, PartPictureNames.asideOf(part("a"), "left")).apply { writeText("half") }
      frames.partial = asideOf(part("a"), writer = 0)
      frames.waits = true
      val asked = launch(Dispatchers.IO) { pictures.picture(part("a")) }
      frames.waiting.await()

      pictures.deleteAllExcept(setOf(PartId("a")))

      assertFalse(left.exists())
      assertEquals(listOf(asideOf(part("a"), writer = 0).name), names())
      asked.cancelAndJoin()
    }
}
