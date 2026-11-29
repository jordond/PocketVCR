package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.layout.FootStrip
import com.pocketvcr.designsystem.kit.layout.bottomBarInset
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.shelf.PromoFlyer
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.feature.library.ui.shelf.ShelfArrival
import com.pocketvcr.feature.library.ui.shelf.StoreButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.shelf_add
import com.pocketvcr.resources.shelf_store
import com.pocketvcr.resources.shelf_store_new
import com.pocketvcr.ui.membership.MemberChip
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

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
  val flyer: PromoFlyer? = null,
) {
  fun summaryOf(tape: Tape): TapeSummary = summaries[tape.id] ?: tape.summary()

  fun arrivalOf(tape: Tape): ShelfArrival? = arrival?.takeIf { it.tape == tape.id }
}

/**
 * Gives the room that lets the last tape scroll clear of "Add a video" on its strip.
 */
@Composable
internal fun shelfFootRoom(): Dp = Theme.sizes.controlLarge + Theme.spacing.md + Theme.spacing.xl + bottomBarInset()

private const val StoreNewTilt = 8f

/**
 * Stands the buttons on a solid strip, since a fade to a colour looks muddy over white sleeves. A
 * button across a large window reads as a bar, so there it is as wide as its label, in the end corner.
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
            .then(if (full) Modifier.semantics { stateDescription = membersOnly } else Modifier)
            .then(if (large) Modifier else Modifier.fillMaxWidth()),
        size = ButtonSize.Large,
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
 * Starts a new [order] at its own first item, since a keyed lazy layout holds on to the item that
 * was first. [reset] runs before the layout that sees the new order, so the old place never shows.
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

internal class FlyerArrival(
  private var shown: Boolean,
) {
  fun arrived(shown: Boolean): Boolean = (shown && !this.shown).also { this.shown = shown }
}

/**
 * Keeps the top in view with [toTop] when the flyer arrives on a list at its top. The flyer is item
 * 0 and a keyed lazy layout holds on to the item that was first, so it would sit above the screen.
 * A list scrolled away from the top stays put. It runs before the layout that sees the flyer.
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
 * Brings item [index] wholly into view once the lazy layout has it. An [index] below 0 does nothing.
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

/**
 * Counts only what is above the content padding that the add button covers.
 */
internal fun LazyGridState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset.y >= 0 && item.offset.y + item.size.height <= info.viewportEndOffset - info.afterContentPadding
}

/**
 * Counts only what is above the content padding that the add button covers.
 */
internal fun LazyListState.showsWhole(index: Int): Boolean {
  val info = layoutInfo
  val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
  return item.offset >= 0 && item.offset + item.size <= info.viewportEndOffset - info.afterContentPadding
}

@Immutable
internal class ShelfItemMotion(
  val fadeIn: FiniteAnimationSpec<Float>?,
  val placement: FiniteAnimationSpec<IntOffset>?,
  val fadeOut: FiniteAnimationSpec<Float>?,
)

private val FullItemMotion =
  ShelfItemMotion(
    fadeIn = tween(Motion.Base, easing = Motion.EaseOut),
    placement = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset(1, 1)),
    fadeOut = tween(Motion.Fast, easing = Motion.EaseIn),
  )

private val NoItemMotion = ShelfItemMotion(null, null, null)

@Composable
internal fun shelfItemMotion(): ShelfItemMotion = if (LocalReducedMotion.current) NoItemMotion else FullItemMotion

/**
 * Is read when the item is tapped or a taping lands on it, so it is not state.
 */
internal class ItemPlace {
  var coordinates: LayoutCoordinates? = null

  /**
   * Gives root coordinates, not clipped, so an item partly scrolled away keeps its size.
   */
  fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

/**
 * Tells the taping where to shrink the sleeve onto when [arrival] is on its way, and fades in as the
 * taping fades that sleeve out.
 */
@Composable
internal fun Modifier.landing(
  tape: TapeId,
  arrival: ShelfArrival?,
  place: ItemPlace,
  print: SleevePrint,
  dispatcher: Dispatcher<ShelfAction>,
): Modifier {
  val measures = rememberSleeveMeasures()
  val alpha = animateFloatAsState(if (arrival?.concealed == true) 0f else 1f, tween(Motion.Base))
  val reports = arrival?.reports == true
  val report = {
    place.bounds()?.let {
      dispatcher(
        ShelfAction.Arrived(
          tape,
          SleeveOrigin.fitted(it, measures, print),
          arrival?.begins == true,
        ),
      )
    }
  }
  // The print can change with nothing moving, which no layout callback reports.
  if (reports) SideEffect { report() }
  return this
    .onPlaced { place.coordinates = it }
    .then(if (reports) Modifier.onGloballyPositioned { report() } else Modifier)
    .graphicsLayer { this.alpha = alpha.value }
}

private class PreviewShelfFoot(
  val full: Boolean = false,
  val storeButton: StoreButton? = null,
)

private class ShelfFootProvider : PreviewParameterProvider<PreviewShelfFoot> {
  override val values =
    sequenceOf(
      PreviewShelfFoot(),
      PreviewShelfFoot(storeButton = StoreButton()),
      PreviewShelfFoot(storeButton = StoreButton(PromoId("horror-launch"), fresh = true)),
      PreviewShelfFoot(full = true, storeButton = StoreButton()),
    )
}

@WindowPreviews
@Composable
private fun ShelfFootPreview(
  @PreviewParameter(ShelfFootProvider::class) foot: PreviewShelfFoot,
) {
  PreviewTheme {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
      ShelfFoot(full = foot.full, storeButton = foot.storeButton, dispatcher = {})
    }
  }
}

@LargeTextPreview
@Composable
private fun ShelfFootLargeTextPreview() {
  PreviewTheme {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
      ShelfFoot(full = false, storeButton = StoreButton(PromoId("horror-launch"), fresh = true), dispatcher = {})
    }
  }
}
