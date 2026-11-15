package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme

private const val PriceTilt = 6f

/**
 * Something from a pack to pick in a chooser: its picture, [content], with its [name] under it.
 * The one that is [selected] has a ring. One that is not owned carries its [price] and still
 * reports a tap, which opens its pack's page.
 */
@Composable
fun PackSwatch(
  name: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  price: String? = null,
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
    }
    Text(name, modifier = Modifier.clearAndSetSemantics {}, style = Theme.typography.caption, maxLines = 1)
  }
}

/** A sleeve style as a [PackSwatch]: a small sleeve in the style's colours, of which [color] picks one of four. */
@Composable
fun SleeveSwatch(
  style: SleeveStyle,
  color: SleeveColor,
  name: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  price: String? = null,
) {
  val ink = style.ink(color)
  val shape = Theme.shapes.xs
  PackSwatch(
    name = name,
    description = description,
    selected = selected,
    onClick = onClick,
    modifier = modifier,
    price = price,
  ) {
    Column(
      modifier =
        Modifier
          .size(Theme.sizes.sleeveSwatch)
          .clip(shape)
          .background(ink?.body ?: Palette.white)
          .border(Theme.borders.regular, Theme.colors.outline, shape)
          .padding(bottom = Theme.spacing.lg),
      verticalArrangement = Arrangement.Bottom,
    ) {
      if (ink == null) {
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xs).background(color.fill))
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xxs).background(color.accent.fill))
      } else {
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xs).drawBehind { drawSleeveBand(ink.band) })
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xxs).background(ink.accent))
      }
    }
  }
}

@Preview
@Composable
private fun SleeveSwatchPreview() {
  Theme {
    Ground(Ground.Night) {
      Row(
        Modifier.padding(Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      ) {
        SleeveStyle.entries.forEach { style ->
          SleeveSwatch(
            style = style,
            color = SleeveColor.Magenta,
            name = style.name,
            description = style.name,
            selected = style == SleeveStyle.Horror,
            onClick = {},
            price = "$0.99".takeIf { style.ordinal > 1 },
          )
        }
      }
    }
  }
}
