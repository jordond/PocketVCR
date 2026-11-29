package com.pocketvcr.ui.membership

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_art_description_since
import com.pocketvcr.resources.card_art_never_expires
import com.pocketvcr.resources.card_art_paid_once
import com.pocketvcr.resources.card_art_since_label
import com.pocketvcr.resources.card_art_title
import com.pocketvcr.resources.hardware_brand
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.cassette.CassetteSilhouette
import com.pocketvcr.ui.hardware.cassette.measureLine
import org.jetbrains.compose.resources.stringResource

/**
 * Draws the card with its height following from its width. [since] is null for the offer, whose strip is empty.
 * [shadow] is magenta where the card is the hero. The other colours are print and stay the same on every ground.
 */
@Composable
internal fun MembershipCard(
  since: String?,
  modifier: Modifier = Modifier,
  shadow: Color = Theme.colors.shadow,
) {
  val measurer = rememberTextMeasurer()
  val type = Theme.typography
  val title = stringResource(Res.string.card_art_title)
  val description =
    if (since == null) title else stringResource(Res.string.card_art_description_since, since)
  val brand = stringResource(Res.string.hardware_brand)
  val sinceLabel = stringResource(Res.string.card_art_since_label)
  val neverExpires = stringResource(Res.string.card_art_never_expires)
  val paidOnce = stringResource(Res.string.card_art_paid_once)

  Box(
    modifier
      .aspectRatio(CardUnits.TotalWidth / CardUnits.TotalHeight)
      .semantics { contentDescription = description }
      .drawWithCache {
        val unit = size.width / CardUnits.TotalWidth
        val room = size.width
        val lines =
          listOf(
            CardLine(
              CardUnits.BrandAt,
              measureLine(
                measurer,
                brand,
                type.display,
                Palette.white,
                CardUnits.BrandSize * unit,
                room,
              ),
            ),
            CardLine(
              CardUnits.TitleAt,
              measureLine(
                measurer,
                title,
                type.display,
                Palette.ink,
                CardUnits.TitleSize * unit,
                room,
              ),
            ),
            CardLine(
              CardUnits.SinceLabelAt,
              measureLine(
                measurer,
                sinceLabel,
                type.label,
                Palette.mutedOnPaper,
                CardUnits.SinceLabelSize * unit,
                room,
              ),
            ),
            CardLine(
              CardUnits.NeverExpiresAt,
              measureLine(
                measurer,
                neverExpires,
                type.display,
                Palette.magentaDeep,
                CardUnits.FootSize * unit,
                room,
              ),
            ),
          ) +
            listOfNotNull(
              since?.let {
                CardLine(
                  CardUnits.DateAt,
                  measureLine(
                    measurer,
                    it,
                    type.hand,
                    HardwareColors.marker,
                    CardUnits.DateSize * unit,
                    room,
                  ),
                )
              },
            )
        val paid = measureLine(measurer, paidOnce, type.display, Palette.ink, CardUnits.FootSize * unit, room)
        val paidAt = Offset(CardUnits.PaidOnceRight - paid.size.width / unit, CardUnits.FootBaseline)
        val art = CardArt

        onDrawBehind {
          clipRect {
            scale(unit, unit, pivot = Offset.Zero) { drawCard(art, shadow) }
            val placed = lines + CardLine(paidAt, paid)
            placed.forEach { line ->
              val baseline = line.layout.getLineBaseline(0)
              drawText(line.layout, topLeft = Offset(line.at.x * unit, line.at.y * unit - baseline))
            }
          }
        }
      },
  )
}

private class CardLine(
  val at: Offset,
  val layout: TextLayoutResult,
)

private fun DrawScope.drawCard(
  art: CardPaths,
  shadow: Color,
) {
  val corner = CornerRadius(CardUnits.Corner)
  val card = Size(CardUnits.Width, CardUnits.Height)
  drawRoundRect(
    shadow,
    topLeft = Offset(CardUnits.ShadowOffset, CardUnits.ShadowOffset),
    size = card,
    cornerRadius = CornerRadius(CardUnits.Corner + CardUnits.ShadowGrow),
  )
  drawRoundRect(Palette.white, size = card, cornerRadius = corner)
  drawPath(art.band, Palette.magenta)
  drawRect(
    Palette.yellow,
    topLeft = Offset(0f, CardUnits.BandHeight),
    size = Size(CardUnits.Width, CardUnits.StripeHeight),
  )
  translate(CardUnits.MarkLeft, CardUnits.MarkTop) {
    scale(CardUnits.MarkScale, CardUnits.MarkScale, pivot = Offset.Zero) {
      drawPath(CassetteSilhouette.path, Palette.white)
    }
  }
  drawRoundRect(
    Palette.paper,
    topLeft = CardUnits.Strip.topLeft,
    size = CardUnits.Strip.size,
    cornerRadius = CornerRadius(CardUnits.StripCorner),
  )
  drawRoundRect(
    Palette.ink,
    topLeft = CardUnits.Strip.topLeft,
    size = CardUnits.Strip.size,
    cornerRadius = CornerRadius(CardUnits.StripCorner),
    style = Stroke(CardUnits.StripOutline),
  )
  CardUnits.HeavyBars.forEach { drawBar(it, CardUnits.HeavyWidth) }
  CardUnits.LightBars.forEach { drawBar(it, CardUnits.LightWidth) }
  drawRoundRect(
    Palette.ink,
    size = card,
    cornerRadius = corner,
    style = Stroke(CardUnits.Outline),
  )
}

private fun DrawScope.drawBar(
  x: Float,
  width: Float,
) {
  drawLine(
    Palette.ink,
    start = Offset(x, CardUnits.Strip.top),
    end = Offset(x, CardUnits.Strip.bottom),
    strokeWidth = width,
  )
}

private class CardPaths {
  val band: Path =
    Path().apply {
      val r = CardUnits.Corner
      moveTo(0f, CardUnits.BandHeight)
      lineTo(0f, r)
      arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
      lineTo(CardUnits.Width - r, 0f)
      arcTo(Rect(CardUnits.Width - 2 * r, 0f, CardUnits.Width, 2 * r), 270f, 90f, false)
      lineTo(CardUnits.Width, CardUnits.BandHeight)
      close()
    }
}

private val CardArt = CardPaths()

/**
 * Places each text by its baseline's left end, as the board gives it.
 */
internal object CardUnits {
  const val Width = 428f
  const val Height = 270f
  const val ShadowOffset = 12f
  const val TotalWidth = Width + ShadowOffset
  const val TotalHeight = Height + ShadowOffset
  const val Corner = 16f
  const val Outline = 6f
  const val ShadowGrow = 2f

  const val BandHeight = 72f
  const val StripeHeight = 6f
  const val MarkLeft = 322f
  const val MarkTop = 16f
  const val MarkScale = 0.22f

  val BrandAt = Offset(24f, 50f)
  const val BrandSize = 30f
  val TitleAt = Offset(24f, 122f)
  const val TitleSize = 26f
  val SinceLabelAt = Offset(24f, 156f)
  const val SinceLabelSize = 12f

  val Strip = Rect(24f, 164f, 24f + 204f, 164f + 54f)
  const val StripCorner = 4f
  const val StripOutline = 3f
  val DateAt = Offset(38f, 202f)
  const val DateSize = 28f

  val HeavyBars = listOf(256f, 264f, 270f, 282f, 290f, 302f, 308f, 320f, 332f, 338f, 350f, 362f, 370f, 378f, 392f, 400f)
  const val HeavyWidth = 4f
  val LightBars = listOf(276f, 296f, 326f, 344f, 356f, 385f)
  const val LightWidth = 2f

  const val FootBaseline = 250f
  val NeverExpiresAt = Offset(24f, FootBaseline)
  const val PaidOnceRight = 404f
  const val FootSize = 13f
}

private class PreviewMembershipCard(
  val since: String?,
  val hero: Boolean,
  val ground: Ground = Ground.Till,
)

private class MembershipCardProvider : PreviewParameterProvider<PreviewMembershipCard> {
  override val values =
    sequenceOf(
      PreviewMembershipCard("Nov 2026", hero = true),
      PreviewMembershipCard(null, hero = false),
      PreviewMembershipCard("September 2026", hero = false, ground = Ground.Paper),
      PreviewMembershipCard("Nov 2026", hero = true, ground = Ground.Takeover),
    )
}

@Composable
private fun MembershipCardSamples(card: PreviewMembershipCard) {
  Column(
    Modifier.padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    MembershipCard(
      card.since,
      Modifier.width(Theme.sizes.cardHero),
      if (card.hero) Theme.colors.primary else Theme.colors.shadow,
    )
    MembershipCard(card.since, Modifier.width(Theme.sizes.cardRow))
  }
}

@Preview
@Composable
private fun MembershipCardPreview(
  @PreviewParameter(MembershipCardProvider::class) card: PreviewMembershipCard,
) {
  PreviewTheme(ground = card.ground, fillWindow = false) { MembershipCardSamples(card) }
}

@LargeTextPreview
@Composable
private fun MembershipCardLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    MembershipCardSamples(PreviewMembershipCard("Nov 2026", hero = true))
  }
}
