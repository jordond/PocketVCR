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
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.kit.overlay.Sheet
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.body
import com.pocketvcr.feature.membership.ui.components.BuyButton
import com.pocketvcr.feature.membership.ui.previewPrice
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
import com.pocketvcr.ui.membership.MembershipCard
import org.jetbrains.compose.resources.stringResource

private const val TagTilt = -3f

private const val SheetCardShare = 0.4f

/**
 * Says so where nothing is sold, and only closes. [onNotNow] closes the sheet as [onClose] does, and is counted apart
 * from a swipe away.
 */
@Composable
internal fun GateSheet(
  gate: Gate?,
  storeOpen: Boolean,
  offer: ItemOffer,
  onBuy: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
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
          enabled = offer != ItemOffer.Buying,
        )
      } else {
        Button(
          text = Res.string.gate_ok,
          onClick = onClose,
          modifier = Modifier.padding(top = Theme.spacing.xs, end = Theme.elevation.sm).fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun CardOnOffer(modifier: Modifier = Modifier) {
  GroundSurface(Ground.Paper, modifier = modifier) {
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

private class PreviewGateSheet(
  val gate: Gate,
  val storeOpen: Boolean = true,
  val offer: ItemOffer = ItemOffer.Buy(previewPrice()),
)

// The sheet slides up, so a still preview shows it once run.
private class GateSheetProvider : PreviewParameterProvider<PreviewGateSheet> {
  override val values =
    Gate.entries.asSequence().map { PreviewGateSheet(it) } +
      sequenceOf(
        PreviewGateSheet(Gate.Quality, storeOpen = false),
        PreviewGateSheet(Gate.Shelf, offer = ItemOffer.Loading),
        PreviewGateSheet(Gate.Shelf, offer = ItemOffer.Buying),
        PreviewGateSheet(Gate.Shelf, offer = ItemOffer.OnHold),
      )
}

@Composable
private fun GateSheetOf(sheet: PreviewGateSheet) {
  PreviewTheme {
    GateSheet(gate = sheet.gate, storeOpen = sheet.storeOpen, offer = sheet.offer, onBuy = {}, onClose = {})
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun GateSheetPreview(
  @PreviewParameter(GateSheetProvider::class) sheet: PreviewGateSheet,
) {
  GateSheetOf(sheet)
}

@LargeTextPreview
@Composable
private fun GateSheetLargeTextPreview() {
  GateSheetOf(PreviewGateSheet(Gate.Shelf))
}
