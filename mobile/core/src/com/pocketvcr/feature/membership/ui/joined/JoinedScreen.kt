package com.pocketvcr.feature.membership.ui.joined

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.ui.bundleOwnedCaption
import com.pocketvcr.feature.membership.ui.components.PackPreview
import com.pocketvcr.feature.membership.ui.ownedCaption
import com.pocketvcr.feature.membership.ui.takeover
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.own_sticker
import com.pocketvcr.resources.purchase_carry_on
import com.pocketvcr.resources.purchase_joined_body
import com.pocketvcr.resources.purchase_joined_sticker
import com.pocketvcr.resources.purchase_joined_tag
import com.pocketvcr.resources.purchase_joined_title
import com.pocketvcr.resources.purchase_owner_body
import com.pocketvcr.resources.purchase_owner_tag
import com.pocketvcr.resources.purchase_owner_title
import com.pocketvcr.resources.purchase_pack_title
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.PackArt
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.artColor
import com.pocketvcr.ui.components.bundleTitle
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Sticker
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val CardTilt = -5f
private const val StickerTilt = 17f
private const val TagTilt = -3f
private const val ArrivalScale = 0.6f

/** What the takeover shows for an item: its ground, its words and its sticker. */
private class Celebration(
  val ground: Ground,
  val tag: StringResource,
  val title: StringResource,
  val body: StringResource,
  val sticker: StringResource,
)

private val StoreItem.celebration: Celebration
  get() =
    when (this) {
      StoreItem.Card -> {
        Celebration(
          ground = Ground.Takeover,
          tag = Res.string.purchase_joined_tag,
          title = Res.string.purchase_joined_title,
          body = Res.string.purchase_joined_body,
          sticker = Res.string.purchase_joined_sticker,
        )
      }
      StoreItem.OwnTheStore -> {
        Celebration(
          ground = Ground.Takeover,
          tag = Res.string.purchase_owner_tag,
          title = Res.string.purchase_owner_title,
          body = Res.string.purchase_owner_body,
          sticker = Res.string.own_sticker,
        )
      }
      is StoreItem.Bundle -> {
        Celebration(
          ground = kind.takeover,
          tag = kind.bundleTitle,
          title = Res.string.purchase_pack_title,
          body = kind.bundleOwnedCaption,
          sticker = Res.string.purchase_joined_sticker,
        )
      }
      is StoreItem.OfPack -> {
        Celebration(
          ground = pack.kind.takeover,
          tag = pack.title,
          title = Res.string.purchase_pack_title,
          body = pack.kind.ownedCaption,
          sticker = Res.string.purchase_joined_sticker,
        )
      }
    }

@Composable
internal fun JoinedScreen(
  item: StoreItem,
  model: JoinedModel = metroViewModel(),
) {
  val navigator = LocalAppNavigator.current
  val standing by model.standing.collectAsState()
  JoinedScreen(item = item, since = standing.memberSince?.memberSinceText(), onCarryOn = navigator::back)
}

/**
 * The celebration of a purchase: what was bought, on the taping's yellow for the card
 * and Own the Store and on its kind's ground for a pack, and the way back.
 */
@Composable
internal fun JoinedScreen(
  item: StoreItem,
  since: String?,
  onCarryOn: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val still = LocalMotionFrozen.current || LocalReducedMotion.current
  val arrival = remember { Animatable(if (still) 1f else 0f) }
  LaunchedEffect(arrival) { arrival.animateTo(1f, Motion.Pop) }
  val celebration = item.celebration

  Ground(celebration.ground, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safePadding(WindowInsetsSides.Horizontal)
          .padding(horizontal = Theme.spacing.screenSide),
    ) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(rememberScrollState(), WindowInsetsSides.Top)
            .padding(top = Theme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.huge),
      ) {
        Box(
          Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = Theme.spacing.huge)
            .graphicsLayer {
              val scale = ArrivalScale + (1f - ArrivalScale) * arrival.value
              scaleX = scale
              scaleY = scale
              rotationZ = CardTilt * arrival.value
            },
        ) {
          when (item) {
            StoreItem.Card, StoreItem.OwnTheStore -> {
              MembershipCard(since = since, modifier = Modifier.width(Theme.sizes.cardHero))
            }
            is StoreItem.Bundle -> {
              Box(
                Modifier
                  .width(Theme.sizes.cardHero)
                  .aspectRatio(BundleArtAspect)
                  .background(item.kind.artColor, Theme.shapes.sm),
              ) {
                PackArt(item.kind, Modifier.align(Alignment.Center))
              }
            }
            is StoreItem.OfPack -> {
              PackPreview(item.pack, lead = true)
            }
          }
          Sticker(
            text = stringResource(celebration.sticker),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.lg, y = -Theme.spacing.xxl),
            color = Theme.colors.primary,
            tiltDegrees = StickerTilt,
            elevation = Theme.elevation.sm,
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
          StandingTag(
            text = stringResource(celebration.tag),
            modifier = Modifier.graphicsLayer { rotationZ = TagTilt },
          )
          ScreenTitle(celebration.title, style = Theme.typography.display)
          Text(celebration.body, style = Theme.typography.bodyLarge)
        }
      }
      Button(
        text = Res.string.purchase_carry_on,
        onClick = onCarryOn,
        modifier =
          Modifier
            .safePadding(WindowInsetsSides.Bottom)
            .padding(top = Theme.spacing.md, end = Theme.elevation.sm, bottom = Theme.spacing.lg),
        size = ButtonSize.Large,
        fullWidth = true,
      )
    }
  }
}

private const val BundleArtAspect = 2f

private class JoinedItemProvider : PreviewParameterProvider<StoreItem> {
  override val values =
    sequenceOf(
      StoreItem.Card,
      StoreItem.OwnTheStore,
      StoreItem.Bundle(PackKind.Decks),
      StoreItem.OfPack(Pack.RecRoom),
      StoreItem.OfPack(Pack.Betamax),
      StoreItem.OfPack(Pack.HorrorSleeves),
      StoreItem.OfPack(Pack.TopLoaderSounds),
    )
}

@Preview
@Composable
private fun JoinedScreenPreview(
  @PreviewParameter(JoinedItemProvider::class) item: StoreItem,
) {
  Theme {
    JoinedScreen(item = item, since = "Nov 2026", onCarryOn = {})
  }
}
