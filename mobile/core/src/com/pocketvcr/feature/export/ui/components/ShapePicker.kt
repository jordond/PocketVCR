package com.pocketvcr.feature.export.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.copy.label
import org.jetbrains.compose.resources.stringResource

private val GlyphWidth = 28.dp
private val GlyphHeight = 22.dp
private val GlyphCorner = 2.dp
private val GlyphDash = 3.dp

/**
 * Draws each shape as a small rectangle in its ratio over its name. [own] is the ratio of the shape that leaves the
 * picture alone, which is drawn dashed: it is whatever the tape's video is.
 */
@Composable
internal fun ShapePicker(
  value: PictureShape,
  onValueChange: (PictureShape) -> Unit,
  own: Float,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    PictureShape.entries.forEach { shape ->
      ShapeCell(
        shape = shape,
        aspect = shape.crop?.aspect ?: own,
        picked = shape == value,
        onClick = { onValueChange(shape) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun ShapeCell(
  shape: PictureShape,
  aspect: Float,
  picked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val cell = Theme.shapes.sm
  val fill by animateColorAsState(
    targetValue = if (picked) colors.primary else Color.Transparent,
    animationSpec = tween(Motion.Base, easing = Motion.EaseOut),
    label = "ShapeCellFill",
  )
  val content = if (picked) colors.onPrimary else colors.content
  Column(
    modifier =
      modifier
        .heightIn(min = Theme.sizes.shapeCell)
        .clip(cell)
        .background(fill)
        .border(Theme.borders.regular, colors.outline, cell)
        .selectable(selected = picked, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = Theme.spacing.xxs, vertical = Theme.spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(Modifier.size(GlyphWidth, GlyphHeight), contentAlignment = Alignment.Center) {
      val (width, height) = glyphSize(aspect)
      Box(
        Modifier
          .size(width, height)
          .then(
            if (shape.crop == null) {
              Modifier.dashedOutline(Theme.borders.thin, content, RoundedGlyph, GlyphDash)
            } else {
              Modifier.border(Theme.borders.thin, content, RoundedGlyph)
            },
          ),
      )
    }
    Text(
      text = stringResource(shape.label),
      color = content,
      style = Theme.typography.caption,
      overflow = TextOverflow.Ellipsis,
      maxLines = 1,
    )
  }
}

private val RoundedGlyph = RoundedCornerShape(GlyphCorner)

// As large as fits the glyph's box.
private fun glyphSize(aspect: Float): Pair<Dp, Dp> {
  val height = GlyphWidth / aspect
  return if (height > GlyphHeight) GlyphHeight * aspect to GlyphHeight else GlyphWidth to height
}

private class ShapeProvider : PreviewParameterProvider<PictureShape> {
  override val values = PictureShape.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ShapePickerPreview(
  @PreviewParameter(ShapeProvider::class) shape: PictureShape,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    var value by remember { mutableStateOf(shape) }
    ShapePicker(value = value, onValueChange = { value = it }, own = 16f / 9f)
  }
}

@LargeTextPreview
@Composable
private fun ShapePickerLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    // A tall video, so the shape that leaves it alone is drawn standing.
    ShapePicker(
      value = PictureShape.Original,
      onValueChange = {},
      own = 9f / 16f,
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}
