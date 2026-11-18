package com.pocketvcr.feature.membership.ui.own

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.SaleCopy
import com.pocketvcr.feature.membership.ui.caption
import com.pocketvcr.feature.membership.ui.components.SalePage
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.feature.membership.ui.sold
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.own_body_fresh
import com.pocketvcr.resources.own_body_owned
import com.pocketvcr.resources.own_body_some
import com.pocketvcr.resources.own_caption
import com.pocketvcr.resources.own_caption_some
import com.pocketvcr.resources.own_line_card
import com.pocketvcr.resources.own_line_decks
import com.pocketvcr.resources.own_line_formats
import com.pocketvcr.resources.own_line_later
import com.pocketvcr.resources.own_line_sleeves_sounds
import com.pocketvcr.resources.own_sticker
import com.pocketvcr.resources.pack_included
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MemberTagTilt = 4f
private const val CardTilt = -3f
private const val StickerTilt = 12f
private const val CardShare = 0.8f

@Composable
internal fun OwnStoreScreen(model: OwnStoreModel = metroViewModel()) {
  val state by model.collectAsState()
  OwnStoreScreen(
    standing = state.standing,
    stocked = model.stocked,
    offer = state.offer,
    purchase = state.purchase,
    checkingHold = state.checkingHold,
    dispatcher = rememberSaleDispatcher(model, state.offer),
  )
}

/** Own the Store's page: what it holds, what the customer already has of it, and one price. */
@Composable
internal fun OwnStoreScreen(
  standing: Standing,
  stocked: Set<Pack>,
  offer: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  val sold = stocked.sold(*PackKind.entries.toTypedArray())
  val hasSome = standing.isMember || sold.any(standing::owns)
  SalePage(
    offer = offer,
    copy = SaleCopy.OwnTheStore,
    caption =
      offer
        .caption(SaleCopy.OwnTheStore, buy = if (hasSome) Res.string.own_caption_some else Res.string.own_caption)
        ?.let { stringResource(it) },
    purchase = purchase,
    checkingHold = checkingHold,
    dispatcher = dispatcher,
    modifier = modifier,
    headerEnd = {
      if (standing.isMember) Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      ScreenTitle(Res.string.store_own_title)
      Text(
        text =
          when {
            standing.ownership.ownsTheStore -> stringResource(Res.string.own_body_owned)
            hasSome -> stringResource(Res.string.own_body_some)
            else -> stringResource(Res.string.own_body_fresh, sold.size)
          },
        color = Theme.colors.contentMuted,
        style = Theme.typography.body,
      )
    }
    Box(
      Modifier
        .align(Alignment.CenterHorizontally)
        .padding(vertical = Theme.spacing.md)
        .width(Theme.sizes.cardHero * CardShare)
        .rotate(CardTilt),
    ) {
      MembershipCard(
        since = standing.memberSince.takeIf { standing.isMember }?.memberSinceText(),
        shadow = Theme.colors.primary,
      )
      Sticker(
        text = stringResource(Res.string.own_sticker),
        color = Theme.colors.surface,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.lg, y = -Theme.spacing.lg),
        tiltDegrees = StickerTilt,
      )
    }
    Surface(Modifier.fillMaxWidth().padding(end = Theme.elevation.sm), elevation = Theme.elevation.sm) {
      Column {
        val yours = stringResource(Res.string.store_card_yours)
        val included = stringResource(Res.string.pack_included)
        StoreLine(Res.string.own_line_card, if (standing.isMember) yours else included)
        Separator()
        StoreLine(Res.string.own_line_decks, packCount(stocked.sold(PackKind.Decks), standing).text())
        Separator()
        StoreLine(Res.string.own_line_formats, packCount(stocked.sold(PackKind.Formats), standing).text())
        Separator()
        StoreLine(
          Res.string.own_line_sleeves_sounds,
          packCount(stocked.sold(PackKind.Sleeves, PackKind.Sounds), standing).text(),
        )
        Separator()
        StoreLine(Res.string.own_line_later, included)
      }
    }
  }
}

@Composable
private fun StoreLine(
  name: StringResource,
  note: String,
) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Check, tint = Theme.colors.secondary, size = Theme.sizes.iconSmall)
    Text(name, modifier = Modifier.weight(1f), style = Theme.typography.body)
    Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

private class OwnStoreBoard(
  val standing: Standing = Standing(),
  val offer: Offer = Offer.Buy(DisplayPrice("USD 14.99")),
)

/** The two boards, fresh and with some of it owned, and the page once the store is owned. */
private class OwnStoreBoardProvider : PreviewParameterProvider<OwnStoreBoard> {
  override val values =
    sequenceOf(
      OwnStoreBoard(),
      OwnStoreBoard(
        Standing(
          hasCard = true,
          memberSince = LocalDate(2026, 11, 14),
          ownership = Ownership(packs = setOf(Pack.Combo)),
        ),
      ),
      OwnStoreBoard(
        Standing(memberSince = LocalDate(2026, 11, 14), ownership = Ownership(ownsTheStore = true)),
        Offer.Owned,
      ),
      OwnStoreBoard(Standing(holds = setOf(StoreItem.OwnTheStore)), Offer.OnHold),
    )
}

@Preview
@Composable
private fun OwnStoreScreenPreview(
  @PreviewParameter(OwnStoreBoardProvider::class) board: OwnStoreBoard,
) {
  Theme {
    OwnStoreScreen(
      standing = board.standing,
      stocked = Pack.entries.toSet(),
      offer = board.offer,
      purchase = Purchase.Idle,
      checkingHold = false,
      dispatcher = {},
    )
  }
}
