package com.pocketvcr.core.platform.media.copies

import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.video.isWholeCopyOf
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.filmstrip.CompositionFactory
import com.pocketvcr.core.platform.media.filmstrip.DirectVideoSourceResolver
import com.pocketvcr.core.platform.media.filmstrip.ExportLayouts
import com.pocketvcr.core.platform.media.filmstrip.FilmstripTapeExporter
import com.pocketvcr.core.platform.media.filmstrip.FilmstripVideoProber
import com.pocketvcr.core.platform.media.filmstrip.LeaderFiles
import com.pocketvcr.core.platform.media.filmstrip.WatermarkOverlays
import com.pocketvcr.core.platform.storage.SystemDirectories
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.core.platform.video.VideoSourceStamp
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.allBackends
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readValue
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import platform.AVFoundation.AVAssetWriter
import platform.AVFoundation.AVAssetWriterInput
import platform.AVFoundation.AVAssetWriterInputPixelBufferAdaptor
import platform.AVFoundation.AVFileTypeMPEG4
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVVideoCodecKey
import platform.AVFoundation.AVVideoCodecTypeH264
import platform.AVFoundation.AVVideoHeightKey
import platform.AVFoundation.AVVideoWidthKey
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.kCMTimeZero
import platform.CoreVideo.CVPixelBufferGetBaseAddress
import platform.CoreVideo.CVPixelBufferGetBytesPerRow
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferLockBaseAddress
import platform.CoreVideo.CVPixelBufferPoolCreatePixelBuffer
import platform.CoreVideo.CVPixelBufferRefVar
import platform.CoreVideo.CVPixelBufferRelease
import platform.CoreVideo.CVPixelBufferUnlockBaseAddress
import platform.CoreVideo.kCVPixelFormatType_32BGRA
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.posix.memset
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private const val Width = 640
private const val Height = 360
private const val FrameRate = 30
private const val Frames = 30
private const val Grey = 0x80
private const val ReadyPollSeconds = 0.005

// Not bridged to Kotlin as strings.
private const val PixelFormatKey = "PixelFormatType"
private const val PixelWidthKey = "Width"
private const val PixelHeightKey = "Height"

/**
 * Writes a real copy with the real exporter, under paths with a space as the app's are. AVFoundation
 * opens a file by its extension and filmstrip reads a copy back once written, which no fake shows.
 */
@OptIn(ExperimentalForeignApi::class)
class DefaultTapeCopiesOnIosTest {
  private val root = NSTemporaryDirectory() + NSUUID().UUIDString
  private val files = NSFileManager.defaultManager

  @AfterTest
  fun tearDown() {
    files.removeItemAtPath(root, error = null)
  }

  @Test
  fun make_ofARealVideo_writesACopyThatIsHeldAndPlaysAsLongAsTheVideo() =
    runTest(timeout = 2.minutes) {
      val directory = "$root/Application Support/copies"
      files.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
      val video = VideoRef.File("$root/a source.mp4")
      writeGreyVideo(video.path)
      val filmstrip = Filmstrip { allBackends() }
      val prober = FilmstripVideoProber(filmstrip, DirectVideoSourceResolver)
      val compositions = CompositionFactory()
      val exporter =
        FilmstripTapeExporter(
          filmstrip,
          compositions,
          DirectVideoSourceResolver,
          ExportLayouts(
            compositions,
            DirectVideoSourceResolver,
            prober,
            filmstrip,
            WatermarkOverlays({ null }, prober),
            LeaderFiles({ null }, { null }),
          ),
        )
      val copies =
        DefaultTapeCopies(
          exporter,
          FakeVideoIdentity(),
          VideoSourceStamp { "1-2" },
          Dispatchers.Default,
          SystemDirectories(FileSystem.SYSTEM),
        ) {
          PlatformFile(directory)
        }
      val info = assertIs<ProbeOutcome.Playable>(prober.probe(video)).info

      val made = copies.make(video, info).toList()

      val copy = assertIs<ExportProgress.Finished>(made.last(), made.last().toString()).output
      assertTrue(copies.holds(video))
      assertEquals(copy, copies.find(video, info))
      assertTrue(assertIs<ProbeOutcome.Playable>(prober.probe(copy)).info.isWholeCopyOf(info))
      val names = files.contentsOfDirectoryAtPath(directory, error = null).orEmpty().map { it.toString() }
      assertEquals(listOf<CopyFileKind?>(CopyFileKind.Whole), names.map(::copyFileKind), names.toString())
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun writeGreyVideo(path: String) {
  val url = NSURL.fileURLWithPath(path)
  val writer = checkNotNull(AVAssetWriter.assetWriterWithURL(url, fileType = AVFileTypeMPEG4, error = null))
  val input =
    AVAssetWriterInput(
      mediaType = AVMediaTypeVideo,
      outputSettings =
        mapOf<Any?, Any?>(
          AVVideoCodecKey to AVVideoCodecTypeH264,
          AVVideoWidthKey to Width,
          AVVideoHeightKey to Height,
        ),
    )
  input.expectsMediaDataInRealTime = false
  val adaptor =
    AVAssetWriterInputPixelBufferAdaptor(
      assetWriterInput = input,
      sourcePixelBufferAttributes =
        mapOf<Any?, Any?>(
          PixelFormatKey to kCVPixelFormatType_32BGRA.toInt(),
          PixelWidthKey to Width,
          PixelHeightKey to Height,
        ),
    )
  writer.addInput(input)
  check(writer.startWriting()) { "the writer did not start: ${writer.error?.localizedDescription}" }
  writer.startSessionAtSourceTime(kCMTimeZero.readValue())
  repeat(Frames) { frame ->
    while (!input.readyForMoreMediaData) NSThread.sleepForTimeInterval(ReadyPollSeconds)
    memScoped {
      val made = alloc<CVPixelBufferRefVar>()
      CVPixelBufferPoolCreatePixelBuffer(null, checkNotNull(adaptor.pixelBufferPool), made.ptr)
      val buffer = checkNotNull(made.value)
      CVPixelBufferLockBaseAddress(buffer, 0u)
      memset(
        CVPixelBufferGetBaseAddress(buffer),
        Grey,
        CVPixelBufferGetBytesPerRow(buffer) * CVPixelBufferGetHeight(buffer),
      )
      CVPixelBufferUnlockBaseAddress(buffer, 0u)
      check(adaptor.appendPixelBuffer(buffer, withPresentationTime = CMTimeMake(frame.toLong(), FrameRate))) {
        "frame $frame was refused: ${writer.error?.localizedDescription}"
      }
      CVPixelBufferRelease(buffer)
    }
  }
  input.markAsFinished()
  val done = dispatch_semaphore_create(0)
  writer.finishWritingWithCompletionHandler { dispatch_semaphore_signal(done) }
  dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER)
  check(writer.error == null) { "the video did not finish: ${writer.error?.localizedDescription}" }
}
