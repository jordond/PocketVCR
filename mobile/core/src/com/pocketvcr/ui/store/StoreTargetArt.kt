package com.pocketvcr.ui.store

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.store_card_line
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_own_guest
import com.pocketvcr.resources.store_own_member
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.resources.store_tagline
import com.pocketvcr.resources.store_title
import com.pocketvcr.ui.copy.bundleTitle
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.copy.line
import com.pocketvcr.ui.copy.tagline
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.membership.MembershipCard
import org.jetbrains.compose.resources.StringResource

private const val KindArtAspect = 2f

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

internal fun StoreTarget.storeLine(member: Boolean): StringResource =
  when (this) {
    StoreTarget.Store -> Res.string.store_tagline
    StoreTarget.Card -> Res.string.store_card_line
    StoreTarget.OwnTheStore -> if (member) Res.string.store_own_member else Res.string.store_own_guest
    is StoreTarget.Category -> kind.tagline
    is StoreTarget.Bundle -> kind.tagline
    is StoreTarget.OfPack -> pack.line
  }

internal val StoreTarget.artWidth: Dp
  @Composable get() =
    when (this) {
      StoreTarget.Card, StoreTarget.OwnTheStore -> Theme.sizes.cardRow
      StoreTarget.Store, is StoreTarget.Category, is StoreTarget.Bundle, is StoreTarget.OfPack -> Theme.sizes.storeThumb
    }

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

private class StoreTargetArtProvider : PreviewParameterProvider<StoreTarget> {
  override val values =
    sequenceOf(
      StoreTarget.Store,
      StoreTarget.Card,
      StoreTarget.OwnTheStore,
      StoreTarget.Category(PackKind.Decks),
      StoreTarget.Bundle(PackKind.Sleeves),
      StoreTarget.OfPack(Pack.entries.first { !it.included }),
    )
}

@Preview
@Composable
private fun StoreTargetArtPreview(
  @PreviewParameter(StoreTargetArtProvider::class) target: StoreTarget,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    Box(Modifier.width(target.artWidth), contentAlignment = Alignment.Center) {
      StoreTargetArt(target)
    }
  }
}
