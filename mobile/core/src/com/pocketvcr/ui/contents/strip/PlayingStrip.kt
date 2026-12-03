package com.pocketvcr.ui.contents.strip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_order_mark
import com.pocketvcr.resources.contents_sheet_choose
import com.pocketvcr.ui.contents.ContentsEntry
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * Shows the tape being played as a strip to look along: a ruler, the tape's path and one block for each video, as
 * wide as it is long. A line rides on the tape at [at], the place being played, and the video at [playing] is ringed.
 * The strip opens with that place at its middle and goes back there when another video starts. Sliding the strip
 * winds nothing: a tap on a block calls [onChoose].
 */
@Composable
internal fun PlayingStrip(
  rows: List<ContentsEntry>,
  pictures: Map<PartId, ImageBitmap>,
  playing: PartId?,
  at: () -> Duration,
  state: TapeStripState,
  onChoose: (PartId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val ring = Theme.sizes.pickedRing
  val thin = Theme.borders.thin
  val mark = Theme.borders.bold
  val gap = Theme.spacing.xxs
  val density = LocalDensity.current
  val reduced = LocalReducedMotion.current
  val scope = rememberCoroutineScope()
  val total = rows.filter { it.plays }.fold(Duration.ZERO) { sum, entry -> sum + entry.length }

  BoxWithConstraints(modifier.fillMaxWidth()) {
    val layout = rememberStripLayout(rows, maxWidth)
    val half = maxWidth / 2
    val wide = with(density) { maxWidth.toPx() }
    val extent = with(density) { layout.places.extent.toDp() }

    LaunchedEffect(layout, wide, playing) {
      state.places = layout.places
      state.viewport = wide
      state.seek(at(), animate = false)
    }

    Column(
      modifier = Modifier.horizontalScroll(state.scroll).padding(horizontal = half).width(extent),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      StripRuler(layout, total) { time -> scope.launch { state.seek(time, animate = !reduced) } }
      Box(
        Modifier
          .drawWithContent {
            drawContent()
            if (total <= Duration.ZERO) return@drawWithContent
            val left = layout.places.xAt(at().coerceIn(Duration.ZERO, total)) - mark.toPx() / 2
            drawRect(
              colors.outline,
              Offset(left - thin.toPx() / 2, 0f),
              Size(mark.toPx() + thin.toPx(), size.height),
            )
            drawRect(colors.primary, Offset(left, 0f), Size(mark.toPx(), size.height))
          }.tapePath(reach = half),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          rows.forEachIndexed { index, entry ->
            key(entry.id) {
              val number = entry.number ?: (index + 1)
              val label = stringResource(Res.string.contents_order_mark, number)
              val choose = stringResource(Res.string.contents_sheet_choose, number)
              val ringed = entry.id == playing
              Box(
                Modifier
                  .drawWithContent {
                    drawContent()
                    if (ringed) drawPickedRing(colors.highlight, colors.outline, ring.toPx(), thin.toPx())
                  }.then(
                    if (entry.plays) {
                      Modifier.clickable(onClickLabel = choose, role = Role.Button) { onChoose(entry.id) }
                    } else {
                      Modifier
                    },
                  ).semantics {
                    contentDescription = label
                    selected = ringed
                  },
              ) {
                StripBlock(entry, pictures[entry.id], with(density) { layout.places[index].width.toDp() })
              }
            }
          }
        }
      }
    }
  }
}
