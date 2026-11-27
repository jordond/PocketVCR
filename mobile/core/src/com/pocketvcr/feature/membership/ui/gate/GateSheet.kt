package com.pocketvcr.feature.membership.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.body
import com.pocketvcr.feature.membership.ui.components.BuyButton
import com.pocketvcr.feature.membership.ui.title
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gate_card_line
import com.pocketvcr.resources.gate_closed_body
import com.pocketvcr.resources.gate_closed_title
import com.pocketvcr.resources.gate_not_now
import com.pocketvcr.resources.gate_ok
import com.pocketvcr.resources.gate_tag
import com.pocketvcr.resources.gate_tag_closed
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Sheet
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.ktx.rememberLast
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val TagTilt = -3f

/** The card's width in the sheet, as a share of the hero's. */
private const val SheetCardShare = 0.4f

/**
 * The members-only sheet: what the gate is, the card, and the way to buy it without
 * leaving the screen. Where nothing is sold it says so and only closes.
 */
@Composable
internal fun GateSheet(
  gate: Gate?,
  storeOpen: Boolean,
  offer: Offer,
  onBuy: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  /** The "Not now" button, which closes the sheet as [onClose] does and is counted apart from a swipe away. */
  onNotNow: () -> Unit = onClose,
) {
  // The sheet slides away after the gate is cleared, and it keeps its words while it does.
  val shown = rememberLast(gate)
  Sheet(visible = gate != null, onDismiss = onClose, modifier = modifier) {
    if (shown == null) return@Sheet
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
      Tag(
        if (storeOpen) Res.string.gate_tag else Res.string.gate_tag_closed,
        modifier = Modifier.padding(top = Theme.spacing.xxs),
        tiltDegrees = TagTilt,
      )
      Text(if (storeOpen) shown.title else Res.string.gate_closed_title, style = Theme.typography.title)
      Text(
        if (storeOpen) shown.body() else stringResource(Res.string.gate_closed_body, shown.body()),
        style = Theme.typography.bodyLarge,
      )
      if (storeOpen) {
        CardOnOffer(Modifier.padding(top = Theme.spacing.xs))
        BuyButton(
          offer = offer,
          copy = SaleCopy.Card,
          onBuy = onBuy,
          modifier = Modifier.padding(top = Theme.spacing.xs, end = Theme.elevation.sm),
        )
        Button(
          text = Res.string.gate_not_now,
          onClick = onNotNow,
          modifier = Modifier.align(Alignment.CenterHorizontally),
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
          enabled = offer != Offer.Buying,
        )
      } else {
        Button(
          text = Res.string.gate_ok,
          onClick = onClose,
          modifier = Modifier.padding(top = Theme.spacing.xs, end = Theme.elevation.sm),
          fullWidth = true,
        )
      }
    }
  }
}

@Composable
private fun CardOnOffer(modifier: Modifier = Modifier) {
  Ground(Ground.Paper, modifier = modifier) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = Theme.colors.ground,
      borderWidth = Theme.borders.thin,
    ) {
      Row(
        Modifier.padding(Theme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MembershipCard(since = null, modifier = Modifier.width(Theme.sizes.cardHero * SheetCardShare))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
          Text(Res.string.store_card_name, style = Theme.typography.cardTitle)
          Text(Res.string.gate_card_line, color = Theme.colors.contentMuted, style = Theme.typography.caption)
        }
      }
    }
  }
}

private class GateBoard(
  val gate: Gate,
  val storeOpen: Boolean = true,
  val offer: Offer = Offer.Buy(DisplayPrice("USD 4.99")),
)

/** One value per gate, and the sheet where nothing is sold. The sheet slides up, so a still preview shows it once run. */
private class GateBoardProvider : PreviewParameterProvider<GateBoard> {
  override val values =
    Gate.entries.asSequence().map { GateBoard(it) } +
      sequenceOf(
        GateBoard(Gate.Quality, storeOpen = false),
        GateBoard(Gate.Shelf, offer = Offer.Buying),
        GateBoard(Gate.Shelf, offer = Offer.OnHold),
      )
}

@Preview
@Composable
private fun GateSheetPreview(
  @PreviewParameter(GateBoardProvider::class) board: GateBoard,
) {
  Theme {
    GateSheet(gate = board.gate, storeOpen = board.storeOpen, offer = board.offer, onBuy = {}, onClose = {})
  }
}
