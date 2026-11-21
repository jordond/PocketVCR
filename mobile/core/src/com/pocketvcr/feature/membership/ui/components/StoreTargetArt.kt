package com.pocketvcr.feature.membership.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.feature.membership.ui.tagline
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_card_line
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_own_guest
import com.pocketvcr.resources.store_own_member
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.resources.store_tagline
import com.pocketvcr.resources.store_title
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.PackArt
import com.pocketvcr.ui.components.PackThumb
import com.pocketvcr.ui.components.artColor
import com.pocketvcr.ui.components.bundleTitle
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.line
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource

/*
 * A store target as every entry point that promotes one draws it (the shelf's flyer, the copy's
 * offer): named, described and pictured as the store's own screens do.
 */

/** A kind's art is drawn twice as wide as it is high. */
private const val KindArtAspect = 2f

/** The name the store gives what the target sells, or the store's own for a place in it. */
internal val StoreTarget.storeName: StringResource
  get() =
    when (this) {
      StoreTarget.Store -> Res.string.store_title
      StoreTarget.Card -> Res.string.store_card_name
      StoreTarget.OwnTheStore -> Res.string.store_own_title
      is StoreTarget.Category -> kind.label
      is StoreTarget.Bundle -> kind.bundleTitle
      is StoreTarget.OfPack -> pack.title
    }

/** The store's line for the target. Own the Store speaks to a [member] as one. */
internal fun StoreTarget.storeLine(member: Boolean): StringResource =
  when (this) {
    StoreTarget.Store -> Res.string.store_tagline
    StoreTarget.Card -> Res.string.store_card_line
    StoreTarget.OwnTheStore -> if (member) Res.string.store_own_member else Res.string.store_own_guest
    is StoreTarget.Category -> kind.tagline
    is StoreTarget.Bundle -> kind.tagline
    is StoreTarget.OfPack -> pack.line
  }

/** How wide a store row draws the target's art: a card is wider than a pack. */
internal val StoreTarget.artWidth: Dp
  @Composable get() =
    when (this) {
      StoreTarget.Card, StoreTarget.OwnTheStore -> Theme.sizes.cardRow
      StoreTarget.Store, is StoreTarget.Category, is StoreTarget.Bundle, is StoreTarget.OfPack -> Theme.sizes.storeThumb
    }

/** The art the store shows for the target: the card, a pack's thumbnail, a kind's art or the store's bag. */
@Composable
internal fun StoreTargetArt(target: StoreTarget) {
  when (target) {
    StoreTarget.Store -> Icon(Icons.Store, size = Theme.sizes.iconPlay)
    StoreTarget.Card, StoreTarget.OwnTheStore -> MembershipCard(since = null)
    is StoreTarget.Category -> KindArt(target.kind)
    is StoreTarget.Bundle -> KindArt(target.kind)
    is StoreTarget.OfPack -> PackThumb(target.pack, Modifier.fillMaxWidth())
  }
}

@Composable
private fun KindArt(kind: PackKind) {
  Box(
    Modifier.fillMaxWidth().aspectRatio(1f).background(kind.artColor, Theme.shapes.xs),
    contentAlignment = Alignment.Center,
  ) {
    Box(Modifier.fillMaxWidth().aspectRatio(KindArtAspect)) { PackArt(kind) }
  }
}
