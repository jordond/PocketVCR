package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.config.PromoTag
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.feature.library.ui.previewFlyer
import com.pocketvcr.feature.library.ui.shelf.PromoFlyer
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.flyer_put_away
import com.pocketvcr.resources.store_tag_back
import com.pocketvcr.resources.store_tag_new
import com.pocketvcr.resources.store_tag_pick
import com.pocketvcr.ui.store.PriceTag
import com.pocketvcr.ui.store.StoreRow
import com.pocketvcr.ui.store.StoreTargetArt
import com.pocketvcr.ui.store.artWidth
import com.pocketvcr.ui.store.storeName
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
private fun StoreFlyer(
  flyer: PromoFlyer,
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

@Composable
internal fun ShelfFlyer(
  flyer: PromoFlyer,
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

internal val ShelfTapes.itemsBeforeTapes: Int
  get() = if (flyer != null) 1 else 0

/**
 * Fades the flyer out as the tapes rise into its place. Reduced motion only fades.
 */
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

/**
 * Keys the flyer's item with a value no tape's id can be.
 */
internal const val FlyerKey = "store-flyer"

private val PromoTag.text: StringResource?
  get() =
    when (this) {
      PromoTag.New -> Res.string.store_tag_new
      PromoTag.Pick -> Res.string.store_tag_pick
      PromoTag.Back -> Res.string.store_tag_back
      PromoTag.None -> null
    }

private class ShelfFlyerProvider : PreviewParameterProvider<PromoFlyer> {
  override val values =
    sequenceOf(
      previewFlyer(),
      previewFlyer(tag = PromoTag.Pick, price = null),
      previewFlyer(tag = PromoTag.Back, dismissible = false),
      previewFlyer(tag = PromoTag.None),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ShelfFlyerPreview(
  @PreviewParameter(ShelfFlyerProvider::class) flyer: PromoFlyer,
) {
  PreviewTheme(fillWindow = false) { ShelfFlyer(flyer = flyer, dispatcher = {}) }
}

@Preview(widthDp = PreviewSizes.ExpandedWidth)
@Composable
private fun ShelfFlyerExpandedPreview() {
  PreviewTheme(fillWindow = false) { ShelfFlyer(flyer = previewFlyer(), dispatcher = {}) }
}

@LargeTextPreview
@Composable
private fun ShelfFlyerLargeTextPreview() {
  PreviewTheme(fillWindow = false) { ShelfFlyer(flyer = previewFlyer(), dispatcher = {}) }
}
