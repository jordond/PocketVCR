package com.pocketvcr.feature.trim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.ui.trim.CloseUpFrame
import com.pocketvcr.ui.trim.TrimDraft
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The states the design draws the trim screen in (`Trim*`), for previews.
 */
internal enum class TrimSample {
  None,
  Start,
  Both,
  Fine,
  Min,
  End,
  Paused,
  Preview,
  Short,
  Unfit,
  Ask,
  FromPlayer,
  Reduced,
  LargeText,
  Reader,
}

private const val SampleFrameSize = 4
private const val SampleHueStep = 40f
private const val SampleSaturation = 0.45f
private const val SampleValue = 0.85f

private fun fourMinutes() = 240.seconds

// Start of the video on the tape, so the picture at 2:10 is at 7:42 on the tape.
private fun fromPlayerMark() = 332.seconds

private fun sample(
  length: Duration,
  from: Int,
  to: Int,
  place: Int,
  baseline: TrimDraft = TrimDraft.whole(length),
) = TrimModel.State(
  phase = TrimPhase.Ready,
  number = 3,
  of = 5,
  stored = TrimDraft.whole(length),
  baseline = baseline,
  draft = TrimDraft(from.seconds, minOf(length, to.seconds + FrameGrid.Frame), length),
  place = place.seconds,
)

/**
 * Builds the state for [sample] as the board draws it: 3 of 5 videos, 4 minutes long, unless the
 * sample says otherwise.
 */
internal fun trimState(sample: TrimSample): TrimModel.State =
  when (sample) {
    TrimSample.None -> {
      sample(fourMinutes(), from = 0, to = 240, place = 0)
    }
    TrimSample.Start -> {
      sample(fourMinutes(), from = 114, to = 240, place = 150).copy(playing = true)
    }
    TrimSample.Both, TrimSample.LargeText, TrimSample.Reader -> {
      sample(fourMinutes(), from = 114, to = 126, place = 126)
    }
    TrimSample.Fine, TrimSample.Reduced -> {
      sample(fourMinutes(), from = 114, to = 126, place = 114).copy(
        zoomed = true,
        windowStart = 99.seconds,
        frames = sampleFrames(99.seconds),
      )
    }
    TrimSample.Min -> {
      sample(fourMinutes(), from = 114, to = 116, place = 116).copy(notice = TrimNotice.Minimum)
    }
    TrimSample.End -> {
      sample(fourMinutes(), from = 114, to = 240, place = 240).copy(notice = TrimNotice.VideoEnd)
    }
    TrimSample.Paused -> {
      sample(fourMinutes(), from = 114, to = 126, place = 119).copy(notice = TrimNotice.Paused)
    }
    TrimSample.Preview -> {
      sample(fourMinutes(), from = 114, to = 126, place = 120).copy(playing = true, previewing = true)
    }
    TrimSample.Short -> {
      sample(Duration.ZERO, from = 0, to = 0, place = 0).copy(phase = TrimPhase.TooShort(1))
    }
    TrimSample.Unfit -> {
      val length = 62.seconds
      sample(length, from = 40, to = 62, place = 40, baseline = TrimDraft(40.seconds, 62.seconds, length))
        .copy(unfit = true)
    }
    TrimSample.Ask -> {
      sample(fourMinutes(), from = 114, to = 126, place = 126).copy(asking = true)
    }
    TrimSample.FromPlayer -> {
      sample(fourMinutes(), from = 0, to = 240, place = 130).copy(
        origin = TrimOrigin.Player,
        notice = TrimNotice.FromPlayer,
        tapeMark = fromPlayerMark(),
      )
    }
  }

private fun sampleFrames(window: Duration): List<CloseUpFrame> =
  frameTimes(window).mapIndexed { index, at ->
    val image = ImageBitmap(SampleFrameSize, SampleFrameSize)
    val paint = Paint().apply { color = Color.hsv(index * SampleHueStep, SampleSaturation, SampleValue) }
    Canvas(image).drawRect(Rect(0f, 0f, SampleFrameSize.toFloat(), SampleFrameSize.toFloat()), paint)
    CloseUpFrame(at, image)
  }

/**
 * A flat stand-in for the picture, since a preview has no player.
 */
@Composable
internal fun SamplePicture(modifier: Modifier = Modifier) {
  Box(
    modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(Theme.colors.secondary, Theme.colors.ground))),
  )
}
