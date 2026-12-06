package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.previewTapes
import com.pocketvcr.feature.membership.ui.pack.PackSample
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_members_case
import com.pocketvcr.resources.card_members_deck
import com.pocketvcr.resources.card_perk_pack
import com.pocketvcr.resources.pack_members_case_line
import com.pocketvcr.resources.pack_members_deck_about
import com.pocketvcr.resources.pack_sleeve_sample
import com.pocketvcr.resources.pack_sleeve_shown
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.resources.store_members_description
import com.pocketvcr.resources.store_members_line
import com.pocketvcr.resources.store_members_shelf
import com.pocketvcr.resources.store_members_tag
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.deck.DeckTape
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.hardware
import com.pocketvcr.ui.print.InkBandedCard
import com.pocketvcr.ui.sleeve.ClamshellAspectRatio
import com.pocketvcr.ui.sleeve.ClamshellCase
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.tapePrint
import com.pocketvcr.ui.store.PriceTag
import com.pocketvcr.ui.store.StandingTag
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min
import kotlin.math.roundToInt

private const val IdleReadout = "0:00:00"

/**
 * Shows the store's members' shelf: the shut case and the Gold deck behind glass, tagged "With the card", or
 * "Yours" once [owned]. One button to the card's page.
 */
@Composable
internal fun MembersShelf(
  owned: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  InkBandedCard(
    heading = stringResource(Res.string.store_members_shelf),
    icon = Icons.Lock,
    press = rememberPressProgress(interactionSource),
    modifier = modifier.pressablePrint(interactionSource, onClick),
  ) {
    Column(
      Modifier.padding(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      val description = stringResource(Res.string.store_members_description)
      DisplayCase(Modifier.semantics { contentDescription = description }) {
        StandInCase(Theme.sizes.sleeveSample)
        GoldDeck(tape = null, Modifier.width(Theme.sizes.membersShelfDeck))
      }
      Text(Res.string.card_perk_pack, style = Theme.typography.cardTitle)
      Text(Res.string.store_members_line, color = Theme.colors.contentMuted, style = Theme.typography.caption)
      if (owned) {
        StandingTag(stringResource(Res.string.store_card_yours))
      } else {
        PriceTag(stringResource(Res.string.store_members_tag))
      }
    }
  }
}

/**
 * Shows the card page's members' shelf: the case on the customer's newest tape, [sample], and the Gold deck with
 * that tape seated. An empty shelf shows a stand-in tape.
 */
@Composable
internal fun MembersShelfBlock(
  sample: PackSample,
  modifier: Modifier = Modifier,
) {
  val zone = remember { TimeZone.currentSystemDefault() }
  val print = sample.tape?.let { tapePrint(it, zone, sample.picture) }
  InkBandedCard(heading = stringResource(Res.string.store_members_shelf), modifier = modifier) {
    Column(
      Modifier.padding(Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val height = Theme.sizes.sleeveSample
        PrintedAtOneSize {
          when {
            print != null -> TapeCase(print, height)
            // Kept, empty, while the tape is looked up, so nothing moves when it comes.
            sample.pending -> Box(Modifier.size(height * ClamshellAspectRatio, height))
            else -> StandInCase(height)
          }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
          Text(Res.string.card_members_case, style = Theme.typography.cardTitle)
          Text(Res.string.pack_members_case_line, color = Theme.colors.contentMuted, style = Theme.typography.caption)
          if (print != null) {
            Text(
              stringResource(Res.string.pack_sleeve_shown, print.name),
              color = Theme.colors.contentMuted,
              style = Theme.typography.caption,
            )
          }
        }
      }
      PrintedAtOneSize {
        GoldDeck(
          tape = print?.let { DeckTape(label = it.name, sleeveColor = it.sleeveColor) },
          modifier =
            Modifier
              .align(
                Alignment.CenterHorizontally,
              ).widthIn(max = Theme.sizes.idleHardware)
              .fillMaxWidth(),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        Text(Res.string.card_members_deck, style = Theme.typography.cardTitle)
        Text(Res.string.pack_members_deck_about, color = Theme.colors.contentMuted, style = Theme.typography.caption)
      }
    }
  }
}

/**
 * Draws the glass case the packs stand in, on a ledge.
 */
@Composable
private fun DisplayCase(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val shape = Theme.shapes.xs
  Column(modifier.fillMaxWidth()) {
    Box(
      Modifier
        .fillMaxWidth()
        .clearAndSetSemantics {}
        .background(Theme.colors.surface, shape)
        .border(Theme.borders.regular, Theme.colors.shadow, shape)
        .padding(horizontal = Theme.spacing.sm)
        .padding(top = Theme.spacing.md),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Row(
        Modifier.shrinkToFit(),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        verticalAlignment = Alignment.Bottom,
      ) {
        PrintedAtOneSize(content)
      }
    }
    Box(
      Modifier
        .fillMaxWidth()
        .height(Theme.spacing.xs)
        .background(Theme.colors.shadow),
    )
  }
}

/**
 * Draws [content]'s print at the size the drawing was made for, whatever the system's text size. The drawings here
 * say nothing to a screen reader and their print is part of the picture, so larger text would only crowd it; the
 * words around them still follow the text size.
 */
@Composable
private fun PrintedAtOneSize(content: @Composable () -> Unit) {
  val density = LocalDensity.current
  CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f), content = content)
}

/**
 * Lays the content out at its own width and scales it down, whole, where there is less room, so a narrow phone
 * shows the same drawings smaller rather than squeezed.
 */
private fun Modifier.shrinkToFit(): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val scale = if (constraints.hasBoundedWidth) min(1f, constraints.maxWidth.toFloat() / placeable.width) else 1f
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
      placeable.placeWithLayer(0, 0) {
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0f, 0f)
      }
    }
  }

@Composable
private fun StandInCase(height: Dp) {
  ClamshellCase(
    name = stringResource(Res.string.pack_sleeve_sample),
    secondLine = "",
    duration = "",
    sleeveColor = SleeveColor.Magenta,
    modifier = Modifier.size(height * ClamshellAspectRatio, height).clearAndSetSemantics {},
    elevation = Theme.elevation.none,
  )
}

@Composable
private fun TapeCase(
  print: SleevePrint,
  height: Dp,
) {
  ClamshellCase(
    name = print.name,
    secondLine = print.secondLine,
    duration = print.duration,
    sleeveColor = print.sleeveColor,
    modifier = Modifier.size(height * ClamshellAspectRatio, height).clearAndSetSemantics {},
    style = print.style,
    stickers = print.stickers,
    elevation = Theme.elevation.none,
    thumbnail =
      print.picture?.let {
        { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop) }
      },
  )
}

@Composable
private fun GoldDeck(
  tape: DeckTape?,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(LocalHardwareSet provides DeckStyle.GoldCard.hardware) {
    VcrDeck(
      readout = IdleReadout,
      modifier = modifier.clearAndSetSemantics {},
      tape = tape,
      lid = { 1f },
    )
  }
}

private class MembersShelfProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(false, true)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun MembersShelfPreview(
  @PreviewParameter(MembersShelfProvider::class) owned: Boolean,
) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    MembersShelf(owned = owned, onClick = {}, modifier = Modifier.padding(Theme.spacing.md))
  }
}

@LargeTextPreview
@Composable
private fun MembersShelfLargeTextPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) {
    MembersShelf(owned = false, onClick = {}, modifier = Modifier.padding(Theme.spacing.md))
  }
}

private class MembersShelfBlockProvider : PreviewParameterProvider<PackSample> {
  override val values =
    sequenceOf(
      PackSample(previewTape()),
      PackSample(),
      PackSample(pending = true),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun MembersShelfBlockPreview(
  @PreviewParameter(MembersShelfBlockProvider::class) sample: PackSample,
) {
  PreviewTheme(Ground.Till, fillWindow = false) {
    MembersShelfBlock(sample, Modifier.padding(Theme.spacing.md))
  }
}

@LargeTextPreview
@Composable
private fun MembersShelfBlockLargeTextPreview() {
  PreviewTheme(Ground.Till, fillWindow = false) {
    MembersShelfBlock(PackSample(previewTape()), Modifier.padding(Theme.spacing.md))
  }
}

private fun previewTape(): Tape = previewTapes(1).single()
