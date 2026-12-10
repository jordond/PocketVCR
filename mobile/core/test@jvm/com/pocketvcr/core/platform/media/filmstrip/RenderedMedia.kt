package com.pocketvcr.core.platform.media.filmstrip

import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.allBackends
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.effects.filters.filters
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal const val ClipWidth = 160
internal const val ClipHeight = 90
private const val FramesPerSecond = 30
private const val GenerateTimeoutSeconds = 60L
private const val Bars = 8

// The encoder rings at the picture's edge, which would flip the bar beside it, so each end gets a grey guard bar.
private const val Guards = 2

private const val BarsPerClip = 128
private const val Channels = 3
private const val Mid = 126

internal class RenderedFrame(
  val width: Int,
  val height: Int,
  val rgba: ByteArray,
) {
  fun luma(
    x: Int,
    y: Int,
  ): Double {
    val at = (y * width + x) * 4
    return 0.299 * channel(at) + 0.587 * channel(at + 1) + 0.114 * channel(at + 2)
  }

  fun channel(at: Int): Int = rgba[at].toInt() and 0xFF

  fun meanAbsDiff(other: RenderedFrame): Double = rowDiffs(other).average()

  fun shareDiffering(
    other: RenderedFrame,
    levels: Int,
  ): Double {
    require(width == other.width && height == other.height) { "sizes differ" }
    var differing = 0
    for (pixel in 0 until width * height) {
      if ((0 until Channels).any { abs(channel(pixel * 4 + it) - other.channel(pixel * 4 + it)) > levels }) differing++
    }
    return differing.toDouble() / (width * height)
  }

  fun shifted(by: Int): RenderedFrame {
    val moved = ByteArray(rgba.size)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val from = (y * width + maxOf(0, x - by)) * 4
        rgba.copyInto(moved, (y * width + x) * 4, from, from + 4)
      }
    }
    return RenderedFrame(width, height, moved)
  }

  fun rowDiffs(other: RenderedFrame): DoubleArray {
    require(width == other.width && height == other.height) {
      "sizes differ: ${width}x$height, ${other.width}x${other.height}"
    }
    return DoubleArray(height) { y ->
      var sum = 0L
      for (x in 0 until width) {
        for (c in 0 until Channels) {
          val at = (y * width + x) * 4 + c
          sum += abs(channel(at) - other.channel(at))
        }
      }
      sum.toDouble() / (width * Channels)
    }
  }

  fun readNumber(): Pair<Int, Int> {
    val bar = width / (Bars + Guards)
    var value = 0
    for (index in 0 until Bars) {
      val centre = (index + 1) * bar + bar / 2
      var sum = 0.0
      var count = 0
      for (x in centre - bar / 4..centre + bar / 4) {
        for (y in height / 3 until height * 2 / 3) {
          sum += luma(x, y)
          count++
        }
      }
      if (sum / count > Mid) value = value or (1 shl index)
    }
    return (value / BarsPerClip) to (value % BarsPerClip)
  }
}

// filmstrip's `Toolchain.kt` needs ffmpeg 8.0 or newer.
private const val MinimumFfmpegMajor = 8

/**
 * Gives why the ffmpeg whose `-version` printed [output] cannot render, or null when it can. A build of
 * master (`N-128227-g...`) is taken as new enough.
 */
internal fun ffmpegVersionProblem(output: String?): String? {
  output ?: return "ffmpeg is not on PATH, so nothing is rendered"
  val version = ffmpegVersionOf(output)
  val release = version?.let { Regex("""^[nN]?(\d+)\.(\d+)""").find(it) }?.destructured
  return when {
    release != null && release.component1().toInt() < MinimumFfmpegMajor -> {
      "ffmpeg ${release.component1()}.${release.component2()} is older than the $MinimumFfmpegMajor.0 filmstrip needs"
    }
    release != null || (version != null && Regex("""^N-\d+-g""").containsMatchIn(version)) -> {
      null
    }
    else -> {
      "version not recognised: ${version ?: output.lineSequence().firstOrNull().orEmpty()}"
    }
  }
}

/**
 * Reads `9.0.2` (Homebrew), `n9.0.2-39-g...` (CI's build) or `N-128227-g...` (master, never the pinned
 * release) from the first line.
 */
internal fun ffmpegVersionOf(output: String): String? =
  Regex("""ffmpeg version (\S+)""").find(output)?.groupValues?.get(1)

/**
 * CI installs this release (the "Install ffmpeg" step). Moving it means rendering the goldens again.
 */
internal const val GoldenFfmpeg = "9.0.2"

internal fun goldenFfmpegProblem(version: String?): String? {
  version ?: return "no ffmpeg version could be read"
  val release = Regex("""^n?(\d+(?:\.\d+)+)(?:-|$)""").find(version)?.groupValues?.get(1)
  if (release == GoldenFfmpeg) return null
  return "ffmpeg ${release ?: version} is not the $GoldenFfmpeg the goldens were rendered by"
}

internal object RenderedMedia {
  // filmstrip's backend runs this one, so its version counts. The test clips are made by the one on PATH.
  private val backendFfmpeg: String = System.getenv("FILMSTRIP_FFMPEG") ?: "ffmpeg"

  private fun runs(vararg command: String): String? =
    runCatching {
      val process = ProcessBuilder(*command).redirectErrorStream(true).start()
      val output = process.inputStream.readBytes().decodeToString()
      output.takeIf { process.waitFor(GenerateTimeoutSeconds, TimeUnit.SECONDS) && process.exitValue() == 0 }
    }.getOrNull()

  private val ffmpegOutput: String? by lazy { runs(backendFfmpeg, "-version") }

  val ffmpegVersion: String? by lazy { ffmpegOutput?.let(::ffmpegVersionOf) }

  private val missing: String? by lazy {
    val problem = ffmpegVersionProblem(ffmpegOutput)
    when {
      problem != null -> {
        problem
      }
      runs("ffmpeg", "-hide_banner", "-encoders")?.contains("libx264") != true -> {
        "this ffmpeg has no libx264, so the test clips cannot be made"
      }
      else -> {
        null
      }
    }
  }

  /**
   * Skips the test when it cannot run, but fails under CI so a runner without ffmpeg does not pass by doing nothing.
   */
  fun ready(): Boolean {
    val reason = missing ?: return true
    check(System.getenv("CI") == null) { "the rendered tests need ffmpeg with libx264 on CI: $reason" }
    assumeTrue(false, reason)
    return false
  }

  // Rendering takes most of the test minutes, so a run renders a spread unless [EveryCombination] is set.
  private val everyCombination: Boolean = System.getenv(EveryCombination) != null

  /**
   * A test sampling in a loop passes the loop's index as [offset], so the turns together cover most combinations.
   */
  fun <T> sampled(
    items: List<T>,
    keep: Int,
    offset: Int = 0,
  ): List<T> =
    if (everyCombination || items.size <= keep) {
      items
    } else {
      List(keep) { i -> items[(offset + i * items.size / keep) % items.size] }
    }

  const val EveryCombination = "POCKETVCR_EVERY_COMBINATION"

  private val directory: File by lazy {
    Files.createTempDirectory("pocketvcr-rendered").toFile().also { made ->
      Runtime.getRuntime().addShutdownHook(Thread { made.deleteRecursively() })
    }
  }

  /**
   * Kept with the tests, so what is rendered does not depend on the encoder that made it.
   */
  fun kept(name: String): MediaSource {
    val file = File(directory, name)
    if (!file.exists()) {
      val stream = checkNotNull(RenderedMedia::class.java.getResourceAsStream("/media/$name")) { "no clip $name" }
      stream.use { input -> file.outputStream().use { input.copyTo(it) } }
    }
    return MediaSource.ofPath(file.absolutePath)
  }

  val filmstrip: Filmstrip by lazy {
    Filmstrip {
      allBackends()
      filters()
    }
  }

  /**
   * Writes frame n's number as seven black and white bars between two grey guards, and [id] as the
   * eighth, so a frame says which clip and which frame it is.
   */
  fun numbered(
    name: String,
    id: Int,
    length: Duration = 4.seconds,
    width: Int = ClipWidth,
    height: Int = ClipHeight,
  ): MediaSource {
    val bar = width / (Bars + Guards)
    val luma =
      "if(lt(X,$bar)+gte(X,${(Bars + 1) * bar}),$Mid,if(mod(floor((N+${id * BarsPerClip})/pow(2,floor(X/$bar)-1)),2),235,16))"
    val video =
      "color=c=gray:size=${width}x$height:rate=$FramesPerSecond:duration=${length.inWholeSeconds}," +
        "geq=lum='$luma':cb=128:cr=128"
    return generate(name, video, length)
  }

  private fun generate(
    name: String,
    video: String,
    length: Duration,
  ): MediaSource {
    val file = File(directory, "$name.mp4")
    if (!file.exists()) {
      val command =
        listOf(
          "ffmpeg",
          "-y",
          "-loglevel",
          "error",
          "-f",
          "lavfi",
          "-i",
          video,
          "-f",
          "lavfi",
          "-i",
          "sine=frequency=440:sample_rate=48000:duration=${length.inWholeSeconds}",
          "-c:v",
          "libx264",
          "-preset",
          "veryfast",
          "-crf",
          "14",
          "-g",
          "15",
          "-pix_fmt",
          "yuv420p",
          "-c:a",
          "aac",
          "-shortest",
          file.absolutePath,
        )
      val process = ProcessBuilder(command).redirectErrorStream(true).start()
      val output = process.inputStream.readBytes().decodeToString()
      check(process.waitFor(GenerateTimeoutSeconds, TimeUnit.SECONDS) && process.exitValue() == 0) {
        "ffmpeg failed: $output"
      }
    }
    return MediaSource.ofPath(file.absolutePath)
  }

  /**
   * Asks for the middle of the slot on the 30 fps grid.
   */
  fun render(
    composition: Composition,
    slot: Int,
    heightPx: Int? = null,
  ): RenderedFrame =
    runBlocking {
      val at = ((slot * 2 + 1).toDouble() / (2 * FramesPerSecond)).seconds
      when (val result = filmstrip.frame(composition, at, heightPx)) {
        is FrameResult.Success -> result.image.use { RenderedFrame(it.widthPx, it.heightPx, it.toRgba8888()) }
        is FrameResult.Failure -> error("frame $slot failed: ${result.error}")
      }
    }
}
