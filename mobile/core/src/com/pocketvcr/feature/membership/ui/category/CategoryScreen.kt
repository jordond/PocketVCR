package com.pocketvcr.feature.membership.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.offersBundle
import com.pocketvcr.core.model.store.offersTheStore
import com.pocketvcr.core.model.store.sold
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.LippedFootStrip
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.BuyingBackHandler
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.ItemStanding
import com.pocketvcr.feature.membership.ui.bundleCopy
import com.pocketvcr.feature.membership.ui.components.PurchaseNoticeDialog
import com.pocketvcr.feature.membership.ui.components.SaleFooter
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.offerOf
import com.pocketvcr.feature.membership.ui.previewOwner
import com.pocketvcr.feature.membership.ui.previewPrices
import com.pocketvcr.feature.membership.ui.previewSomePacks
import com.pocketvcr.feature.membership.ui.store.StoreModel
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.category_own
import com.pocketvcr.resources.category_own_unpriced
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.copy.tagline
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.store.HangingSign
import com.pocketvcr.ui.store.artColor
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CategoryScreen(
  kind: PackKind,
  navigator: AppNavigator,
  model: StoreModel = metroViewModel(),
  bundleModel: BundleModel = assistedMetroViewModel<BundleModel, BundleModel.Factory> { create(kind) },
) {
  val state by model.collectAsState()
  val bundle by bundleModel.collectAsState()

  HandleEvents(bundleModel) { event ->
    when (event) {
      is BundleModel.Event.Bought -> navigator.toJoined(event.bundle)
    }
  }
  BuyingBackHandler(bundle.offer)
  val buying = bundle.offer == ItemOffer.Buying
  val dispatcher =
    rememberDispatcher<CategoryAction> { action ->
      when (action) {
        CategoryAction.Back -> if (!buying) navigator.back()
        CategoryAction.RetryPrices -> model.loadPrices()
        is CategoryAction.OpenPack -> navigator.toPack(action.pack)
        CategoryAction.OpenOwnStore -> navigator.toOwnStore()
        CategoryAction.BuyBundle -> bundleModel.buy()
        CategoryAction.CheckBundleHold -> bundleModel.checkHold()
        CategoryAction.RetryBundlePrice -> bundleModel.loadPrices()
        CategoryAction.DismissNotice -> bundleModel.dismissNotice()
        CategoryAction.BuyAgain -> bundleModel.buyAgain()
      }
    }

  CategoryScreen(
    kind = kind,
    standing = state.standing,
    prices = state.prices,
    stocked = state.stocked,
    inUse = state.inUse,
    bundle = bundle.offer,
    purchase = bundle.sale.purchase,
    checkingHold = bundle.sale.checkingHold,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun CategoryScreen(
  kind: PackKind,
  standing: Standing,
  prices: PricesState,
  stocked: Set<Pack>,
  inUse: Set<Pack>,
  bundle: ItemOffer,
  purchase: PurchaseState,
  checkingHold: Boolean,
  dispatcher: Dispatcher<CategoryAction>,
  modifier: Modifier = Modifier,
) {
  val offline = prices == PricesState.Unavailable
  val ownTheStore = stocked.offersTheStore() && !standing.ownership.ownsTheStore
  val bundled = bundle != ItemOffer.Owned && stocked.offersBundle(kind, standing.ownership)
  val foot = bundled || ownTheStore
  GroundSurface(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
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
        BackButton(onClick = dispatcher.rememberRelay(CategoryAction.Back), enabled = bundle != ItemOffer.Buying)
        // The sign's and the shelves' shadows hang past their right edge, so each leaves them room.
        HangingSign(
          name = stringResource(kind.label),
          count = null,
          color = kind.artColor,
          modifier = Modifier.padding(end = Theme.elevation.md),
          title = true,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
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
        }
        CategoryShelves(
          kind = kind,
          // The pack that comes with the app is not for sale, so the store does not list it.
          packs = stocked.sold(kind),
          standing = standing,
          prices = prices,
          inUse = inUse,
          bundle = bundle.takeIf { bundled },
          onOpen = { dispatcher(CategoryAction.OpenPack(it)) },
          onBuyBundle = dispatcher.rememberRelay(CategoryAction.BuyBundle),
          modifier = Modifier.padding(end = Theme.elevation.md),
        )
      }
      if (foot) {
        LippedFootStrip {
          Column(
            Modifier.safePadding(WindowInsetsSides.Horizontal).padding(vertical = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          ) {
            if (bundled) {
              SaleFooter(
                offer = bundle,
                copy = kind.bundleCopy,
                checkingHold = checkingHold,
                onBuy = dispatcher.rememberRelay(CategoryAction.BuyBundle),
                onCheckHold = dispatcher.rememberRelay(CategoryAction.CheckBundleHold),
                onRetry = dispatcher.rememberRelay(CategoryAction.RetryBundlePrice),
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
  }
  PurchaseNoticeDialog(
    purchase = purchase,
    onClose = dispatcher.rememberRelay(CategoryAction.DismissNotice),
    onRetry = dispatcher.rememberRelay(CategoryAction.BuyAgain),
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
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth(), size = ButtonSize.Large, variant = variant) {
      // The label carries the price, so on a narrow phone it shrinks to stay whole on its one line.
      FittedText(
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

private class PreviewCategoryScreen(
  val kind: PackKind,
  val standing: Standing = Standing(),
  val prices: PricesState = PricesState.Loaded(previewPrices()),
)

private class CategoryScreenProvider : PreviewParameterProvider<PreviewCategoryScreen> {
  override val values =
    PackKind.entries.asSequence().map { PreviewCategoryScreen(it) } +
      sequenceOf(
        PreviewCategoryScreen(
          PackKind.Decks,
          Standing(ownership = previewSomePacks(), holds = setOf(StoreItem.OfPack(Pack.Camcorder))),
        ),
        PreviewCategoryScreen(PackKind.Decks, previewOwner()),
        PreviewCategoryScreen(PackKind.Decks, prices = PricesState.Loading),
        PreviewCategoryScreen(PackKind.Decks, prices = PricesState.Unavailable),
      )
}

@Composable
private fun CategoryScreenOf(category: PreviewCategoryScreen) {
  PreviewTheme(Ground.Till) {
    CategoryScreen(
      kind = category.kind,
      standing = category.standing,
      prices = category.prices,
      stocked = Pack.entries.toSet(),
      inUse = setOf(Pack.Rental),
      bundle = offerOf(StoreItem.Bundle(category.kind), category.standing, category.prices, PurchaseState.Idle),
      purchase = PurchaseState.Idle,
      checkingHold = false,
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun CategoryScreenPreview(
  @PreviewParameter(CategoryScreenProvider::class) category: PreviewCategoryScreen,
) {
  CategoryScreenOf(category)
}

@Preview(name = "Phone small", widthDp = PreviewSizes.PhoneSmallWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun CategoryScreenSmallPreview() {
  CategoryScreenOf(PreviewCategoryScreen(PackKind.Decks))
}

@LargeTextPreview
@Composable
private fun CategoryScreenLargeTextPreview() {
  CategoryScreenOf(PreviewCategoryScreen(PackKind.Decks))
}
