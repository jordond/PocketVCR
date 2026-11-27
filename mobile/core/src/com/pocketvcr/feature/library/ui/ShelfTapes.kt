package com.pocketvcr.feature.library.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.domain.analytics.StoreDoor
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_store
import com.pocketvcr.resources.shelf_store_new
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.SleevePrint
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.FootStrip
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.bottomBarInset
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/**
 * What every view of the shelf lays out: the [tapes] in their [order], what each says, and
 * which is missing, has the sticker or is on its way to the shelf.
 */
@Immutable
internal data class ShelfTapes(
  val tapes: List<Tape>,
  val order: ShelfOrder,
  val summaries: Map<TapeId, TapeSummary>,
  val pictures: Map<TapeId, ImageBitmap>,
  val missing: Set<TapeId>,
  val sticker: TapeId?,
  val arrival: ShelfArrival?,
  val zone: TimeZone,
  /** Shown as the first item of the list, so it scrolls away with the tapes. */
  val flyer: Flyer? = null,
) {
  fun summaryOf(tape: Tape): TapeSummary = summaries[tape.id] ?: tape.summary()

  fun arrivalOf(tape: Tape): ShelfArrival? = arrival?.takeIf { it.tape == tape.id }
}

/** How far the tapes scroll past the bottom, so the last of them clears "Add a video" on its strip. */
@Composable
internal fun shelfFootRoom(): Dp = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl + bottomBarInset()

/** How far the "New" tag on the store button leans, like a sticker put on in a hurry. */
private const val StoreNewTilt = 8f

/**
 * "Add a video" under every view of the shelf, and the store's button beside it where the store
 * shows one. A fade to a colour looks muddy over white sleeves, so the buttons stand on a solid
 * foot strip. A button across a large window is a bar, so there it is as wide as its label, and
 * the pair sits in the end corner.
 */
@Composable
internal fun ShelfFoot(
  full: Boolean,
  storeButton: StoreButton?,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  val large = LocalWindowClass.current.large
  FootStrip(modifier) {
    val membersOnly = stringResource(Res.string.picture_members_only)
    Row(
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .then(if (large) Modifier else Modifier.fillMaxWidth())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        text = Res.string.shelf_add,
        onClick = dispatcher.rememberRelay(ShelfAction.AddVideo),
        modifier =
          Modifier
            .then(if (large) Modifier else Modifier.weight(1f))
            .then(if (full) Modifier.semantics { stateDescription = membersOnly } else Modifier),
        size = ButtonSize.Large,
        fullWidth = !large,
        leadingIcon = Icons.Add,
        trailing = if (full) ({ MemberChip() }) else null,
      )
      if (storeButton !=
        null
      ) {
        StoreFootButton(storeButton.fresh, dispatcher.rememberRelay(ShelfAction.OpenStore(StoreDoor.FootButton)))
      }
    }
  }
}

/** The round store button, with "New" on its corner while a promo on it has not been seen. */
@Composable
private fun StoreFootButton(
  fresh: Boolean,
  onClick: () -> Unit,
) {
  Box {
    IconButton(
      icon = Icons.Store,
      contentDescription = stringResource(Res.string.shelf_store),
      onClick = onClick,
      elevation = Theme.elevation.sm,
      fill = Theme.colors.highlight,
      tint = Theme.colors.contentFor(Theme.colors.highlight),
      size = Theme.sizes.controlLarge,
    )
    if (fresh) {
      Tag(
        text = Res.string.shelf_store_new,
        // Drawn over the corner, so the strip keeps its height.
        modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.xs, y = -Theme.spacing.xs),
        color = Theme.colors.surface,
        tiltDegrees = StoreNewTilt,
      )
    }
  }
}

private class ShownOrder(
  var order: ShelfOrder,
)

/**
 * A keyed lazy layout holds on to the item that was first; a new [order] starts at its own first
 * item, which [reset] does. It runs before the layout that sees the new order, so it never shows
 * the old place for a frame.
 */
@Composable
internal fun ResetOnNewOrder(
  order: ShelfOrder,
  reset: () -> Unit,
) {
  val laidOutOrder = remember { ShownOrder(order) }
  SideEffect {
    if (laidOutOrder.order != order) {
      laidOutOrder.order = order
      reset()
    }
  }
}

/** Follows whether the flyer is shown, from one laid-out list to the next. */
internal class FlyerArrival(
  private var shown: Boolean,
) {
  /** Whether the flyer is [shown] now and was not the last time. */
  fun arrived(shown: Boolean): Boolean = (shown && !this.shown).also { this.shown = shown }
}

/**
 * The flyer is item 0, and a keyed lazy layout holds on to the item that was first, so a flyer that
 * arrives while the list is at its top would sit above the screen. When it arrives with the list at
 * its top, [toTop] keeps the top in view; a list scrolled away from the top stays where it is. Like
 * [ResetOnNewOrder], it runs before the layout that sees the flyer.
 */
@Composable
private fun ShowArrivingFlyer(
  shown: Boolean,
  atTop: () -> Boolean,
  toTop: () -> Unit,
) {
  val arrival = remember { FlyerArrival(shown) }
  SideEffect {
    if (arrival.arrived(shown) && atTop()) toTop()
  }
}

@Composable
internal fun ShowArrivingFlyer(
  shown: Boolean,
  state: LazyGridState,
) = ShowArrivingFlyer(
  shown,
  atTop = { state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0 },
  toTop = { state.requestScrollToItem(0) },
)

@Composable
internal fun ShowArrivingFlyer(
  shown: Boolean,
  state: LazyListState,
) = ShowArrivingFlyer(
  shown,
  atTop = { state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0 },
  toTop = { state.requestScrollToItem(0) },
)

/**
 * Brings item [index] wholly into view once the lazy layout has it, for a tape that is on its way to
 * the shelf. Nothing is done for an [index] below 0.
 */
@Composable
internal fun ScrollToArrival(
  index: Int,
  count: () -> Int,
  showsWhole: (Int) -> Boolean,
  scrollTo: suspend (Int) -> Unit,
) {
  val currentCount by rememberUpdatedState(count)
  val currentShowsWhole by rememberUpdatedState(showsWhole)
  val currentScrollTo by rememberUpdatedState(scrollTo)
  LaunchedEffect(index) {
    if (index < 0) return@LaunchedEffect
    snapshotFlow { currentCount() }.first { it > index }
    if (!currentShowsWhole(index)) currentScrollTo(index)
  }
}

/** Whether the whole of item [index] is on the screen, above the content padding that the add button covers. */
internal fun LazyGridState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset.y >= 0 && item.offset.y + item.size.height <= info.viewportEndOffset - info.afterContentPadding
}

/** Whether the whole of item [index] is on the screen, above the content padding that the add button covers. */
internal fun LazyListState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset >= 0 && item.offset + item.size <= info.viewportEndOffset - info.afterContentPadding
}

/**
 * How the items of every view of the shelf move when the tapes change: a tape that comes back
 * fades in, one that goes fades out, and the rest slide to their new places, as for a new order.
 * Reduced motion moves nothing.
 */
@Immutable
internal class ShelfItemMotion(
  val fadeIn: FiniteAnimationSpec<Float>?,
  val placement: FiniteAnimationSpec<IntOffset>?,
  val fadeOut: FiniteAnimationSpec<Float>?,
)

private val FullItemMotion =
  ShelfItemMotion(
    fadeIn = tween(Motion.Base, easing = Motion.EaseOut),
    placement = spring(stiffness = 400f, visibilityThreshold = IntOffset(1, 1)),
    fadeOut = tween(Motion.Fast, easing = Motion.EaseIn),
  )

private val NoItemMotion = ShelfItemMotion(null, null, null)

@Composable
internal fun shelfItemMotion(): ShelfItemMotion = if (LocalReducedMotion.current) NoItemMotion else FullItemMotion

/** How long a spine or a card takes to fade in under the sleeve that the taping fades onto it. */
private const val FadeOnShelfMillis = 200

/** Where a spine or a card is laid out. It is read when the item is tapped or a taping lands on it, and is not state. */
internal class ItemPlace {
  var coordinates: LayoutCoordinates? = null

  /** In root coordinates, and not clipped to the screen, so an item that is partly scrolled away keeps its size. */
  fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

/**
 * Lays out a spine or a card at [place]. Where a new tape is on its way to it ([arrival]), it tells
 * the taping where to shrink the sleeve onto, and fades in as the taping fades that sleeve out
 *. [print] is what the item says.
 */
@Composable
internal fun landingModifier(
  tape: TapeId,
  arrival: ShelfArrival?,
  place: ItemPlace,
  print: SleevePrint,
  dispatcher: Dispatcher<ShelfAction>,
): Modifier {
  val measures = rememberSleeveMeasures()
  val alpha = animateFloatAsState(if (arrival?.concealed == true) 0f else 1f, tween(FadeOnShelfMillis))
  val reports = arrival?.reports == true
  val report = {
    place.bounds()?.let { dispatcher(ShelfAction.Arrived(tape, SleeveOrigin.fitted(it, measures, print))) }
  }
  // The print can change with nothing moving, which no layout callback reports.
  if (reports) SideEffect { report() }
  return Modifier
    .onPlaced { place.coordinates = it }
    .then(if (reports) Modifier.onGloballyPositioned { report() } else Modifier)
    .graphicsLayer { this.alpha = alpha.value }
}
