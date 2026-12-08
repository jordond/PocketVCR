package com.pocketvcr.ui.print

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.foundation.pressableShadow
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.cassette.stripeAccent

/**
 * Draws a white card under a [color] band. With [press] the card moves into its shadow as it is pressed.
 */
@Composable
internal fun BandedCard(
  heading: String,
  color: SleeveColor,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  trailing: String? = null,
  press: State<Float>? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  // The card is white, so what is in it takes the paper colours, whose muted text reads on white.
  ProvideGround(Ground.Paper) {
    val shape = Theme.shapes.sm
    Surface(
      modifier.fillMaxWidth().pressableShadow(press, Theme.elevation.md, shape, Theme.colors.shadow),
      shape = shape,
    ) {
      Column {
        // A pressable card is one button: a heading inside it would stop heading navigation on the button.
        BandTop(heading, color.band, icon, trailing, Theme.sizes.groupBand, asHeading = press == null)
        Separator(thickness = Theme.borders.regular)
        content()
      }
    }
  }
}

/**
 * Draws a card on the night ground: an ink band with a yellow heading over a magenta stripe, an ink body and a
 * magenta shadow, for what is kept behind the counter. With [press] the card moves into its shadow as it is
 * pressed.
 */
@Composable
internal fun InkBandedCard(
  heading: String,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  press: State<Float>? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  ProvideGround(Ground.Night) {
    val shape = Theme.shapes.sm
    Surface(
      modifier.fillMaxWidth().pressableShadow(press, Theme.elevation.md, shape, Palette.magenta),
      shape = shape,
      color = Theme.colors.ground,
      borderColor = Theme.colors.shadow,
    ) {
      Column {
        // A pressable card is one button: a heading inside it would stop heading navigation on the button.
        BandTop(heading, InkBand, icon, trailing = null, Theme.sizes.groupBand, asHeading = press == null)
        content()
      }
    }
  }
}

private class Band(
  val fill: Color,
  val content: Color,
  val accent: Color,
)

private val SleeveColor.band: Band
  get() = Band(fill, content, stripeAccent)

private val InkBand = Band(Palette.ink, Palette.yellow, Palette.magenta)

@Composable
internal fun BandHeading(
  heading: String,
  color: SleeveColor,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  trailing: String? = null,
) {
  ProvideGround(Ground.Paper) {
    Surface(modifier.fillMaxWidth(), shape = Theme.shapes.xs, elevation = Theme.elevation.sm) {
      Column {
        BandTop(heading, color.band, icon, trailing, Theme.sizes.band)
      }
    }
  }
}

@Composable
private fun BandTop(
  heading: String,
  color: Band,
  icon: ImageVector?,
  trailing: String?,
  height: Dp,
  asHeading: Boolean = true,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(height)
        .background(color.fill)
        .padding(horizontal = Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) Icon(icon, tint = color.content, size = Theme.sizes.iconSmall)
    // The band has a fixed height, so a long heading shrinks to stay whole.
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      FittedText(
        text = heading,
        modifier = if (asHeading) Modifier.semantics { heading() } else Modifier,
        color = color.content,
        style = Theme.typography.cardTitle,
        textAlign = TextAlign.Start,
        maxLines = 1,
      )
    }
    if (trailing != null) {
      Text(trailing, color = color.content, style = Theme.typography.caption, maxLines = 1)
    }
  }
  Separator(color = color.accent, thickness = Theme.sizes.groupAccent)
}

private class PreviewBandedCard(
  val color: SleeveColor,
  val ground: Ground = Ground.Counter,
)

private class BandedCardProvider : PreviewParameterProvider<PreviewBandedCard> {
  override val values =
    SleeveColor.entries.asSequence().map { PreviewBandedCard(it) } + PreviewBandedCard(SleeveColor.Teal, Ground.Aisle)
}

@Composable
private fun BandedCardSamples(card: PreviewBandedCard) {
  Column(
    modifier = Modifier.padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    BandedCard("The deck", card.color, icon = Icons.Deck) {
      Text("A row", Modifier.padding(Theme.spacing.md))
    }
    BandHeading("March 2024", card.color, trailing = "12 videos")
    BandHeading("Grandma and grandpa at the lake house", card.color, trailing = "12 videos")
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun InkBandedCardPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    InkBandedCard("Members' shelf", Modifier.padding(Theme.spacing.md), icon = Icons.Lock) {
      Text("A row", Modifier.padding(Theme.spacing.md))
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun BandedCardPreview(
  @PreviewParameter(BandedCardProvider::class) card: PreviewBandedCard,
) {
  PreviewTheme(ground = card.ground, fillWindow = false) { BandedCardSamples(card) }
}

@LargeTextPreview
@Composable
private fun BandedCardLargeTextPreview() {
  PreviewTheme(ground = Ground.Counter, fillWindow = false) {
    BandedCardSamples(PreviewBandedCard(SleeveColor.Magenta))
  }
}
