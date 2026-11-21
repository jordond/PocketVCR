package com.pocketvcr.feature.library.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.config.PromoTag
import com.pocketvcr.feature.membership.ui.components.StoreTargetArt
import com.pocketvcr.feature.membership.ui.components.artWidth
import com.pocketvcr.feature.membership.ui.components.storeName
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.flyer_put_away
import com.pocketvcr.resources.store_tag_back
import com.pocketvcr.resources.store_tag_new
import com.pocketvcr.resources.store_tag_pick
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A promo on the shelf, over its tapes (screens.md section 3): what it is about, why it is shown,
 * its price once the store has given one, and a way to put it away when the promo allows it.
 */
@Composable
internal fun StoreFlyer(
  flyer: Flyer,
  onOpen: () -> Unit,
  onPutAway: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val price = flyer.price
  val end: (@Composable () -> Unit)? =
    if (price == null && !flyer.dismissible) {
      null
    } else {
      {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (price != null) PriceTag(price.formatted)
          if (flyer.dismissible) {
            IconButton(Icons.Close, contentDescription = stringResource(Res.string.flyer_put_away), onClick = onPutAway)
          }
        }
      }
    }
  StoreRow(
    name = stringResource(flyer.target.storeName),
    line = null,
    onClick = onOpen,
    modifier = modifier,
    thumbnailWidth = flyer.target.artWidth,
    tag = end,
    overline = flyer.tag.text?.let { stringResource(it) },
  ) {
    StoreTargetArt(flyer.target)
  }
}

/** The flyer as an item of a view of the shelf. */
@Composable
internal fun ShelfFlyer(
  flyer: Flyer,
  dispatcher: Dispatcher<ShelfAction>,
  modifier: Modifier = Modifier,
) {
  StoreFlyer(
    flyer = flyer,
    onOpen = dispatcher.rememberRelay(ShelfAction.OpenFlyer),
    onPutAway = dispatcher.rememberRelay(ShelfAction.DismissFlyer),
    modifier = modifier,
  )
}

/** The items a view's list has before its tapes: the flyer, where there is one. */
internal val ShelfTapes.itemsBeforeTapes: Int
  get() = if (flyer != null) 1 else 0

/** How the flyer comes and goes in the list: it fades out as the tapes rise into its place. Reduced motion only fades. */
@Composable
internal fun flyerMotion(): ShelfItemMotion =
  if (LocalReducedMotion.current) {
    ShelfItemMotion(
      fadeIn = tween(Motion.Base, easing = Motion.EaseOut),
      placement = null,
      fadeOut = tween(Motion.Base, easing = Motion.EaseIn),
    )
  } else {
    shelfItemMotion()
  }

/** The key of the flyer's item in every view's list, which no tape's id can be. */
internal const val FlyerKey = "store-flyer"

private val PromoTag.text: StringResource?
  get() =
    when (this) {
      PromoTag.New -> Res.string.store_tag_new
      PromoTag.Pick -> Res.string.store_tag_pick
      PromoTag.Back -> Res.string.store_tag_back
      PromoTag.None -> null
    }
