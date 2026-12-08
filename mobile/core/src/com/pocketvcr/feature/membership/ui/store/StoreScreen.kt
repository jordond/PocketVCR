package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.offersTheStore
import com.pocketvcr.core.model.store.sold
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.foundation.pressablePrint
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.components.MembersShelf
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.previewMember
import com.pocketvcr.feature.membership.ui.previewOwner
import com.pocketvcr.feature.membership.ui.previewPrices
import com.pocketvcr.feature.membership.ui.previewSomePacks
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.restore_done
import com.pocketvcr.resources.store_blurb
import com.pocketvcr.resources.store_card_line
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_counter
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_restore
import com.pocketvcr.resources.store_sticker
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_title
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.copy.memberSinceText
import com.pocketvcr.ui.membership.MembershipCard
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.print.BandedCard
import com.pocketvcr.ui.store.HangingCords
import com.pocketvcr.ui.store.RestoreNoticeDialog
import com.pocketvcr.ui.store.StoreAwning
import com.pocketvcr.ui.store.StoreCarpet
import com.pocketvcr.ui.store.StoreRow
import com.pocketvcr.ui.store.StoreSign
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val MemberTagTilt = 4f

@Composable
internal fun StoreScreen(
  navigator: AppNavigator,
  model: StoreModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }

  HandleEvents(model) { event ->
    when (event) {
      StoreModel.Event.Restored -> snackbars.show(SnackbarMessage(text = getString(Res.string.restore_done)))
    }
  }

  val dispatcher =
    rememberDispatcher<StoreAction> { action ->
      when (action) {
        StoreAction.Back -> navigator.back()
        StoreAction.RetryPrices -> model.loadPrices()
        StoreAction.OpenCard -> navigator.toCard()
        StoreAction.OpenOwnStore -> navigator.toOwnStore()
        is StoreAction.OpenCategory -> navigator.toCategory(action.kind)
        StoreAction.Restore -> model.restore()
        StoreAction.DismissRestoreNotice -> model.dismissRestoreNotice()
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    StoreScreen(
      standing = state.standing,
      prices = state.prices,
      stocked = state.stocked,
      restore = state.restore,
      membersShelf = state.membersShelf,
      dispatcher = dispatcher,
    )
  }
}

@Composable
internal fun StoreScreen(
  standing: Standing,
  prices: PricesState,
  stocked: Set<Pack>,
  restore: RestoreState,
  membersShelf: MembersTag?,
  dispatcher: Dispatcher<StoreAction>,
  modifier: Modifier = Modifier,
) {
  val offline = prices == PricesState.Unavailable
  GroundSurface(Ground.Till, modifier = modifier.fillMaxSize()) {
    // The carpet runs to both edges and under the bottom bar, so the scrolling column keeps clear of the
    // top bar only: what is above the carpet keeps clear of the sides itself, and the carpet keeps its
    // controls clear of the sides and the bottom.
    Column(
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .safePadding(WindowInsetsSides.Top),
    ) {
      Column(
        modifier =
          Modifier
            .safePadding(WindowInsetsSides.Horizontal)
            .padding(horizontal = Theme.spacing.screenSide)
            .padding(top = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        Row(
          Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BackButton(onClick = dispatcher.rememberRelay(StoreAction.Back))
          // The highlight is the colour of this ground, so the tag takes the surface.
          if (standing.isMember) {
            Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
          } else {
            DoorSign()
          }
        }
        // The sign's shadow and what follows hang past their right edge, so each column leaves them room.
        Column(
          Modifier.padding(end = Theme.elevation.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          StoreSign(stringResource(Res.string.store_title))
          StoreAwning()
        }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          Text(
            if (offline) Res.string.store_tagline_offline else Res.string.store_blurb,
            style = Theme.typography.body,
          )
          if (offline) {
            Button(
              text = Res.string.store_try_again,
              onClick = dispatcher.rememberRelay(StoreAction.RetryPrices),
              variant = ButtonVariant.Outline,
              size = ButtonSize.Small,
              elevation = Theme.elevation.sm,
            )
          }
        }
        Column(
          Modifier.padding(end = Theme.elevation.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
          if (stocked.offersTheStore()) {
            Column {
              HangingCords(chain = true)
              OwnTheStoreBanner(
                standing = standing,
                prices = prices,
                onClick = dispatcher.rememberRelay(StoreAction.OpenOwnStore),
              )
            }
          }
          val counterInteraction = remember { MutableInteractionSource() }
          BandedCard(
            heading = stringResource(Res.string.store_counter),
            color = SleeveColor.Teal,
            modifier =
              Modifier.pressablePrint(counterInteraction, dispatcher.rememberRelay(StoreAction.OpenCard)),
            icon = Icons.Card,
            press = rememberPressProgress(counterInteraction),
          ) {
            StoreRow(
              name = stringResource(Res.string.store_card_name),
              line = stringResource(Res.string.store_card_line),
              // The whole card is the button.
              onClick = null,
              // The row's shadow hangs past its right edge and under it.
              modifier =
                Modifier
                  .padding(Theme.spacing.sm)
                  .padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
              thumbnailWidth = Theme.sizes.cardRow,
              tag = { ItemTag(itemStanding(StoreItem.Card, standing, prices)) },
              // On the corner, so a narrow phone keeps room for the card's name.
              tagOnCorner = true,
            ) {
              MembershipCard(since = standing.memberSince.takeIf { standing.isMember }?.memberSinceText())
            }
            if (membersShelf != null) {
              Separator()
              MembersShelf(owned = membersShelf == MembersTag.Yours)
            }
          }
          PackKind.entries.forEach { kind ->
            val sold = stocked.sold(kind)
            StoreAisle(
              kind = kind,
              packs = sold,
              count = packCount(sold, standing).text(),
              onClick = { dispatcher(StoreAction.OpenCategory(kind)) },
            )
          }
        }
      }
      StoreCarpet(Modifier.padding(top = Theme.spacing.xl)) {
        Button(
          text = Res.string.store_restore,
          onClick = dispatcher.rememberRelay(StoreAction.Restore),
          variant = ButtonVariant.Outline,
          size = ButtonSize.Small,
          loading = restore.restoring,
          // Raised, so it is filled and the carpet's pattern does not show through its label.
          elevation = Theme.elevation.sm,
        )
        Sticker(
          text = stringResource(Res.string.store_sticker),
          modifier = Modifier.clearAndSetSemantics {},
          elevation = Theme.elevation.sm,
        )
      }
    }
  }
  RestoreNoticeDialog(
    notice = restore.notice,
    onClose = dispatcher.rememberRelay(StoreAction.DismissRestoreNotice),
    onRetry = dispatcher.rememberRelay(StoreAction.Restore),
  )
}

private class PreviewStoreScreen(
  val standing: Standing = Standing(),
  val prices: PricesState = PricesState.Loaded(previewPrices()),
  val restore: RestoreState = RestoreState(),
  val open: Boolean = true,
)

private class StoreScreenProvider : PreviewParameterProvider<PreviewStoreScreen> {
  override val values =
    sequenceOf(
      PreviewStoreScreen(),
      PreviewStoreScreen(prices = PricesState.Loading),
      PreviewStoreScreen(prices = PricesState.Unavailable),
      PreviewStoreScreen(prices = PricesState.Loaded(card = null)),
      PreviewStoreScreen(standing = Standing(holds = setOf(StoreItem.Card))),
      PreviewStoreScreen(standing = previewMember()),
      PreviewStoreScreen(standing = previewMember(previewSomePacks())),
      PreviewStoreScreen(standing = previewOwner()),
      PreviewStoreScreen(restore = RestoreState(restoring = true)),
      PreviewStoreScreen(restore = RestoreState(notice = RestoreNotice.NothingToRestore)),
      PreviewStoreScreen(restore = RestoreState(notice = RestoreNotice.Failed(BillingFailure.Network))),
      PreviewStoreScreen(standing = previewMember(), open = false),
    )
}

@Composable
private fun StoreScreenOf(store: PreviewStoreScreen) {
  PreviewTheme(Ground.Till) {
    StoreScreen(
      standing = store.standing,
      prices = store.prices,
      stocked = Pack.entries.toSet(),
      restore = store.restore,
      membersShelf = membersTag(store.open, store.standing),
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun StoreScreenPreview(
  @PreviewParameter(StoreScreenProvider::class) store: PreviewStoreScreen,
) {
  StoreScreenOf(store)
}

@Preview(name = "Phone small", widthDp = PreviewSizes.PhoneSmallWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun StoreScreenSmallPreview() {
  StoreScreenOf(PreviewStoreScreen())
}

@LargeTextPreview
@Composable
private fun StoreScreenLargeTextPreview() {
  StoreScreenOf(PreviewStoreScreen())
}
