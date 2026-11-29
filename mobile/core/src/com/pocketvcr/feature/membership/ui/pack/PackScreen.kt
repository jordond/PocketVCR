package com.pocketvcr.feature.membership.ui.pack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.platform.sound.SoundDemo
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.BuyingBackHandler
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.about
import com.pocketvcr.feature.membership.ui.components.DisplayShelf
import com.pocketvcr.feature.membership.ui.components.PackShowcase
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.ownedCaption
import com.pocketvcr.feature.membership.ui.packTag
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.pack_included_caption
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.store.StandingTag
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import org.jetbrains.compose.resources.stringResource

private const val KindTagTilt = -3f

@Composable
internal fun PackScreen(
  pack: Pack,
  navigator: AppNavigator,
  model: PackModel = assistedMetroViewModel<PackModel, PackModel.Factory> { create(pack) },
) {
  val state by model.collectAsState()
  HandleEvents(model) { event ->
    when (event) {
      is PackModel.Event.Bought -> navigator.toJoined(event.item)
    }
  }
  BuyingBackHandler(state.offer)
  val buying = state.offer == ItemOffer.Buying
  val dispatcher =
    rememberDispatcher<SaleAction> { action ->
      when (action) {
        SaleAction.Back -> if (!buying) navigator.back()
        SaleAction.RetryPrice -> model.loadPrices()
        SaleAction.Buy -> model.buy()
        SaleAction.CheckHold -> model.checkHold()
        SaleAction.DismissNotice -> model.dismissNotice()
        SaleAction.BuyAgain -> model.buyAgain()
      }
    }

  PackScreen(
    pack = pack,
    sample = state.sample,
    offer = state.offer,
    purchase = state.sale.purchase,
    checkingHold = state.sale.checkingHold,
    onHear = model::hear,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun PackScreen(
  pack: Pack,
  sample: PackSample,
  offer: ItemOffer,
  purchase: PurchaseState,
  checkingHold: Boolean,
  onHear: (SoundDemo) -> Unit,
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
    val deck = remember(pack) { DeckStyle.entries.firstOrNull { it.pack == pack } }
    if (pack.kind == PackKind.Decks && deck != null) {
      DisplayShelf(
        deck = deck,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
      )
    } else {
      PackShowcase(
        pack = pack,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
        sample = sample,
        onHear = onHear,
      )
    }
    if (offer == ItemOffer.Owned) {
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

private class PreviewPackScreen(
  val pack: Pack,
  val offer: ItemOffer = ItemOffer.Buy(previewPrice(StoreItem.OfPack(pack))),
  val sample: PackSample = PackSample(),
)

private class PackScreenProvider : PreviewParameterProvider<PreviewPackScreen> {
  override val values =
    sequenceOf(
      PreviewPackScreen(Pack.RecRoom),
      PreviewPackScreen(Pack.Betamax),
      PreviewPackScreen(Pack.Betamax, sample = PackSample(pending = true)),
      PreviewPackScreen(Pack.HorrorSleeves),
      PreviewPackScreen(Pack.TopLoaderSounds),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.Owned),
      PreviewPackScreen(Pack.Rental, ItemOffer.Owned),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.Loading),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.Buying),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.OnHold),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.NotOnSale),
      PreviewPackScreen(Pack.RecRoom, ItemOffer.Offline),
    )
}

@Composable
private fun PackScreenOf(page: PreviewPackScreen) {
  PreviewTheme(Ground.Till) {
    PackScreen(
      pack = page.pack,
      sample = page.sample,
      offer = page.offer,
      purchase = PurchaseState.Idle,
      checkingHold = false,
      onHear = {},
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun PackScreenPreview(
  @PreviewParameter(PackScreenProvider::class) page: PreviewPackScreen,
) {
  PackScreenOf(page)
}

@LargeTextPreview
@Composable
private fun PackScreenLargeTextPreview() {
  PackScreenOf(PreviewPackScreen(Pack.RecRoom))
}
