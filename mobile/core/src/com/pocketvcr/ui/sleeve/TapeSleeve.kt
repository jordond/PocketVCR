package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.designsystem.theme.fadedFill
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.tape_actions
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.television.BlueScreen
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal const val ThumbnailAspectRatio = 4f / 3f

/**
 * Turns the top view, whose door edge is at the bottom, so that edge points right in a sleeve.
 */
internal const val CassetteOnEndDegrees: Float = -90f

private val NoPull = { 0f }

/**
 * Takes the width it is given, and its height follows ([SleeveLayout]), so sleeves in a row match. The shadow it
 * presses into is inside those bounds. The caller formats [name], [secondLine] and [duration].
 *
 * Without [thumbnail] the window shows blank scan lines, also while the picture loads. A tape that is not [available]
 * has an empty, colourless sleeve with "Missing" in place of the duration, and still reports taps. The more button
 * shows only when [onMoreClick] is given. [pull] runs from 0 to 1 and is read while drawing.
 *
 * A [case] of [TapeCase.Clamshell] draws the members' case ([ClamshellCase]) in the same cell, as tall as the sleeve,
 * and the tape is hidden, so [pull] moves nothing.
 */
@Composable
internal fun TapeSleeve(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  available: Boolean = true,
  sticker: String? = null,
  onLongClick: (() -> Unit)? = null,
  onMoreClick: (() -> Unit)? = null,
  moreModifier: Modifier = Modifier,
  pull: () -> Float = NoPull,
  style: SleeveStyle = SleeveStyle.Plain,
  stickers: List<LabelSticker> = emptyList(),
  blocks: List<SleeveBlock>? = null,
  secondLineDanger: Boolean = false,
  durationDanger: Boolean = false,
  case: TapeCase = TapeCase.Sleeve,
  thumbnail: (@Composable () -> Unit)? = null,
) {
  if (case == TapeCase.Clamshell) {
    CasedTape(
      name = name,
      secondLine = secondLine,
      duration = duration,
      sleeveColor = sleeveColor,
      onClick = onClick,
      modifier = modifier,
      available = available,
      sticker = sticker,
      onLongClick = onLongClick,
      onMoreClick = onMoreClick,
      moreModifier = moreModifier,
      style = style,
      stickers = stickers,
      blocks = blocks,
      secondLineDanger = secondLineDanger,
      durationDanger = durationDanger,
      thumbnail = thumbnail,
    )
    return
  }
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource)
  val measures = rememberSleeveMeasures()
  val missing = sleeveColor.fadedFill
  val stripes = remember(blocks, missing) { blocks?.labelStripes(missing) }

  Layout(
    content = {
      if (available) {
        Cassette(
          label = name,
          sleeveColor = sleeveColor,
          modifier = Modifier.clearAndSetSemantics {},
          stripes = { stripes },
        )
      }
      SleeveFace(
        name = name,
        secondLine = secondLine,
        duration = duration,
        sleeveColor = sleeveColor,
        available = available,
        focused = focused,
        sticker = sticker,
        more = if (onMoreClick != null) SleeveMore.Button(onMoreClick, moreModifier) else SleeveMore.None,
        style = style,
        stickers = stickers,
        blocks = blocks,
        secondLineDanger = secondLineDanger,
        durationDanger = durationDanger,
        thumbnail = thumbnail,
        // Print only: a missing tape's empty sleeve gets none.
        snowCap = available,
        modifier =
          Modifier.pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.md,
            shape = rememberSleeveShape(),
            shadowColor = Theme.colors.shadow,
            cast = ShadowCast.Diagonal,
          ),
      )
    },
    modifier =
      modifier.pressablePrint(
        interactionSource = interactionSource,
        onClick = onClick,
        onLongClick = onLongClick,
        onLongClickLabel = stringResource(Res.string.tape_actions),
      ),
  ) { measurables, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val layout = SleeveLayout.of(width.toFloat(), measures)
    val sleeve =
      measurables
        .last()
        .measure(Constraints.fixed(layout.sleeve.width.roundToInt(), layout.sleeve.height.roundToInt()))
    val long = layout.cassette.height.roundToInt()
    val cassette =
      measurables
        .first()
        .takeIf { measurables.size > 1 }
        ?.measure(Constraints(minWidth = long, maxWidth = long))

    layout(width, layout.cell.height.roundToInt()) {
      cassette?.placeWithLayer(
        x = (layout.cassette.center.x - cassette.width / 2f).roundToInt(),
        y = (layout.cassette.center.y - cassette.height / 2f).roundToInt(),
      ) {
        val pressed = measures.shadow * press.value
        rotationZ = CassetteOnEndDegrees
        translationX = pressed + layout.hidden * pull().coerceIn(0f, 1f)
        translationY = pressed
      }
      sleeve.place(0, 0)
    }
  }
}

/**
 * Draws the tape in the members' case, as tall as the sleeve and centred in its cell, with the tape hidden.
 */
@Composable
private fun CasedTape(
  name: String,
  secondLine: String,
  duration: String,
  sleeveColor: SleeveColor,
  onClick: () -> Unit,
  modifier: Modifier,
  available: Boolean,
  sticker: String?,
  onLongClick: (() -> Unit)?,
  onMoreClick: (() -> Unit)?,
  moreModifier: Modifier,
  style: SleeveStyle,
  stickers: List<LabelSticker>,
  blocks: List<SleeveBlock>?,
  secondLineDanger: Boolean,
  durationDanger: Boolean,
  thumbnail: (@Composable () -> Unit)?,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource)
  val measures = rememberSleeveMeasures()

  Layout(
    content = {
      ClamshellCase(
        name = name,
        secondLine = secondLine,
        duration = duration,
        sleeveColor = sleeveColor,
        available = available,
        focused = focused,
        sticker = sticker,
        more = if (onMoreClick != null) SleeveMore.Button(onMoreClick, moreModifier) else SleeveMore.None,
        style = style,
        stickers = stickers,
        blocks = blocks,
        secondLineDanger = secondLineDanger,
        durationDanger = durationDanger,
        elevation = Theme.elevation.none,
        thumbnail = thumbnail,
        modifier =
          Modifier.pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.md,
            shape = rememberClamshellShape(),
            shadowColor = Theme.colors.primary,
            cast = ShadowCast.Diagonal,
          ),
      )
    },
    modifier =
      modifier.pressablePrint(
        interactionSource = interactionSource,
        onClick = onClick,
        onLongClick = onLongClick,
        onLongClickLabel = stringResource(Res.string.tape_actions),
      ),
  ) { measurables, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val layout = SleeveLayout.of(width.toFloat(), measures)
    val box = layout.case
    val case = measurables.single().measure(Constraints.fixed(box.width.roundToInt(), box.height.roundToInt()))
    layout(width, layout.cell.height.roundToInt()) {
      case.place(box.left.roundToInt(), box.top.roundToInt())
    }
  }
}

private class PreviewTapeSleeve(
  val name: String,
  val sleeveColor: SleeveColor,
  val available: Boolean = true,
  val sticker: String? = null,
  val picture: Boolean = true,
  val pull: Float = 0f,
  val style: SleeveStyle = SleeveStyle.Plain,
  val blocks: List<SleeveBlock>? = null,
  val danger: Boolean = false,
  val case: TapeCase = TapeCase.Sleeve,
)

private class TapeSleeveProvider : PreviewParameterProvider<PreviewTapeSleeve> {
  override val values =
    sequenceOf(
      PreviewTapeSleeve(name = "Aug 14, 2024", sleeveColor = SleeveColor.Magenta),
      PreviewTapeSleeve(name = "Cottage weekend", sleeveColor = SleeveColor.Teal),
      PreviewTapeSleeve(name = "Dec 25, 2023", sleeveColor = SleeveColor.Yellow),
      PreviewTapeSleeve(name = "Nana at 80", sleeveColor = SleeveColor.InkSoft),
      PreviewTapeSleeve(name = "Road trip", sleeveColor = SleeveColor.Teal, sticker = "New"),
      PreviewTapeSleeve(name = "Mar 2, 2023", sleeveColor = SleeveColor.Magenta, available = false),
      PreviewTapeSleeve(name = "First steps", sleeveColor = SleeveColor.Magenta, picture = false),
      PreviewTapeSleeve(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.InkSoft),
      PreviewTapeSleeve(name = "Aug 14, 2024", sleeveColor = SleeveColor.Magenta, pull = 1f),
      PreviewTapeSleeve(name = "Fright night", sleeveColor = SleeveColor.Teal, style = SleeveStyle.Horror),
      PreviewTapeSleeve(
        name = "Road trip",
        sleeveColor = SleeveColor.InkSoft,
        blocks = sampleSleeveBlocks(),
        danger = true,
      ),
      PreviewTapeSleeve(name = "Lake weekend", sleeveColor = SleeveColor.Teal, case = TapeCase.Clamshell),
      PreviewTapeSleeve(
        name = "Road trip",
        sleeveColor = SleeveColor.Magenta,
        sticker = "New",
        style = SleeveStyle.Horror,
        case = TapeCase.Clamshell,
      ),
      PreviewTapeSleeve(
        name = "Mar 2, 2023",
        sleeveColor = SleeveColor.Magenta,
        available = false,
        case = TapeCase.Clamshell,
      ),
    )
}

@Composable
private fun TapeSleeveSample(sleeve: PreviewTapeSleeve) {
  TapeSleeve(
    name = sleeve.name,
    secondLine = "Wednesday evening",
    duration = "12 min",
    sleeveColor = sleeve.sleeveColor,
    onClick = {},
    modifier = Modifier.padding(Theme.spacing.lg).width(Theme.sizes.shelfCellMin),
    available = sleeve.available,
    sticker = sleeve.sticker,
    onMoreClick = {},
    pull = { sleeve.pull },
    style = sleeve.style,
    blocks = sleeve.blocks,
    secondLineDanger = sleeve.danger,
    durationDanger = sleeve.danger,
    case = sleeve.case,
    thumbnail = if (sleeve.picture) ({ BlueScreen() }) else null,
  )
}

@Preview
@Composable
private fun TapeSleevePreview(
  @PreviewParameter(TapeSleeveProvider::class) sleeve: PreviewTapeSleeve,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { TapeSleeveSample(sleeve) }
}

private class TapeSleeveCaseProvider : PreviewParameterProvider<TapeCase> {
  override val values = TapeCase.entries.asSequence()
}

@LargeTextPreview
@Composable
private fun TapeSleeveLargeTextPreview(
  @PreviewParameter(TapeSleeveCaseProvider::class) case: TapeCase,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    TapeSleeveSample(
      PreviewTapeSleeve(name = "Grandma and grandpa anniversary", sleeveColor = SleeveColor.InkSoft, case = case),
    )
  }
}

private class HolidayProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview
@Composable
private fun TapeSleeveHolidayPreview(
  @PreviewParameter(HolidayProvider::class) holiday: Boolean,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false, holiday = holiday) {
    Row {
      TapeSleeveSample(
        PreviewTapeSleeve(name = "Christmas morning", sleeveColor = SleeveColor.Magenta, sticker = "New"),
      )
      TapeSleeveSample(PreviewTapeSleeve(name = "Cookie night", sleeveColor = SleeveColor.Teal, available = false))
    }
  }
}
