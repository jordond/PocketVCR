package com.pocketvcr.feature.membership.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.ui.ItemStanding
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.SaleAction
import com.pocketvcr.feature.membership.ui.bundleCopy
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.feature.membership.ui.components.SaleFooter
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.offersTheStore
import com.pocketvcr.feature.membership.ui.packStanding
import com.pocketvcr.feature.membership.ui.rememberSaleDispatcher
import com.pocketvcr.feature.membership.ui.sold
import com.pocketvcr.feature.membership.ui.store.StoreModel
import com.pocketvcr.feature.membership.ui.tagline
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.category_own
import com.pocketvcr.resources.category_own_unpriced
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.line
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

/**
 * A category lists what the store knows of one kind, which is what the store's own model holds,
 * and sells the kind's bundle at its foot.
 */
@Composable
internal fun CategoryScreen(
  kind: PackKind,
  model: StoreModel = metroViewModel(),
  bundleModel: BundleModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val bundle by bundleModel.collectAsState()
  LaunchedEffect(bundleModel, kind) { bundleModel.open(kind) }
  val sale = rememberSaleDispatcher(bundleModel, bundle.offer)

  val dispatcher =
    rememberDispatcher<CategoryAction> { action ->
      when (action) {
        CategoryAction.Back -> sale(SaleAction.Back)
        CategoryAction.RetryPrices -> model.loadPrices()
        is CategoryAction.OpenPack -> navigator.toPack(action.pack)
        CategoryAction.OpenOwnStore -> navigator.toOwnStore()
      }
    }

  CategoryScreen(
    kind = kind,
    standing = state.standing,
    prices = state.prices,
    stocked = state.stocked,
    inUse = state.inUse,
    bundle = bundle.offer,
    purchase = bundle.purchase,
    checkingHold = bundle.checkingHold,
    dispatcher = dispatcher,
    sale = sale,
  )
}

/** One kind of pack (screens.md section 10f): the included one, then each that is sold, as rows. */
@Composable
internal fun CategoryScreen(
  kind: PackKind,
  standing: Standing,
  prices: Prices,
  stocked: Set<Pack>,
  inUse: Set<Pack>,
  bundle: Offer,
  purchase: Purchase,
  checkingHold: Boolean,
  dispatcher: Dispatcher<CategoryAction>,
  sale: Dispatcher<SaleAction>,
  modifier: Modifier = Modifier,
) {
  val offline = prices == Prices.Unavailable
  val ownTheStore = stocked.offersTheStore() && !standing.ownership.ownsTheStore
  // Offered while there is more than one pack to have and the customer lacks one of them.
  val sold = stocked.sold(kind)
  val bundled = bundle != Offer.Owned && sold.size >= Pack.FewestForBundle && !sold.all(standing::owns)
  val foot = bundled || ownTheStore
  Ground(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safePadding(WindowInsetsSides.Horizontal),
    ) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(
              rememberScrollState(),
              if (foot) WindowInsetsSides.Top else WindowInsetsSides.Vertical,
            ).padding(horizontal = Theme.spacing.screenSide)
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(CategoryAction.Back),
          enabled = bundle != Offer.Buying,
          elevation = Theme.elevation.sm,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          ScreenTitle(kind.label)
          Text(
            if (offline) Res.string.store_tagline_offline else kind.tagline,
            style = Theme.typography.body,
          )
          if (offline) {
            Button(
              text = Res.string.store_try_again,
              onClick = dispatcher.rememberRelay(CategoryAction.RetryPrices),
              variant = ButtonVariant.Outline,
              size = ButtonSize.Small,
              elevation = Theme.elevation.sm,
            )
          }
          ColourBar(Modifier.padding(top = Theme.spacing.xxs))
        }
        // The shadows of the rows hang past their right edge, so the column leaves them room.
        Column(
          Modifier.padding(end = Theme.elevation.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        ) {
          Pack.of(kind).filter { it in stocked }.forEach { pack ->
            StoreRow(
              name = stringResource(pack.title),
              line = stringResource(pack.line),
              onClick = { dispatcher(CategoryAction.OpenPack(pack)) },
              tag = { ItemTag(packStanding(pack, standing, prices, inUse)) },
            ) {
              PackThumb(pack, Modifier.fillMaxWidth())
            }
          }
        }
      }
      if (foot) {
        Column(
          Modifier.safePadding(WindowInsetsSides.Bottom).padding(bottom = Theme.spacing.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          if (bundled) {
            SaleFooter(
              offer = bundle,
              copy = kind.bundleCopy,
              checkingHold = checkingHold,
              onBuy = sale.rememberRelay(SaleAction.Buy),
              onCheckHold = sale.rememberRelay(SaleAction.CheckHold),
              onRetry = sale.rememberRelay(SaleAction.RetryPrice),
            )
          }
          if (ownTheStore) {
            OwnTheStoreFoot(
              price = (itemStanding(StoreItem.OwnTheStore, standing, prices) as? ItemStanding.Price)?.price,
              onClick = dispatcher.rememberRelay(CategoryAction.OpenOwnStore),
              // Beside the bundle it is the second way to buy, so it steps back.
              variant = if (bundled) ButtonVariant.Outline else ButtonVariant.Primary,
            )
          }
        }
      }
    }
  }
  PurchaseNoticeDialog(
    purchase = purchase,
    onClose = sale.rememberRelay(SaleAction.DismissNotice),
    onRetry = sale.rememberRelay(SaleAction.BuyAgain),
  )
}

@Composable
private fun OwnTheStoreFoot(
  price: DisplayPrice?,
  onClick: () -> Unit,
  variant: ButtonVariant,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = Theme.spacing.screenSide).padding(end = Theme.elevation.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Button(onClick = onClick, size = ButtonSize.Large, variant = variant, fullWidth = true) {
      Text(
        text =
          if (price == null) {
            stringResource(Res.string.category_own_unpriced)
          } else {
            stringResource(Res.string.category_own, price.formatted)
          },
        maxLines = 1,
      )
    }
  }
}

private class CategoryBoard(
  val kind: PackKind,
  val standing: Standing = Standing(),
  val prices: Prices = Prices.Loaded(PreviewPrices),
)

private val PreviewPrices =
  StorePrices(
    StoreItem.all.associateWith {
      DisplayPrice(
        if (it ==
          StoreItem.OwnTheStore
        ) {
          "USD 14.99"
        } else {
          "USD 1.99"
        },
      )
    },
  )

/** The four boards, then one with a pack owned and one on hold, the store owned, and the store silent. */
private class CategoryBoardProvider : PreviewParameterProvider<CategoryBoard> {
  override val values =
    PackKind.entries.asSequence().map { CategoryBoard(it) } +
      sequenceOf(
        CategoryBoard(
          PackKind.Decks,
          Standing(
            ownership = Ownership(packs = setOf(Pack.Combo)),
            holds = setOf(StoreItem.OfPack(Pack.Camcorder)),
          ),
        ),
        CategoryBoard(PackKind.Decks, Standing(ownership = Ownership(ownsTheStore = true))),
        CategoryBoard(PackKind.Decks, prices = Prices.Loading),
        CategoryBoard(PackKind.Decks, prices = Prices.Unavailable),
      )
}

@Preview
@Composable
private fun CategoryScreenPreview(
  @PreviewParameter(CategoryBoardProvider::class) board: CategoryBoard,
) {
  Theme {
    CategoryScreen(
      kind = board.kind,
      standing = board.standing,
      prices = board.prices,
      stocked = Pack.entries.toSet(),
      inUse = setOf(Pack.Rental),
      bundle = offerOf(StoreItem.Bundle(board.kind), board.standing, board.prices, Purchase.Idle),
      purchase = Purchase.Idle,
      checkingHold = false,
      dispatcher = {},
      sale = {},
    )
  }
}
