package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.domain.membership.RestoreState
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.offersTheStore
import com.pocketvcr.feature.membership.ui.packCount
import com.pocketvcr.feature.membership.ui.sold
import com.pocketvcr.feature.membership.ui.text
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.restore_done
import com.pocketvcr.resources.store_card_line
import com.pocketvcr.resources.store_card_loading
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_card_not_sold
import com.pocketvcr.resources.store_card_on_hold
import com.pocketvcr.resources.store_card_yours
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_own_guest
import com.pocketvcr.resources.store_own_member
import com.pocketvcr.resources.store_own_owner
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.resources.store_packs
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.resources.store_packs_formats
import com.pocketvcr.resources.store_packs_sleeves
import com.pocketvcr.resources.store_packs_sounds
import com.pocketvcr.resources.store_restore
import com.pocketvcr.resources.store_tagline
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_title
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.components.CategoryTile
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.PackArt
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.RestoreNoticeDialog
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.components.artColor
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.ShadowCast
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
private const val TilesPerRow = 2

@Composable
internal fun StoreScreen(model: StoreModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val restored = stringResource(Res.string.restore_done)

  HandleEvents(model) { event ->
    when (event) {
      StoreModel.Event.Restored -> snackbars.show(SnackbarMessage(text = restored))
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
      dispatcher = dispatcher,
    )
  }
}

@Composable
internal fun StoreScreen(
  standing: Standing,
  prices: Prices,
  stocked: Set<Pack>,
  restore: RestoreState,
  dispatcher: Dispatcher<StoreAction>,
  modifier: Modifier = Modifier,
) {
  val offline = prices == Prices.Unavailable
  Ground(Ground.Till, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .scrollUnderBars(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(StoreAction.Back),
          elevation = Theme.elevation.sm,
        )
        // The highlight is the colour of this ground, so the tag takes the surface.
        if (standing.isMember) {
          Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        ScreenTitle(Res.string.store_title)
        Text(
          if (offline) Res.string.store_tagline_offline else Res.string.store_tagline,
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
        ColourBar(Modifier.padding(top = Theme.spacing.xxs))
      }
      // The shadows of the rows below hang past their right edge, so the column leaves them room.
      Column(
        Modifier.padding(end = Theme.elevation.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      ) {
        if (stocked.offersTheStore()) {
          OwnTheStoreBanner(
            standing = standing,
            prices = prices,
            onClick = dispatcher.rememberRelay(StoreAction.OpenOwnStore),
          )
        }
        StoreRow(
          name = stringResource(Res.string.store_card_name),
          line = stringResource(Res.string.store_card_line),
          onClick = dispatcher.rememberRelay(StoreAction.OpenCard),
          thumbnailWidth = Theme.sizes.cardRow,
          tag = { ItemTag(itemStanding(StoreItem.Card, standing, prices)) },
        ) {
          MembershipCard(since = standing.memberSince.takeIf { standing.isMember }?.memberSinceText())
        }
        Text(
          Res.string.store_packs,
          modifier = Modifier.padding(top = Theme.spacing.xs),
          style = Theme.typography.cardTitle,
        )
        PackKind.entries.chunked(TilesPerRow).forEach { row ->
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
            row.forEach { kind ->
              CategoryTile(
                name = stringResource(kind.label),
                count = packCount(stocked.sold(kind), standing).text(),
                artColor = kind.artColor,
                onClick = { dispatcher(StoreAction.OpenCategory(kind)) },
                modifier = Modifier.weight(1f),
              ) {
                PackArt(kind)
              }
            }
          }
        }
      }
      Button(
        text = Res.string.store_restore,
        onClick = dispatcher.rememberRelay(StoreAction.Restore),
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Theme.spacing.xs),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Small,
        loading = restore.restoring,
        elevation = Theme.elevation.sm,
      )
    }
  }
  RestoreNoticeDialog(
    notice = restore.notice,
    onClose = dispatcher.rememberRelay(StoreAction.DismissRestoreNotice),
    onRetry = dispatcher.rememberRelay(StoreAction.Restore),
  )
}

@Composable
private fun OwnTheStoreBanner(
  standing: Standing,
  prices: Prices,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  val shape = Theme.shapes.sm
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .pressIntoShadow(
          progress = press,
          elevation = Theme.elevation.md,
          shape = shape,
          shadowColor = Theme.colors.shadow,
          cast = ShadowCast.Diagonal,
        ).clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    shape = shape,
    color = Theme.colors.primary,
  ) {
    Row(
      Modifier.padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.lg),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
        Text(Res.string.store_own_title, style = Theme.typography.title)
        Text(
          when {
            standing.ownership.ownsTheStore -> Res.string.store_own_owner
            standing.isMember -> Res.string.store_own_member
            else -> Res.string.store_own_guest
          },
          style = Theme.typography.caption,
        )
      }
      ItemTag(itemStanding(StoreItem.OwnTheStore, standing, prices))
    }
  }
}

private val PreviewPrices =
  StorePrices(
    StoreItem.all.associateWith {
      DisplayPrice(
        when (it) {
          StoreItem.Card -> "USD 4.99"
          StoreItem.OwnTheStore -> "USD 14.99"
          is StoreItem.Bundle -> "USD 4.99"
          is StoreItem.OfPack -> "USD 1.99"
        },
      )
    },
  )

private class StoreBoard(
  val standing: Standing = Standing(),
  val prices: Prices = Prices.Loaded(PreviewPrices),
  val restore: RestoreState = RestoreState(),
)

/** One value per board of the store: guest, loading, offline, not on sale, on hold, member, a pack owned, the store owned, and the two restore notices. */
private class StoreBoardProvider : PreviewParameterProvider<StoreBoard> {
  override val values =
    sequenceOf(
      StoreBoard(),
      StoreBoard(prices = Prices.Loading),
      StoreBoard(prices = Prices.Unavailable),
      StoreBoard(prices = Prices.Loaded(card = null)),
      StoreBoard(standing = Standing(holds = setOf(StoreItem.Card))),
      StoreBoard(standing = Standing(hasCard = true, memberSince = LocalDate(2026, 11, 14))),
      StoreBoard(
        standing =
          Standing(
            hasCard = true,
            memberSince = LocalDate(2026, 11, 14),
            ownership = Ownership(packs = setOf(Pack.Combo)),
          ),
      ),
      StoreBoard(
        standing = Standing(memberSince = LocalDate(2026, 11, 14), ownership = Ownership(ownsTheStore = true)),
      ),
      StoreBoard(restore = RestoreState(restoring = true)),
      StoreBoard(restore = RestoreState(notice = RestoreNotice.NothingToRestore)),
      StoreBoard(restore = RestoreState(notice = RestoreNotice.Failed(BillingFailure.Network))),
    )
}

@Preview
@Composable
private fun StoreScreenPreview(
  @PreviewParameter(StoreBoardProvider::class) board: StoreBoard,
) {
  Theme {
    StoreScreen(
      standing = board.standing,
      prices = board.prices,
      stocked = Pack.entries.toSet(),
      restore = board.restore,
      dispatcher = {},
    )
  }
}
