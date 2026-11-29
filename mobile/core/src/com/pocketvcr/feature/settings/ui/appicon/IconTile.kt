package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.app_icon_in_use
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.ui.brand.AppIconArt
import com.pocketvcr.ui.membership.MemberChip
import org.jetbrains.compose.resources.stringResource

private const val InUseTiltDegrees = 6f
private const val TagArrivalScale = 0.6f

/**
 * "In use" marks the icon the system shows, and pops onto the new icon only once the switch is made.
 */
@Composable
internal fun IconTile(
  icon: AppIcon,
  checked: Boolean,
  inUse: Boolean,
  locked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val membersOnly = stringResource(Res.string.picture_members_only)
  val press = rememberPressProgress(interactionSource, latched = checked)
  val shape = Theme.shapes.lg
  val still = skipMotion()
  val ring =
    animateFloatAsState(
      targetValue = if (checked) 1f else 0f,
      animationSpec =
        when {
          still -> snap()
          checked -> Motion.Pop
          else -> tween(Motion.Fast, easing = Motion.EaseIn)
        },
      label = "IconRing",
    )
  Column(
    modifier =
      modifier
        .selectable(
          selected = checked,
          interactionSource = interactionSource,
          indication = null,
          role = Role.RadioButton,
          onClick = onClick,
        ).then(if (locked) Modifier.semantics { stateDescription = membersOnly } else Modifier),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box {
      Box(
        Modifier
          .size(Theme.sizes.appIconTile)
          .pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.md,
            shape = shape,
            shadowColor = Theme.colors.shadow,
            cast = ShadowCast.Diagonal,
          ).ring(ring, shape, Theme.colors.focusRing, Theme.borders.regular, Theme.spacing.xxs)
          .clip(shape),
      ) {
        AppIconArt(icon, Modifier.matchParentSize())
        OutlineOverlay(shape)
      }
      if (locked) {
        MemberChip(Modifier.align(Alignment.TopStart).offset(x = -Theme.spacing.xs, y = -Theme.spacing.xs))
      }
      androidx.compose.animation.AnimatedVisibility(
        visible = inUse,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.lg, y = -Theme.spacing.xs),
        enter =
          if (still) {
            EnterTransition.None
          } else {
            scaleIn(Motion.Pop, initialScale = TagArrivalScale) +
              fadeIn(tween(Motion.Fast))
          },
        exit =
          if (still) {
            ExitTransition.None
          } else {
            scaleOut(tween(Motion.Fast), targetScale = TagArrivalScale) +
              fadeOut(tween(Motion.Fast))
          },
      ) {
        Tag(text = Res.string.app_icon_in_use, tiltDegrees = InUseTiltDegrees)
      }
    }
    Text(stringResource(icon.label), style = Theme.typography.cardTitle, textAlign = TextAlign.Center)
  }
}

// [progress] runs from 0 to 1 and is read while drawing.
private fun Modifier.ring(
  progress: State<Float>,
  shape: Shape,
  color: Color,
  width: Dp,
  gap: Dp,
): Modifier =
  drawBehind {
    val shown = progress.value
    if (shown <= 0f) return@drawBehind
    val out = (gap.toPx() + width.toPx() / 2) * shown
    val around = Size(size.width + 2 * out, size.height + 2 * out)
    translate(-out, -out) {
      drawOutline(
        outline = shape.createOutline(around, layoutDirection, this),
        color = color,
        alpha = shown.coerceIn(0f, 1f),
        style = Stroke(width.toPx()),
      )
    }
  }

private class PreviewIconTile(
  val icon: AppIcon,
  val checked: Boolean = false,
  val inUse: Boolean = false,
  val locked: Boolean = false,
)

private class IconTileProvider : PreviewParameterProvider<PreviewIconTile> {
  override val values =
    AppIcon.entries.asSequence().map { PreviewIconTile(it) } +
      sequenceOf(
        PreviewIconTile(AppIcon.Rental, checked = true, inUse = true),
        PreviewIconTile(AppIcon.Rental, checked = true),
        PreviewIconTile(AppIcon.Rental, inUse = true),
        PreviewIconTile(AppIcon.Stripes, locked = true),
        PreviewIconTile(AppIcon.Stripes, checked = true, locked = true),
      )
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun IconTilePreview(
  @PreviewParameter(IconTileProvider::class) tile: PreviewIconTile,
) {
  PreviewTheme(fillWindow = false) {
    IconTile(
      icon = tile.icon,
      checked = tile.checked,
      inUse = tile.inUse,
      locked = tile.locked,
      onClick = {},
      modifier = Modifier.padding(Theme.spacing.xl),
    )
  }
}

@LargeTextPreview
@Composable
private fun IconTileLargeTextPreview() {
  PreviewTheme(fillWindow = false) {
    IconTile(
      icon = AppIcon.Rental,
      checked = true,
      inUse = true,
      locked = false,
      onClick = {},
      modifier = Modifier.padding(Theme.spacing.xl),
    )
  }
}
