package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.dashedOutline
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.PreviewPick
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.preview_remove_pick
import com.pocketvcr.resources.preview_show_pick
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.sleeve.color
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

// A short pick keeps a piece of the stripe wide enough to see and tap.
private const val LeastShare = 0.06f
private const val Columns = 3
private const val ThumbnailRatio = 4f / 3f
private val NumberSize = 24.dp
private val RemoveSize = 28.dp
private val ColourBar = 6.dp

/**
 * Colours pick [index] as the tape's videos are: the first takes the tape's sleeve, the rest follow in
 * sleeve order.
 */
internal fun pickColor(
  sleeve: Sleeve,
  index: Int,
): Color = Sleeve.entries[(sleeve.ordinal + index) % Sleeve.entries.size].color.fill

/**
 * Shows the picks as one stripe, a piece each, sized by length. The piece of the shown pick fills up
 * to [position], and a tap on a piece plays that pick from where it was tapped. A pick only in
 * iCloud is an empty dashed piece.
 */
@Composable
internal fun PickStripe(
  picks: List<PreviewPick>,
  showing: Int,
  sleeve: Sleeve,
  position: () -> Duration,
  onSeek: (index: Int, at: Duration) -> Unit,
  modifier: Modifier = Modifier,
) {
  val shares = remember(picks) { stripeShares(picks) }
  val shape = Theme.shapes.pill
  Row(
    modifier
      .height(Theme.sizes.sliderTrack)
      .clip(shape)
      .background(Theme.colors.surface, shape)
      .border(Theme.borders.regular, Theme.colors.outline, shape),
  ) {
    picks.forEachIndexed { index, pick ->
      val color = pickColor(sleeve, index)
      val length = pick.length ?: Duration.ZERO
      val description = stringResource(Res.string.preview_show_pick, index + 1, length.tapeLength())
      Box(
        Modifier
          .weight(shares[index])
          .fillMaxHeight()
          .then(
            if (pick.inCloud) {
              Modifier.dashedOutline(Theme.borders.thin, Theme.colors.outline, Theme.shapes.xs, Theme.sizes.dashLength)
            } else {
              Modifier.background(color.copy(alpha = UnplayedAlpha))
            },
          ).pointerInput(index, length) {
            detectTapGestures { tap -> onSeek(index, length * (tap.x / size.width.toDouble())) }
          }.semantics {
            contentDescription = description
            onClick {
              onSeek(index, Duration.ZERO)
              true
            }
          },
      ) {
        if (!pick.inCloud) {
          val played =
            when {
              index < showing -> 1f
              index > showing || length <= Duration.ZERO -> 0f
              else -> (position() / length).toFloat().coerceIn(0f, 1f)
            }
          Box(Modifier.fillMaxHeight().fillMaxWidth(played).background(color))
        }
      }
    }
  }
}

private const val UnplayedAlpha = 0.35f

private fun stripeShares(picks: List<PreviewPick>): List<Float> {
  val total = picks.sumOf { (it.length ?: Duration.ZERO).inWholeMilliseconds }.toFloat()
  if (total <= 0f) return picks.map { 1f }
  return picks.map { maxOf((it.length ?: Duration.ZERO).inWholeMilliseconds / total, LeastShare) }
}

/**
 * Numbers the picks in play order, three to a row's width, scrolling past three. A tap on one plays
 * it, and its button takes it off. The last pick has no button.
 */
@Composable
internal fun PreviewPicks(
  picks: List<PreviewPick>,
  showing: Int,
  sleeve: Sleeve,
  picture: suspend (PreviewPick, Int) -> ImageBitmap?,
  onShow: (Int) -> Unit,
  onRemove: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val gap = Theme.spacing.sm
    val width = (maxWidth - gap * (Columns - 1)) / Columns
    val px = with(LocalDensity.current) { width.roundToPx() }
    Row(
      Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
      picks.forEachIndexed { index, pick ->
        PickThumbnail(
          pick = pick,
          number = index + 1,
          shown = index == showing,
          color = pickColor(sleeve, index),
          picture = picture,
          sizePx = px,
          removable = picks.size > 1,
          onShow = { onShow(index) },
          onRemove = { onRemove(index) },
          modifier = Modifier.width(width),
        )
      }
    }
  }
}

@Composable
private fun PickThumbnail(
  pick: PreviewPick,
  number: Int,
  shown: Boolean,
  color: Color,
  picture: suspend (PreviewPick, Int) -> ImageBitmap?,
  sizePx: Int,
  removable: Boolean,
  onShow: () -> Unit,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val image by produceState<ImageBitmap?>(null, pick.ref, sizePx) { value = picture(pick, sizePx) }
  val shape = Theme.shapes.sm
  val length = pick.length?.tapeLength().orEmpty()
  val description = stringResource(Res.string.preview_show_pick, number, length)
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Box(
      Modifier
        .fillMaxWidth()
        .aspectRatio(ThumbnailRatio)
        .then(
          if (shown) {
            Modifier
              .border(Theme.borders.regular, Theme.colors.focusRing, shape)
              .padding(Theme.borders.regular)
          } else {
            Modifier
          },
        ).clip(shape)
        .background(Theme.colors.outline, shape)
        .border(Theme.borders.regular, Theme.colors.outline, shape)
        .clickable(role = Role.Button, onClick = onShow)
        .semantics { contentDescription = description },
    ) {
      image?.let {
        Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
      }
      if (pick.inCloud) {
        Icon(
          Icons.Cloud,
          modifier = Modifier.align(Alignment.Center),
          tint = Theme.colors.surface,
          size = Theme.sizes.iconSmall,
        )
      }
      Box(
        Modifier
          .align(Alignment.TopStart)
          .padding(Theme.spacing.xxs)
          .size(NumberSize)
          .clip(Theme.shapes.circle)
          .background(Theme.colors.surface, Theme.shapes.circle)
          .border(Theme.borders.thin, Theme.colors.outline, Theme.shapes.circle)
          .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
      ) {
        Text(number.toString(), style = Theme.typography.caption, color = Theme.colors.content)
      }
      Box(
        Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .height(ColourBar)
          .background(color),
      )
      if (removable) {
        RemoveButton(number, onRemove, Modifier.align(Alignment.TopEnd))
      }
    }
    Text(
      length,
      style = Theme.typography.caption,
      color = Theme.colors.contentMuted,
      modifier = Modifier.clearAndSetSemantics { },
    )
  }
}

// Draws a small button and keeps the full touch target around it.
@Composable
private fun RemoveButton(
  number: Int,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val description = stringResource(Res.string.preview_remove_pick, number)
  Box(
    modifier
      .size(Theme.sizes.touchTarget)
      .clickable(role = Role.Button, onClick = onRemove)
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier
        .size(RemoveSize)
        .clip(Theme.shapes.circle)
        .background(Theme.colors.surface, Theme.shapes.circle)
        .border(Theme.borders.thin, Theme.colors.outline, Theme.shapes.circle),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Close, size = Theme.sizes.iconSmall / 2 + Theme.spacing.xxs)
    }
  }
}
