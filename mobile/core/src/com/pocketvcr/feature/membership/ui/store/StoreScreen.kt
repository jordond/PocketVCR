package com.pocketvcr.feature.membership.ui.store

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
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
import com.pocketvcr.core.domain.store.offersTheStore
import com.pocketvcr.core.domain.store.sold
import com.pocketvcr.feature.membership.ui.Prices
import com.pocketvcr.feature.membership.ui.components.ItemTag
import com.pocketvcr.feature.membership.ui.itemStanding
import com.pocketvcr.feature.membership.ui.packCount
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
import com.pocketvcr.resources.store_counter
import com.pocketvcr.resources.store_member
import com.pocketvcr.resources.store_open
import com.pocketvcr.resources.store_own_guest
import com.pocketvcr.resources.store_own_member
import com.pocketvcr.resources.store_own_owner
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.resources.store_packs_formats
import com.pocketvcr.resources.store_packs_sleeves
import com.pocketvcr.resources.store_packs_sounds
import com.pocketvcr.resources.store_restore
import com.pocketvcr.resources.store_sticker
import com.pocketvcr.resources.store_tagline
import com.pocketvcr.resources.store_tagline_offline
import com.pocketvcr.resources.store_title
import com.pocketvcr.resources.store_try_again
import com.pocketvcr.ui.components.Awning
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.HangingCords
import com.pocketvcr.ui.components.HangingSign
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.PackBox
import com.pocketvcr.ui.components.PackBoxAspect
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.RestoreNoticeDialog
import com.pocketvcr.ui.components.ShelfBay
import com.pocketvcr.ui.components.ShopCarpet
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.components.StoreSign
import com.pocketvcr.ui.components.artColor
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.FittedText
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.Surface
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.SleeveColor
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
private const val DoorSignTilt = 4f

/** The nail the door sign hangs from, in widths of its cord. */
private const val NailSize = 1.5f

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

/**
 * The store's floor (screens.md section 10b), drawn as a rental shop: the sign and awning
 * over the door, Own the Store hung from chains, the card at the counter, an aisle of boxes for
 * each kind of pack and the carpet, which holds "Restore purchases".
 */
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
    // The carpet runs to both edges of the screen and under the bottom bar, so the scrolling column
    // keeps clear of the top bar only: what is above the carpet keeps clear of the sides itself, and
    // the carpet keeps its controls clear of the sides and the bottom.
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
          IconButton(
            icon = Icons.Back,
            contentDescription = stringResource(Res.string.action_back),
            onClick = dispatcher.rememberRelay(StoreAction.Back),
            elevation = Theme.elevation.sm,
          )
          // The highlight is the colour of this ground, so the tag takes the surface.
          if (standing.isMember) {
            Tag(Res.string.store_member, color = Theme.colors.surface, tiltDegrees = MemberTagTilt)
          } else {
            DoorSign()
          }
        }
        // The shadows of the sign and of what follows hang past their right edge, so each column leaves them room.
        Column(
          Modifier.padding(end = Theme.elevation.md),
          verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
          StoreSign(stringResource(Res.string.store_title))
          Awning()
        }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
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
          BandedCard(
            heading = stringResource(Res.string.store_counter),
            color = SleeveColor.Teal,
            icon = Icons.Card,
          ) {
            StoreRow(
              name = stringResource(Res.string.store_card_name),
              line = stringResource(Res.string.store_card_line),
              onClick = dispatcher.rememberRelay(StoreAction.OpenCard),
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
          }
          PackKind.entries.forEach { kind ->
            val sold = stocked.sold(kind)
            Aisle(
              kind = kind,
              packs = sold,
              count = packCount(sold, standing).text(),
              onClick = { dispatcher(StoreAction.OpenCategory(kind)) },
            )
          }
        }
      }
      ShopCarpet(Modifier.padding(top = Theme.spacing.xl)) {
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

/**
 * One kind of pack as an aisle: its hanging sign, with its name and [count], over one shelf
 * of its [packs]' boxes, as many as fit and the next cut off at the shelf's edge. The whole aisle
 * is one button to the kind's category, announced as its name and count; the boxes say nothing.
 * With nothing sold yet the shelf is empty.
 */
@Composable
private fun Aisle(
  kind: PackKind,
  packs: List<Pack>,
  count: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val press = rememberPressProgress(interactionSource)
  // The bay's outline lies over its content, so what stands in it starts past the outline.
  val side = Theme.spacing.sm + Theme.borders.regular
  Column(
    modifier.clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    HangingSign(name = stringResource(kind.label), count = count, color = kind.artColor, press = press)
    ShelfBay(Modifier.fillMaxWidth(), press = press) {
      Row(
        Modifier
          .clearAndSetSemantics {}
          // The row is as wide as its boxes however many there are, and the bay cuts it off.
          .wrapContentWidth(Alignment.Start, unbounded = true)
          .padding(start = side, top = side),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      ) {
        packs.forEach { PackBox(it, Modifier.width(Theme.sizes.packBoxFloor)) }
        // An empty shelf is as tall as one with boxes on it.
        if (packs.isEmpty()) Spacer(Modifier.width(Theme.sizes.packBoxFloor).aspectRatio(PackBoxAspect))
      }
    }
  }
}

/** The sign on the shop's door, hung from a nail by two cords, for a customer who is not a member. It is decoration. */
@Composable
private fun DoorSign(modifier: Modifier = Modifier) {
  val color = Theme.colors.outline
  val cord = Theme.borders.thin
  Column(
    modifier.rotate(DoorSignTilt).clearAndSetSemantics {},
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Canvas(Modifier.size(Theme.sizes.doorSignHook)) {
      val line = cord.toPx()
      val nail = Offset(size.width / 2f, line * NailSize)
      drawLine(color, nail, Offset(line, size.height), strokeWidth = line)
      drawLine(color, nail, Offset(size.width - line, size.height), strokeWidth = line)
      drawCircle(color, line * NailSize, nail)
    }
    Tag(Res.string.store_open, color = Theme.colors.surface, contentColor = Theme.colors.primaryText)
  }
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
        // Fitted, so a narrow phone at a large text size keeps each word whole.
        FittedText(
          text = stringResource(Res.string.store_own_title),
          style = Theme.typography.title,
          textAlign = TextAlign.Start,
        )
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
  StoreBoardPreview(board)
}

/** A narrow phone: the shelves hold fewer boxes, and nothing but the last box of a shelf is cut. */
@Preview(widthDp = 320)
@Composable
private fun StoreScreenNarrowPreview() {
  StoreBoardPreview(StoreBoard())
}

/** The largest text: the signs, the bands and the tags grow or fit, and no text is cut. */
@Preview(fontScale = 2f)
@Composable
private fun StoreScreenLargeTextPreview() {
  StoreBoardPreview(StoreBoard())
}

@Composable
private fun StoreBoardPreview(board: StoreBoard) {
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
