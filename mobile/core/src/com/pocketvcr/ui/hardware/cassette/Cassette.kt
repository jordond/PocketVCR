package com.pocketvcr.ui.hardware.cassette

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.motion.LocalMotionClock
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.MotionClock
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.cassette_description
import com.pocketvcr.resources.cassette_tape_length
import com.pocketvcr.resources.cassette_tape_speed
import com.pocketvcr.resources.export_rename
import com.pocketvcr.ui.hardware.HardwareColors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal enum class CassetteView(
  internal val aspectRatio: Float,
) {
  Top(187f / 103f),
  Spine(187f / 25f),
}

/**
 * Adds what a mechanism does to the reels besides playing, each read while drawing. [wound], from 0 to 1, is how much
 * of a tape still being made is in the cassette. [supplyTurns] and [takeUpTurns] add turns to each hub.
 */
@Immutable
internal class CassetteReels(
  val wound: () -> Float = { 1f },
  val supplyTurns: () -> Float = { 0f },
  val takeUpTurns: () -> Float = { 0f },
) {
  companion object {
    val Resting = CassetteReels()
  }
}

/**
 * Draws a VHS cassette, [CassetteView.Top] with the door edge, which enters the deck, at the bottom. [played], [lift],
 * [turned] and [nameReveal] are read while drawing, so a change redraws without recomposing. The hubs turn as
 * [played], the share of the tape that has passed, moves, at the speed a tape of [runtime] turns them. With reduced
 * motion the packs still resize and the hubs do not turn. [turned] gives the degrees the caller turned the top view
 * by, so the shadow still falls down and to the right. [nameReveal], from 0 to 1, writes the name line by line.
 *
 * [seated] lightens the outline so a cassette in the deck's well reads against it. [lift], from 0 to 1, scales the
 * offset shadow of [elevation], for a cassette that is lowered onto something.
 */
@Composable
internal fun Cassette(
  label: String,
  sleeveColor: SleeveColor,
  modifier: Modifier = Modifier,
  view: CassetteView = CassetteView.Top,
  played: () -> Float = { 0f },
  runtime: Duration = TapeReels.StandardRuntime,
  reels: CassetteReels = CassetteReels.Resting,
  seated: Boolean = false,
  elevation: Dp = Theme.elevation.none,
  shadowColor: Color = Theme.colors.primary,
  lift: () -> Float = { 1f },
  turned: () -> Float = { 0f },
  nameReveal: () -> Float = { 1f },
  onLabelClick: (() -> Unit)? = null,
  stripes: () -> List<LabelStripe>? = NoStripes,
) {
  val description = stringResource(Res.string.cassette_description, label)
  val tapeLength = stringResource(Res.string.cassette_tape_length)
  val tapeSpeed = stringResource(Res.string.cassette_tape_speed)
  val measurer = rememberTextMeasurer()
  val nameStyle = Theme.typography.hand
  val printStyle = Theme.typography.caption
  val renames = onLabelClick != null && view == CassetteView.Top
  val renameGlyph = if (renames) rememberVectorPainter(Icons.Rename) else null
  val clock = LocalMotionClock.current
  val still = LocalReducedMotion.current
  val motion = remember { ReelMotion() }
  val position by rememberUpdatedState(played)

  if (view == CassetteView.Top && !still) {
    LaunchedEffect(clock) {
      snapshotFlow { position() }.collectLatest {
        withTimeoutOrNull(ReelMotion.SettleMillis.milliseconds) { clock.animateLoop() }
      }
    }
  }

  Box(
    modifier
      .aspectRatio(view.aspectRatio)
      .semantics { contentDescription = description }
      .drawWithCache {
        when {
          size.minDimension <= 0f -> {
            onDrawBehind {}
          }
          view == CassetteView.Top -> {
            drawTopView(
              measurer = measurer,
              label = label,
              print = tapeLength to tapeSpeed,
              nameStyle = nameStyle,
              printStyle = printStyle,
              sleeveColor = sleeveColor,
              outline = if (seated) HardwareColors.shellRaised else HardwareColors.shellOutline,
              shadowOffset = elevation.toPx(),
              shadowColor = shadowColor,
              lift = lift,
              turned = turned,
              tape = TapeInView(played, runtime, reels, motion, clock, still),
              nameReveal = nameReveal,
              renameGlyph = renameGlyph,
              stripes = stripes,
            )
          }
          else -> {
            drawSpineView(
              measurer = measurer,
              label = label,
              nameStyle = nameStyle,
              sleeveColor = sleeveColor,
              shadowOffset = elevation.toPx(),
              shadowColor = shadowColor,
              stripes = stripes,
            )
          }
        }
      },
  ) {
    if (renames) {
      val rename = stringResource(Res.string.export_rename)
      Box(
        Modifier
          .within(CassetteFaceLabel)
          .semantics { contentDescription = rename }
          .clickable(role = Role.Button, onClick = onLabelClick),
      )
    }
  }
}

// [area] is in fractions of the parent's width and height.
private fun Modifier.within(area: Rect): Modifier =
  layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable =
      measurable.measure(
        Constraints.fixed((area.width * width).roundToInt(), (area.height * height).roundToInt()),
      )
    layout(width, height) {
      placeable.place((area.left * width).roundToInt(), (area.top * height).roundToInt())
    }
  }

internal class TapeInView(
  val played: () -> Float,
  val runtime: Duration,
  val reels: CassetteReels,
  val motion: ReelMotion,
  val clock: MotionClock,
  val still: Boolean,
) {
  /**
   * Moves the hubs on to this frame. Reads the clock only while the hubs move, so a cassette at rest is not redrawn by
   * a clock that runs for something else.
   */
  fun advance(position: Float) {
    if (still || (motion.resting && !motion.moved(position, runtime))) return
    motion.advance(clock.nowMillis, position, runtime, eased = !clock.frozen && !clock.holdsLoops)
  }
}

/**
 * Draws the stripe in the sleeve's one colour, as a tape of one video has it.
 */
internal val NoStripes: () -> List<LabelStripe>? = { null }

/**
 * Gives the colour of the thin line beside a stripe in this colour: yellow, or magenta beside a colour that yellow
 * would not show against.
 */
internal val SleeveColor.accent: SleeveColor
  get() =
    when (this) {
      SleeveColor.Yellow, SleeveColor.Orange, SleeveColor.Lime -> SleeveColor.Magenta
      SleeveColor.Magenta, SleeveColor.Teal, SleeveColor.InkSoft -> SleeveColor.Yellow
    }

internal val SleeveColor.stripeAccent: Color
  get() = accent.fill

internal fun CacheDrawScope.measureLine(
  measurer: TextMeasurer,
  text: String,
  style: TextStyle,
  color: Color,
  sizePx: Float,
  maxWidthPx: Float,
): TextLayoutResult =
  measurer.measure(
    text = text,
    style =
      style.copy(
        color = color,
        fontSize = sizePx.toSp(),
        lineHeight = TextUnit.Unspecified,
      ),
    overflow = TextOverflow.Ellipsis,
    maxLines = 1,
    constraints = Constraints(maxWidth = maxWidthPx.roundToInt().coerceAtLeast(0)),
  )

/**
 * Gives how much of each line of a name is written when [reveal], from 0 to 1, of the whole name is. Writes line by
 * line at one speed, so a short second line takes less time than the first.
 */
internal fun lineReveal(
  widths: List<Float>,
  reveal: Float,
): List<Float> {
  val written = reveal.coerceIn(0f, 1f) * widths.sum()
  var before = 0f
  return widths.map { width ->
    (written - before).coerceIn(0f, width).also { before += width }
  }
}

private class PreviewCassette(
  val sleeveColor: SleeveColor,
  val view: CassetteView = CassetteView.Top,
  val renames: Boolean = false,
  val label: String = "Summer 1994",
)

private class CassetteProvider : PreviewParameterProvider<PreviewCassette> {
  override val values =
    SleeveColor.entries.asSequence().map { PreviewCassette(it) } +
      SleeveColor.entries.asSequence().map { PreviewCassette(it, view = CassetteView.Spine) } +
      sequenceOf(
        PreviewCassette(SleeveColor.Magenta, renames = true),
        PreviewCassette(SleeveColor.Teal, label = "Grandma's eightieth birthday at the lake house"),
        PreviewCassette(
          SleeveColor.Teal,
          view = CassetteView.Spine,
          label = "Grandma's eightieth birthday at the lake",
        ),
      )
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun CassettePreview(
  @PreviewParameter(CassetteProvider::class) cassette: PreviewCassette,
) {
  PreviewTheme(fillWindow = false) {
    Cassette(
      label = cassette.label,
      sleeveColor = cassette.sleeveColor,
      view = cassette.view,
      played = { 0.4f },
      elevation = if (cassette.view == CassetteView.Top) Theme.elevation.md else Theme.elevation.sm,
      onLabelClick = if (cassette.renames) ({}) else null,
    )
  }
}
