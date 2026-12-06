package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.membership.MemberChip
import com.pocketvcr.ui.store.StandingTag

private const val PriceTilt = 6f

/**
 * Shows the price of a pack that is not owned, or the member chip on a members' one a guest lacks, and still reports
 * the tap, which opens the pack's page or the members' gate.
 */
@Composable
internal fun PackSwatch(
  name: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  price: String? = null,
  membersOnly: Boolean = false,
  content: @Composable () -> Unit,
) {
  Column(
    modifier =
      modifier
        .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        .semantics { contentDescription = description },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
  ) {
    Box(
      Modifier
        .then(
          if (selected) Modifier.border(Theme.borders.regular, Theme.colors.focusRing, Theme.shapes.sm) else Modifier,
        ).padding(Theme.borders.regular + Theme.spacing.xxs),
    ) {
      content()
      if (price != null) {
        StandingTag(
          text = price,
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .offset(x = Theme.spacing.xs, y = -Theme.spacing.xs)
              .rotate(PriceTilt)
              .clearAndSetSemantics {},
        )
      }
      if (membersOnly) {
        MemberChip(
          Modifier
            .align(Alignment.TopEnd)
            .offset(x = Theme.spacing.xs, y = -Theme.spacing.xs),
        )
      }
    }
    Text(name, modifier = Modifier.clearAndSetSemantics {}, style = Theme.typography.caption, maxLines = 1)
  }
}

private class PreviewPackSwatch(
  val selected: Boolean,
  val price: String? = null,
  val name: String = "Horror",
  val membersOnly: Boolean = false,
)

private class PackSwatchProvider : PreviewParameterProvider<PreviewPackSwatch> {
  override val values =
    sequenceOf(
      PreviewPackSwatch(selected = false),
      PreviewPackSwatch(selected = true),
      PreviewPackSwatch(selected = false, price = "USD 0.99"),
      PreviewPackSwatch(selected = true, price = "USD 0.99", name = "Saturday morning cartoons"),
      PreviewPackSwatch(selected = false, name = "Gold card", membersOnly = true),
    )
}

@Composable
private fun PackSwatchSample(swatch: PreviewPackSwatch) {
  PackSwatch(
    name = swatch.name,
    description = swatch.name,
    selected = swatch.selected,
    onClick = {},
    modifier = Modifier.padding(Theme.spacing.md),
    price = swatch.price,
    membersOnly = swatch.membersOnly,
  ) {
    Box(Modifier.size(Theme.sizes.sleeveSwatch).background(SleeveColor.Magenta.fill))
  }
}

@Preview
@Composable
private fun PackSwatchPreview(
  @PreviewParameter(PackSwatchProvider::class) swatch: PreviewPackSwatch,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) { PackSwatchSample(swatch) }
}

@LargeTextPreview
@Composable
private fun PackSwatchLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    PackSwatchSample(PreviewPackSwatch(selected = true, price = "USD 0.99"))
  }
}
