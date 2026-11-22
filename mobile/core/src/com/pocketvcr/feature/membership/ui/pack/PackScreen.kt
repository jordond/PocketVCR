package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.platform.sound.SoundSample
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.about
import com.pocketvcr.feature.membership.ui.components.DisplayShelf
import com.pocketvcr.feature.membership.ui.components.PackPreview
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.ownedCaption
import com.pocketvcr.feature.membership.ui.packTag
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.pack_included_caption
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

private const val KindTagTilt = -3f

@Composable
internal fun PackScreen(
  pack: Pack,
  model: PackModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val sample by model.sample.collectAsState()
  LaunchedEffect(model, pack) { model.open(pack) }
  PackScreen(
    pack = pack,
    sample = sample,
    offer = state.offer,
    purchase = state.purchase,
    checkingHold = state.checkingHold,
    onHear = model::hear,
    dispatcher = rememberSaleDispatcher(model, state.offer),
  )
}

/**
 * A pack's page: what it is, what it looks or sounds like, and on the counter the button
 * that buys it. A deck is on display beside its box.
 */
@Composable
internal fun PackScreen(
  pack: Pack,
  sample: PackSample,
  offer: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  onHear: (SoundSample) -> Unit,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  SalePage(
    offer = offer,
    copy = SaleCopy.Pack,
    purchase = purchase,
    checkingHold = checkingHold,
    dispatcher = dispatcher,
    modifier = modifier,
    headerEnd = { Tag(pack.kind.packTag, color = Theme.colors.surface, tiltDegrees = KindTagTilt) },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      ScreenTitle(pack.title)
      Text(pack.about, color = Theme.colors.contentMuted, style = Theme.typography.body)
    }
    // A deck stands on display beside its box; every other kind is shown as it was.
    val deck = remember(pack) { DeckStyle.entries.firstOrNull { it.pack == pack } }
    if (pack.kind == PackKind.Decks && deck != null) {
      DisplayShelf(
        deck = deck,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
      )
    } else {
      PackPreview(
        pack = pack,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
        sample = sample,
        onHear = onHear,
      )
    }
    if (offer == Offer.Owned) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        StandingTag(stringResource(if (pack.included) Res.string.pack_included else Res.string.store_card_yours))
        Text(
          if (pack.included) Res.string.pack_included_caption else pack.kind.ownedCaption,
          style = Theme.typography.body,
        )
      }
    }
  }
}

private class PackBoard(
  val pack: Pack,
  val offer: Offer = Offer.Buy(DisplayPrice("USD 1.99")),
)

/** One page per kind, then the states of one page. */
private class PackBoardProvider : PreviewParameterProvider<PackBoard> {
  override val values =
    sequenceOf(
      PackBoard(Pack.RecRoom),
      PackBoard(Pack.Betamax),
      PackBoard(Pack.HorrorSleeves),
      PackBoard(Pack.TopLoaderSounds),
      PackBoard(Pack.RecRoom, Offer.Owned),
      PackBoard(Pack.Rental, Offer.Owned),
      PackBoard(Pack.RecRoom, Offer.OnHold),
      PackBoard(Pack.RecRoom, Offer.NotOnSale),
      PackBoard(Pack.RecRoom, Offer.Offline),
    )
}

@Preview
@Composable
private fun PackScreenPreview(
  @PreviewParameter(PackBoardProvider::class) board: PackBoard,
) {
  Theme {
    PackScreen(
      pack = board.pack,
      sample = PackSample(),
      offer = board.offer,
      purchase = Purchase.Idle,
      checkingHold = false,
      onHear = {},
      dispatcher = {},
    )
  }
}
