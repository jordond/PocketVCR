package com.pocketvcr.feature.membership.ui.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.BuyingBackHandler
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.components.MembersShelfBlock
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.pack.PackSample
import com.pocketvcr.feature.membership.ui.previewMember
import com.pocketvcr.feature.membership.ui.previewPrice
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.card_launch_price
import com.pocketvcr.resources.card_perk_icons
import com.pocketvcr.resources.card_perk_pack
import com.pocketvcr.resources.card_perk_quality
import com.pocketvcr.resources.card_perk_shelf
import com.pocketvcr.resources.card_perk_text
import com.pocketvcr.resources.card_perk_watermark
import com.pocketvcr.resources.card_perks_title
import com.pocketvcr.resources.card_tagline_guest
import com.pocketvcr.resources.card_tagline_member
import com.pocketvcr.resources.card_title
import com.pocketvcr.resources.store_card_on_hold
import com.pocketvcr.resources.store_member
import com.pocketvcr.ui.copy.memberSinceText
import com.pocketvcr.ui.membership.MembershipCard
import com.pocketvcr.ui.print.BandedCard
import com.pocketvcr.ui.store.StandingTag
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

private const val MemberTagTilt = 4f
private const val CardTilt = -3f
private const val LaunchStickerTilt = 15f
private const val OnHoldTagTilt = 9f

private val Perks =
  listOf(
    Res.string.card_perk_shelf,
    Res.string.card_perk_quality,
    Res.string.card_perk_watermark,
    Res.string.card_perk_text,
    Res.string.card_perk_icons,
    Res.string.card_perk_pack,
  )

@Composable
internal fun CardScreen(
  navigator: AppNavigator,
  model: CardModel = metroViewModel(),
) {
  val state by model.collectAsState()
  HandleEvents(model) { event ->
    when (event) {
      CardModel.Event.Bought -> navigator.toJoined(StoreItem.Card)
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

  CardScreen(
    standing = state.standing,
    offer = state.offer,
    purchase = state.sale.purchase,
    checkingHold = state.sale.checkingHold,
    sample = state.sample,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun CardScreen(
  standing: Standing,
  offer: ItemOffer,
  purchase: PurchaseState,
  checkingHold: Boolean,
  sample: PackSample,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  SalePage(
    offer = offer,
    copy = SaleCopy.Card,
    purchase = purchase,
    checkingHold = checkingHold,
    dispatcher = dispatcher,
    modifier = modifier,
    headerEnd = {
      if (standing.isMember) Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      ScreenTitle(Res.string.card_title)
      Text(
        if (standing.isMember) Res.string.card_tagline_member else Res.string.card_tagline_guest,
        color = Theme.colors.contentMuted,
        style = Theme.typography.body,
      )
    }
    CardHero(
      standing = standing,
      offer = offer,
      modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
    )
    // The card's shadow hangs past its right edge.
    BandedCard(
      heading = stringResource(Res.string.card_perks_title),
      color = SleeveColor.Magenta,
      modifier = Modifier.padding(end = Theme.elevation.md),
    ) {
      Column(
        Modifier.padding(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
      ) {
        Perks.forEach { perk ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Check, tint = Theme.colors.secondary, size = Theme.sizes.iconSmall)
            Text(perk, style = Theme.typography.body)
          }
        }
      }
    }
    MembersShelfBlock(sample, Modifier.padding(end = Theme.elevation.md))
  }
}

@Composable
private fun CardHero(
  standing: Standing,
  offer: ItemOffer,
  modifier: Modifier = Modifier,
) {
  Box(modifier.width(Theme.sizes.cardHero).rotate(CardTilt)) {
    MembershipCard(
      since = standing.memberSince.takeIf { standing.isMember }?.memberSinceText(),
      shadow = Theme.colors.primary,
    )
    when (offer) {
      is ItemOffer.Buy, ItemOffer.Buying -> {
        Sticker(
          text = stringResource(Res.string.card_launch_price),
          color = Theme.colors.surface,
          modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.sm, y = -Theme.spacing.lg),
          tiltDegrees = LaunchStickerTilt,
          size = StickerSize.Small,
        )
      }
      ItemOffer.OnHold -> {
        StandingTag(
          text = stringResource(Res.string.store_card_on_hold),
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.xs, y = -Theme.spacing.sm)
              .rotate(OnHoldTagTilt),
        )
      }
      ItemOffer.Owned, ItemOffer.Loading, ItemOffer.Offline, ItemOffer.NotOnSale -> {}
    }
  }
}

private class PreviewCardScreen(
  val standing: Standing = Standing(),
  val prices: PricesState = PricesState.Loaded(previewPrice()),
  val purchase: PurchaseState = PurchaseState.Idle,
)

private class CardScreenProvider : PreviewParameterProvider<PreviewCardScreen> {
  override val values =
    sequenceOf(
      PreviewCardScreen(),
      PreviewCardScreen(prices = PricesState.Loading),
      PreviewCardScreen(prices = PricesState.Unavailable),
      PreviewCardScreen(prices = PricesState.Loaded(card = null)),
      PreviewCardScreen(purchase = PurchaseState.InProgress),
      PreviewCardScreen(standing = Standing(holds = setOf(StoreItem.Card))),
      PreviewCardScreen(standing = previewMember()),
    ) + PurchaseNotice.entries.map { PreviewCardScreen(purchase = PurchaseState.Notice(it)) }
}

@Composable
private fun CardScreenOf(card: PreviewCardScreen) {
  PreviewTheme(Ground.Till) {
    CardScreen(
      standing = card.standing,
      offer = offerOf(StoreItem.Card, card.standing, card.prices, card.purchase),
      purchase = card.purchase,
      checkingHold = false,
      sample = PackSample(),
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun CardScreenPreview(
  @PreviewParameter(CardScreenProvider::class) card: PreviewCardScreen,
) {
  CardScreenOf(card)
}

@LargeTextPreview
@Composable
private fun CardScreenLargeTextPreview() {
  CardScreenOf(PreviewCardScreen())
}
