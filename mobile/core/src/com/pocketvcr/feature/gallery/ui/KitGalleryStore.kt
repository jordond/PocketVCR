package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.gallery_button_add
import com.pocketvcr.resources.gallery_ground_band
import com.pocketvcr.resources.gallery_ground_band_count
import com.pocketvcr.resources.gallery_ground_button
import com.pocketvcr.resources.gallery_ground_card
import com.pocketvcr.resources.gallery_ground_row
import com.pocketvcr.resources.gallery_quality_1080
import com.pocketvcr.resources.gallery_quality_480
import com.pocketvcr.resources.gallery_quality_720
import com.pocketvcr.resources.gallery_section_grounds
import com.pocketvcr.resources.gallery_section_store
import com.pocketvcr.resources.gallery_shape_four_three
import com.pocketvcr.resources.gallery_shape_original
import com.pocketvcr.resources.gallery_shape_square
import com.pocketvcr.resources.gallery_shape_vertical
import com.pocketvcr.resources.gallery_shape_wide
import com.pocketvcr.resources.gallery_store_card
import com.pocketvcr.resources.gallery_store_card_line
import com.pocketvcr.resources.gallery_store_card_since
import com.pocketvcr.resources.gallery_store_category
import com.pocketvcr.resources.gallery_store_category_count
import com.pocketvcr.resources.gallery_store_locked
import com.pocketvcr.resources.gallery_store_pack
import com.pocketvcr.resources.gallery_store_pack_line
import com.pocketvcr.resources.gallery_store_price
import com.pocketvcr.resources.gallery_store_rows
import com.pocketvcr.resources.gallery_store_yours
import com.pocketvcr.ui.components.Band
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.CategoryTile
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.PriceTag
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.StoreRow
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import com.pocketvcr.ui.theme.Ground as GroundKind

private enum class Quality(
  val label: StringResource,
) {
  P480(Res.string.gallery_quality_480),
  P720(Res.string.gallery_quality_720),
  P1080(Res.string.gallery_quality_1080),
}

private enum class Shape(
  val label: StringResource,
) {
  Original(Res.string.gallery_shape_original),
  FourThree(Res.string.gallery_shape_four_three),
  Wide(Res.string.gallery_shape_wide),
  Square(Res.string.gallery_shape_square),
  Vertical(Res.string.gallery_shape_vertical),
}

@Composable
internal fun StoreSamples() {
  SampleGroup(Res.string.gallery_section_store) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl)) {
      LockedSamples()
      CardSamples()
      RowSamples()
    }
  }
}

/** What a screen on a colour ground is built from, on each of the three grounds. */
@Composable
internal fun GroundSamples() {
  SampleGroup(Res.string.gallery_section_grounds) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      listOf(GroundKind.Aisle, GroundKind.Till, GroundKind.Counter).forEachIndexed { index, ground ->
        val color = SleeveColor.entries[index]
        Ground(ground, Modifier.fillMaxWidth()) {
          Column(
            // The end padding leaves room for the shadows.
            modifier = Modifier.padding(Theme.spacing.md).padding(end = Theme.elevation.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                icon = Icons.Back,
                contentDescription = stringResource(Res.string.action_back),
                onClick = {},
                elevation = Theme.elevation.sm,
              )
              Button(
                Res.string.gallery_ground_button,
                onClick = {},
                variant = ButtonVariant.Outline,
                size = ButtonSize.Small,
                elevation = Theme.elevation.sm,
              )
            }
            ColourBar()
            BandedCard(stringResource(Res.string.gallery_ground_card), color, icon = Icons.Deck) {
              Text(
                Res.string.gallery_ground_row,
                modifier = Modifier.padding(Theme.spacing.md),
                color = Theme.colors.contentMuted,
              )
            }
            Band(
              heading = stringResource(Res.string.gallery_ground_band),
              color = color,
              trailing = stringResource(Res.string.gallery_ground_band_count),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LockedSamples() {
  SampleGroup(Res.string.gallery_store_locked) {
    var quality by remember { mutableStateOf(Quality.P720) }
    var shape by remember { mutableStateOf(Shape.Original) }
    SegmentedControl(
      value = quality,
      onValueChange = { quality = it },
      options = Quality.entries,
      locked = setOf(Quality.P1080),
      onLockedClick = {},
      trailing = { if (it == Quality.P1080) MemberChip() },
      label = { stringResource(it.label) },
    )
    SegmentedControl(
      value = shape,
      onValueChange = { shape = it },
      options = Shape.entries,
      label = { stringResource(it.label) },
    )
    Button(
      Res.string.gallery_button_add,
      onClick = {},
      size = ButtonSize.Large,
      fullWidth = true,
      leadingIcon = Icons.Add,
      trailing = { MemberChip() },
    )
  }
}

@Composable
private fun CardSamples() {
  SampleGroup(Res.string.gallery_store_card) {
    SampleRow {
      MembershipCard(
        since = stringResource(Res.string.gallery_store_card_since),
        modifier = Modifier.width(Theme.sizes.cardHero),
        shadow = Theme.colors.primary,
      )
      MembershipCard(since = null, modifier = Modifier.width(Theme.sizes.cardRow))
    }
    SampleRow {
      MemberChip()
      PriceTag(stringResource(Res.string.gallery_store_price))
      StandingTag(stringResource(Res.string.gallery_store_yours))
    }
  }
}

@Composable
private fun RowSamples() {
  SampleGroup(Res.string.gallery_store_rows) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
      StoreRow(
        name = stringResource(Res.string.gallery_store_card),
        line = stringResource(Res.string.gallery_store_card_line),
        onClick = {},
        thumbnailWidth = Theme.sizes.cardRow,
        tag = { PriceTag(stringResource(Res.string.gallery_store_price)) },
      ) {
        MembershipCard(since = null)
      }
      StoreRow(
        name = stringResource(Res.string.gallery_store_pack),
        line = stringResource(Res.string.gallery_store_pack_line),
        onClick = {},
        tag = { StandingTag(stringResource(Res.string.gallery_store_yours)) },
      ) {
        Icon(Icons.Card, size = Theme.sizes.iconPlay)
      }
      CategoryTile(
        name = stringResource(Res.string.gallery_store_category),
        count = stringResource(Res.string.gallery_store_category_count),
        artColor = Theme.colors.secondary,
        onClick = {},
        modifier = Modifier.width(Theme.sizes.cardHero),
      ) {
        Icon(Icons.Card, tint = Theme.colors.onSecondary, size = Theme.sizes.iconPlay)
      }
    }
  }
}
