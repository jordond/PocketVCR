package com.pocketvcr.feature.membership.ui.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.caption
import com.pocketvcr.feature.membership.ui.components.BuyButton
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.card_caption_buying
import com.pocketvcr.resources.card_caption_guest
import com.pocketvcr.resources.card_caption_loading
import com.pocketvcr.resources.card_caption_not_on_sale
import com.pocketvcr.resources.card_caption_offline
import com.pocketvcr.resources.card_caption_pending
import com.pocketvcr.resources.card_check_hold
import com.pocketvcr.resources.card_launch_price
import com.pocketvcr.resources.card_perk_icons
import com.pocketvcr.resources.card_perk_quality
import com.pocketvcr.resources.card_perk_shapes
import com.pocketvcr.resources.card_perk_shelf
import com.pocketvcr.resources.card_perk_watermark
import com.pocketvcr.resources.card_tagline_member
import com.pocketvcr.resources.card_title
import com.pocketvcr.resources.store_card_on_hold
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_tagline
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.StickerSize
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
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
    Res.string.card_perk_shapes,
    Res.string.card_perk_icons,
  )

@Composable
internal fun CardScreen(model: CardModel = metroViewModel()) {
  val state by model.collectAsState()
  CardScreen(
    standing = state.standing,
    offer = state.offer,
    purchase = state.purchase,
    checkingHold = state.checkingHold,
    dispatcher = rememberSaleDispatcher(model, state.offer),
  )
}

@Composable
internal fun CardScreen(
  standing: Standing,
  offer: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  SalePage(
    offer = offer,
    copy = SaleCopy.Card,
    caption = offer.caption(SaleCopy.Card, buy = Res.string.card_caption_guest)?.let { stringResource(it) },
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
        if (standing.isMember) Res.string.card_tagline_member else Res.string.store_tagline,
        color = Theme.colors.contentMuted,
        style = Theme.typography.body,
      )
    }
    CardHero(
      standing = standing,
      offer = offer,
      modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Theme.spacing.md),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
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
}

/** The card, tilted, with the sticker or the tag that says how it stands. */
@Composable
private fun CardHero(
  standing: Standing,
  offer: Offer,
  modifier: Modifier = Modifier,
) {
  Box(modifier.width(Theme.sizes.cardHero).rotate(CardTilt)) {
    MembershipCard(
      since = standing.memberSince.takeIf { standing.isMember }?.memberSinceText(),
      shadow = Theme.colors.primary,
    )
    when (offer) {
      is Offer.Buy, Offer.Buying -> {
        Sticker(
          text = stringResource(Res.string.card_launch_price),
          color = Theme.colors.surface,
          modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.sm, y = -Theme.spacing.lg),
          tiltDegrees = LaunchStickerTilt,
          size = StickerSize.Small,
        )
      }
      Offer.OnHold -> {
        StandingTag(
          text = stringResource(Res.string.store_card_on_hold),
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.xs, y = -Theme.spacing.sm)
              .rotate(OnHoldTagTilt),
        )
      }
      Offer.Owned, Offer.Loading, Offer.Offline, Offer.NotOnSale -> {
        Unit
      }
    }
  }
}

private class CardBoard(
  val standing: Standing = Standing(),
  val prices: Prices = Prices.Loaded(DisplayPrice("USD 4.99")),
  val purchase: Purchase = Purchase.Idle,
)

/** One value per board of the card's page, and one per notice of a purchase. */
private class CardBoardProvider : PreviewParameterProvider<CardBoard> {
  override val values =
    sequenceOf(
      CardBoard(),
      CardBoard(prices = Prices.Loading),
      CardBoard(prices = Prices.Unavailable),
      CardBoard(prices = Prices.Loaded(card = null)),
      CardBoard(purchase = Purchase.InProgress),
      CardBoard(standing = Standing(holds = setOf(StoreItem.Card))),
      CardBoard(standing = Standing(hasCard = true, memberSince = LocalDate(2026, 11, 14))),
    ) + PurchaseNotice.entries.map { CardBoard(purchase = Purchase.Notice(it)) }
}

@Preview
@Composable
private fun CardScreenPreview(
  @PreviewParameter(CardBoardProvider::class) board: CardBoard,
) {
  Theme {
    CardScreen(
      standing = board.standing,
      offer = offerOf(StoreItem.Card, board.standing, board.prices, board.purchase),
      purchase = board.purchase,
      checkingHold = false,
      dispatcher = {},
    )
  }
}
