package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.export.ClockField
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLoopPhase
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_own_clock
import com.pocketvcr.resources.export_own_clock_hint
import com.pocketvcr.resources.export_own_day
import com.pocketvcr.resources.export_own_decade_back
import com.pocketvcr.resources.export_own_decade_on
import com.pocketvcr.resources.export_own_earlier
import com.pocketvcr.resources.export_own_half
import com.pocketvcr.resources.export_own_half_short
import com.pocketvcr.resources.export_own_hour
import com.pocketvcr.resources.export_own_later
import com.pocketvcr.resources.export_own_minute
import com.pocketvcr.resources.export_own_month
import com.pocketvcr.resources.export_own_part
import com.pocketvcr.resources.export_own_set
import com.pocketvcr.resources.export_own_year
import com.pocketvcr.ui.hardware.CamcorderSet
import com.pocketvcr.ui.hardware.HardwareSet
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.RentalSet
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val HoursOnDial = 12
private const val Noon = 12
private const val MonthLetters = 3
private const val FlashLitShare = 0.5f
private const val FlashDimAlpha = 0.12f
private const val Decade = 10

/**
 * Sets the clock as a VCR's is: tap a part of the deck's display to pick it, then step it with the keys under it.
 * The picked part flashes, held lit while it is being stepped. Drawn in the owner's deck colours.
 */
@Composable
internal fun DeckClock(
  at: LocalDateTime,
  onStep: (ClockField, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selected by rememberSaveable { mutableStateOf(ClockField.Year) }
  val held = remember { mutableStateOf(false) }
  var steps by remember { mutableIntStateOf(0) }
  LaunchedEffect(steps) {
    if (steps == 0) return@LaunchedEffect
    held.value = true
    delay(Motion.ClockHold.toLong())
    held.value = false
  }
  val step: (ClockField, Int) -> Unit = { field, by ->
    steps++
    onStep(field, by)
  }
  val name = stringResource(selected.label)
  val reading = stringResource(Res.string.export_own_part, name, at.shown(selected))
  val keyState = Modifier.semantics { stateDescription = reading }

  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(Res.string.export_own_clock, modifier = Modifier.weight(1f), style = Theme.typography.label)
      Text(Res.string.export_own_clock_hint, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    ClockDisplay(at, selected, held, onSelect = { selected = it })
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.lg, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        icon = Icons.Minus,
        contentDescription = stringResource(Res.string.export_own_earlier, name),
        onClick = { step(selected, -1) },
        modifier = keyState,
        elevation = Theme.elevation.md,
        size = Theme.sizes.clockStepKey,
      )
      Text(
        stringResource(selected.shortLabel),
        modifier = Modifier.widthIn(min = Theme.sizes.clockStepName),
        color = Theme.colors.highlight,
        style = Theme.typography.button,
        textAlign = TextAlign.Center,
      )
      IconButton(
        icon = Icons.Plus,
        contentDescription = stringResource(Res.string.export_own_later, name),
        onClick = { step(selected, 1) },
        modifier = keyState,
        elevation = Theme.elevation.md,
        size = Theme.sizes.clockStepKey,
      )
    }
    PairOrStack(gap = Theme.spacing.sm) {
      Button(
        text = Res.string.export_own_decade_back,
        onClick = {
          selected = ClockField.Year
          step(ClockField.Year, -Decade)
        },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        fullWidth = true,
      )
      Button(
        text = Res.string.export_own_decade_on,
        onClick = {
          selected = ClockField.Year
          step(ClockField.Year, Decade)
        },
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        fullWidth = true,
      )
    }
  }
}

/**
 * Lays two keys side by side at equal widths when each fits in half the row, and one over the other when one does
 * not, as with large text, since a kit button keeps its words on one line.
 */
@Composable
private fun PairOrStack(
  gap: Dp,
  content: @Composable () -> Unit,
) {
  Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
    val width = constraints.maxWidth
    val space = gap.roundToPx()
    val half = (width - space) / 2
    val sideBySide = measurables.all { it.maxIntrinsicWidth(constraints.maxHeight) <= half }
    val each = if (sideBySide) half else width
    val placeables = measurables.map { it.measure(constraints.copy(minWidth = each, maxWidth = each)) }
    val height =
      if (sideBySide) placeables.maxOf { it.height } else placeables.sumOf { it.height } + space * (placeables.size - 1)
    layout(width, height) {
      var x = 0
      var y = 0
      placeables.forEach {
        it.place(x, y)
        if (sideBySide) x += each + space else y += it.height + space
      }
    }
  }
}

/**
 * Draws the deck's display: the date, then the time, each part a key. Wraps the time under the date where the line
 * runs out, as it does with large text.
 */
@Composable
private fun ClockDisplay(
  at: LocalDateTime,
  selected: ClockField,
  held: State<Boolean>,
  onSelect: (ClockField) -> Unit,
) {
  val deck = LocalHardwareSet.current.deck
  val frame = Theme.shapes.sm
  val still = skipMotion()
  val flash = if (still) null else rememberLoopPhase(Motion.BlinkLoop, "clockFlash")
  val lit: () -> Boolean = { flash == null || held.value || flash.value < FlashLitShare }
  val style =
    Theme.typography.deck.clock
      .copy(color = deck.displayGlow)
  val caption = stringResource(Res.string.export_own_set, stringResource(selected.shortLabel)).uppercase()

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .offsetShadow(Theme.elevation.md, frame, Theme.colors.shadow)
        .background(deck.face, frame)
        .border(Theme.borders.regular, Theme.colors.shadow, frame)
        .padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    FlowRow(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(deck.displayGround, Theme.shapes.xs)
          .padding(horizontal = Theme.spacing.xs, vertical = Theme.spacing.xxs),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterHorizontally),
    ) {
      val part: @Composable (ClockField) -> Unit = { field ->
        ClockPart(field, at.shown(field), field == selected, lit, style, deck.displayGlow, onSelect)
      }
      Row(verticalAlignment = Alignment.Bottom) {
        part(ClockField.Month)
        part(ClockField.Day)
        part(ClockField.Year)
      }
      Row(verticalAlignment = Alignment.Bottom) {
        part(ClockField.Hour)
        Text(
          ":",
          modifier = Modifier.padding(bottom = Theme.spacing.xs).clearAndSetSemantics { },
          style = style,
        )
        part(ClockField.Minute)
        part(ClockField.Half)
      }
    }
    Text(caption, color = Theme.colors.highlight, style = Theme.typography.readoutSmall, textAlign = TextAlign.Center)
  }
}

@Composable
private fun ClockPart(
  field: ClockField,
  value: String,
  isSelected: Boolean,
  lit: () -> Boolean,
  style: TextStyle,
  glow: Color,
  onSelect: (ClockField) -> Unit,
) {
  val underline = Theme.borders.regular
  val description = stringResource(Res.string.export_own_part, stringResource(field.label), value)
  Box(
    modifier =
      Modifier
        .heightIn(min = Theme.sizes.touchTarget)
        .clickable { onSelect(field) }
        .clearAndSetSemantics {
          role = Role.Button
          selected = isSelected
          contentDescription = description
        }.then(
          if (isSelected) {
            Modifier.drawBehind {
              val line = underline.toPx()
              drawRect(glow, Offset(0f, size.height - line), Size(size.width, line))
            }
          } else {
            Modifier
          },
        ).padding(horizontal = Theme.spacing.xxs, vertical = underline + Theme.spacing.xxs),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Text(
      value,
      modifier = if (isSelected) Modifier.graphicsLayer { alpha = if (lit()) 1f else FlashDimAlpha } else Modifier,
      style = style,
      maxLines = 1,
    )
  }
}

private val ClockField.label: StringResource
  get() =
    when (this) {
      ClockField.Month -> Res.string.export_own_month
      ClockField.Day -> Res.string.export_own_day
      ClockField.Year -> Res.string.export_own_year
      ClockField.Hour -> Res.string.export_own_hour
      ClockField.Minute -> Res.string.export_own_minute
      ClockField.Half -> Res.string.export_own_half
    }

private val ClockField.shortLabel: StringResource
  get() = if (this == ClockField.Half) Res.string.export_own_half_short else label

// The camcorder font has English month names only, so the display shows the same.
private fun LocalDateTime.shown(field: ClockField): String =
  when (field) {
    ClockField.Month -> month.name.take(MonthLetters)
    ClockField.Day -> day.toString()
    ClockField.Year -> year.toString()
    ClockField.Hour -> ((hour % HoursOnDial).takeIf { it != 0 } ?: HoursOnDial).toString()
    ClockField.Minute -> minute.toString().padStart(2, '0')
    ClockField.Half -> if (hour < Noon) "AM" else "PM"
  }

@Composable
private fun DeckClockPreview(
  set: HardwareSet,
  fontScale: Float? = null,
) {
  PreviewTheme(Ground.Night, fontScale = fontScale, fillWindow = false) {
    CompositionLocalProvider(LocalHardwareSet provides set) {
      DeckClock(LocalDateTime(1994, 6, 14, 15, 32), onStep = { _, _ -> })
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun DeckClockRentalPreview() = DeckClockPreview(RentalSet)

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun DeckClockCamcorderPreview() = DeckClockPreview(CamcorderSet)

@LargeTextPreview
@Composable
private fun DeckClockLargeTextPreview() = DeckClockPreview(RentalSet)
