package com.pocketvcr.core.platform.media.filmstrip

import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.allBackends
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.effects.filters.filters
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.runBlocking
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

/** A grey guard bar at each end: the encoder rings at the picture's edge, which would flip the bar beside it. */
private const val Guards = 2

private const val BarsPerClip = 128
private const val Channels = 3
private const val Mid = 126

/** A frame as RGBA bytes. */
internal class Rendered(
  val width: Int,
  val height: Int,
  val rgba: ByteArray,
) {
  /** The 0..255 luma of the pixel at [x], [y]. */
  fun luma(
    x: Int,
    y: Int,
  ): Double {
    val at = (y * width + x) * 4
    return 0.299 * channel(at) + 0.587 * channel(at + 1) + 0.114 * channel(at + 2)
  }

  fun channel(at: Int): Int = rgba[at].toInt() and 0xFF

  fun meanAbsDiff(other: Rendered): Double = rowDiffs(other).average()

  /** The share of pixels, 0 to 1, where any channel is more than [levels] of 255 from [other]'s. */
  fun shareDiffering(
    other: Rendered,
    levels: Int,
  ): Double {
    require(width == other.width && height == other.height) { "sizes differ" }
    var differing = 0
    for (pixel in 0 until width * height) {
      if ((0 until Channels).any { abs(channel(pixel * 4 + it) - other.channel(pixel * 4 + it)) > levels }) differing++
    }
    return differing.toDouble() / (width * height)
  }

  /** This frame moved [by] pixels to the right, with the edge repeated: a crop that is a pixel off. */
  fun shifted(by: Int): Rendered {
    val moved = ByteArray(rgba.size)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val from = (y * width + maxOf(0, x - by)) * 4
        rgba.copyInto(moved, (y * width + x) * 4, from, from + 4)
      }
    }
    return Rendered(width, height, moved)
  }

  /** The mean absolute difference of each row against [other]'s. */
  fun rowDiffs(other: Rendered): DoubleArray {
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

  /** The clip and frame a numbered frame says it is, read from the middle of its bars. */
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

/** The oldest ffmpeg filmstrip 0.4.0 runs (`Toolchain.kt`: "needs ffmpeg 8.0 or newer"). */
private const val MinimumFfmpegMajor = 8

/**
 * Why the ffmpeg whose `-version` printed [output] cannot render, or null when it can. The first
 * line reads `ffmpeg version 9.0.2`, `n8.1.3-35-g...` for a release build, and `N-128227-g...` for
 * a build of master, which is assumed newer than any release and so new enough (its version is
 * not read).
 */
internal fun ffmpegVersionProblem(output: String?): String? {
  output ?: return "ffmpeg is not on PATH, so nothing is rendered"
  val version = Regex("""ffmpeg version (\S+)""").find(output)?.groupValues?.get(1)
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

/** Real media for the rendered tests, made by ffmpeg when the test runs. */
internal object RenderedMedia {
  private fun runs(vararg command: String): String? =
    runCatching {
      val process = ProcessBuilder(*command).redirectErrorStream(true).start()
      val output = process.inputStream.readBytes().decodeToString()
      output.takeIf { process.waitFor(GenerateTimeoutSeconds, TimeUnit.SECONDS) && process.exitValue() == 0 }
    }.getOrNull()

  private val missing: String? by lazy {
    val problem = ffmpegVersionProblem(runs("ffmpeg", "-version"))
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
   * Whether the rendered tests can run. Where they cannot they skip with the reason, and under CI
   * (the `CI` environment variable) they fail instead, so that a runner without ffmpeg does not
   * pass them by doing nothing.
   */
  fun ready(): Boolean {
    val reason = missing ?: return true
    check(System.getenv("CI") == null) { "the rendered tests need ffmpeg with libx264 on CI: $reason" }
    println("skipped: $reason")
    return false
  }

  /**
   * Whether a test that renders every combination of something renders them all. A local run does;
   * CI renders a spread (see [sampled]), because rendering takes most of its test minutes.
   * [EveryCombination] set makes CI render them all too.
   */
  private val everyCombination: Boolean =
    System.getenv("CI") == null || System.getenv(EveryCombination) != null

  /**
   * All of [items] where [everyCombination], and otherwise [keep] of them spread evenly from [offset]
   * on. A test that samples inside a loop passes the loop's index as [offset], so each turn of the
   * loop renders different combinations and the turns together cover most of them.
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

  /** A clip kept with the tests, so that what is rendered does not depend on the encoder that made it. */
  fun kept(name: String): MediaSource {
    val file = File(directory, name)
    if (!file.exists()) {
      val stream = checkNotNull(RenderedMedia::class.java.getResourceAsStream("/media/$name")) { "no clip $name" }
      stream.use { input -> file.outputStream().use { input.copyTo(it) } }
    }
    return MediaSource.of(file.absolutePath)
  }

  val filmstrip: Filmstrip by lazy {
    Filmstrip {
      allBackends()
      filters()
    }
  }

  /**
   * Frame n of the clip is its number written as seven bars of black and white between two grey guards, and the eighth bar
   * is [id], so a frame says which clip and which frame it is.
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
    return MediaSource.of(file.absolutePath)
  }

  /** The frame of [composition] on slot [slot] of the 30 fps grid, asked for at the middle of the slot. */
  fun render(
    composition: Composition,
    slot: Int,
    heightPx: Int? = null,
  ): Rendered =
    runBlocking {
      val at = ((slot * 2 + 1).toDouble() / (2 * FramesPerSecond)).seconds
      when (val result = filmstrip.frame(composition, at, heightPx)) {
        is FrameResult.Success -> result.image.use { Rendered(it.widthPx, it.heightPx, it.toRgba8888()) }
        is FrameResult.Failure -> error("frame $slot failed: ${result.error}")
      }
    }
}
