package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.button.RoundButton
import com.pocketvcr.designsystem.kit.input.Slider
import com.pocketvcr.designsystem.kit.overlay.Sheet
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.grid.GridPreview
import com.pocketvcr.feature.library.ui.grid.PreviewFrom
import com.pocketvcr.feature.library.ui.grid.PreviewPick
import com.pocketvcr.feature.library.ui.grid.VideoGridAction
import com.pocketvcr.feature.library.ui.label.components.LabelNameField
import com.pocketvcr.feature.library.ui.label.components.SleeveSwatches
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.grid_note_cloud
import com.pocketvcr.resources.label_title
import com.pocketvcr.resources.osd_pause
import com.pocketvcr.resources.osd_play
import com.pocketvcr.resources.preview_back
import com.pocketvcr.resources.preview_close
import com.pocketvcr.resources.preview_in_cloud
import com.pocketvcr.resources.preview_name_hint
import com.pocketvcr.resources.preview_osd_of
import com.pocketvcr.resources.preview_pause
import com.pocketvcr.resources.preview_play
import com.pocketvcr.resources.preview_position
import com.pocketvcr.resources.preview_strip_cloud
import com.pocketvcr.resources.preview_tape_many
import com.pocketvcr.resources.preview_tape_one
import com.pocketvcr.resources.preview_time
import com.pocketvcr.resources.preview_title
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import com.pocketvcr.ui.hardware.television.BlueScreen
import com.pocketvcr.ui.hardware.television.OsdOverlay
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val ScreenRatio = 16f / 9f

/**
 * Plays what a tap, a selection or the system picker brought, and takes the new tape's name and
 * colour before **Tape it** makes it. The sheet keeps the last [preview] while it slides away.
 */
@Composable
internal fun PreviewSheet(
  preview: GridPreview?,
  position: () -> Duration,
  picture: @Composable (Modifier, Float?) -> Unit,
  pickPicture: suspend (PreviewPick, Int) -> ImageBitmap?,
  zone: TimeZone,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  val shown = rememberLast(preview)
  val close = { dispatcher(VideoGridAction.ClosePreview) }
  Sheet(
    visible = preview != null,
    onDismiss = close,
    header = { PreviewHeader(onClose = close) },
  ) {
    if (shown == null) return@Sheet
    val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    key(shown.opened) { PreviewBody(shown, position, picture, pickPicture, zone, keyboardUp, dispatcher) }
  }
}

@Composable
private fun PreviewHeader(onClose: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(Res.string.preview_title, modifier = Modifier.weight(1f), style = Theme.typography.title)
    IconButton(icon = Icons.Close, contentDescription = stringResource(Res.string.preview_close), onClick = onClose)
  }
}

/**
 * Lays the sheet out below its header, at most a form's width and centred on a large window. With
 * the keyboard up the picture shrinks to a strip that keeps playing.
 */
@Composable
private fun ColumnScope.PreviewBody(
  preview: GridPreview,
  position: () -> Duration,
  picture: @Composable (Modifier, Float?) -> Unit,
  pickPicture: suspend (PreviewPick, Int) -> ImageBitmap?,
  zone: TimeZone,
  keyboardUp: Boolean,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  val several = preview.picks.size > 1
  val cloudCount = preview.picks.count { it.inCloud }
  Column(
    Modifier
      .align(Alignment.CenterHorizontally)
      .widthIn(max = Theme.sizes.formMaxWidth)
      .fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
  ) {
    PreviewStage(preview, position, picture, zone, keyboardUp, dispatcher)
    if (several) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        PreviewPicks(
          picks = preview.picks,
          showing = preview.showing,
          sleeve = preview.sleeve,
          picture = pickPicture,
          onShow = { dispatcher(VideoGridAction.ShowPick(it)) },
          onRemove = { dispatcher(VideoGridAction.RemovePick(it)) },
        )
        if (cloudCount > 0) {
          Text(
            pluralStringResource(Res.plurals.grid_note_cloud, cloudCount, cloudCount),
            style = Theme.typography.caption,
            color = Theme.colors.contentMuted,
          )
        }
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      LabelNameField(
        name = preview.name,
        placeholder = preview.picks.first().dated(zone),
        onNameChange = { dispatcher(VideoGridAction.SetPreviewName(it)) },
        label = stringResource(Res.string.label_title),
      )
      Text(Res.string.preview_name_hint, style = Theme.typography.caption, color = Theme.colors.contentMuted)
    }
    SleeveSwatches(sleeve = preview.sleeve, onSleeveChange = { dispatcher(VideoGridAction.SetPreviewSleeve(it)) })
    PreviewFooter(count = preview.picks.size, dispatcher = dispatcher)
  }
}

/**
 * Shows the picture in the shape of its video, with the play row under it. With the keyboard up the
 * same picture shrinks into a strip beside the video's date and length, and the play row folds away,
 * so the picture moves between the two and its surface is never rebuilt.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PreviewStage(
  preview: GridPreview,
  position: () -> Duration,
  picture: @Composable (Modifier, Float?) -> Unit,
  zone: TimeZone,
  keyboardUp: Boolean,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  val reduced = LocalReducedMotion.current
  // animateBounds eases the picture from one pick's shape to the next.
  val aspect = preview.shown.aspect ?: ScreenRatio
  val bounds = BoundsTransform { _, _ -> if (reduced) snap() else tween(Motion.Base, easing = Motion.EaseOut) }
  val fold = if (reduced) snap<IntSize>() else tween(Motion.Base, easing = Motion.EaseOut)
  val fade = if (reduced) snap<Float>() else tween(Motion.Base, easing = Motion.EaseOut)
  LookaheadScope {
    Column {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(if (keyboardUp) Modifier else Modifier.weight(1f), contentAlignment = Alignment.Center) {
          PreviewScreen(
            preview = preview,
            picture = picture,
            compact = keyboardUp,
            modifier =
              Modifier.animateBounds(
                lookaheadScope = this@LookaheadScope,
                modifier =
                  if (keyboardUp) {
                    Modifier.height(Theme.sizes.previewStrip).aspectRatio(aspect)
                  } else {
                    Modifier.heightIn(max = Theme.sizes.previewPictureMax).aspectRatio(aspect)
                  },
                boundsTransform = bounds,
              ),
          )
        }
        AnimatedVisibility(
          visible = keyboardUp,
          modifier = if (keyboardUp) Modifier.weight(1f) else Modifier,
          // Folds sideways as it fades, so it never holds width the picture is growing into.
          enter = expandHorizontally(fold) + fadeIn(fade),
          exit = shrinkHorizontally(fold) + fadeOut(fade),
        ) {
          StripFacts(preview.shown, zone, Modifier.padding(start = Theme.spacing.sm))
        }
      }
      AnimatedVisibility(
        visible = !keyboardUp,
        enter = expandVertically(fold) + fadeIn(fade),
        exit = shrinkVertically(fold) + fadeOut(fade),
      ) {
        PlayRow(preview, position, dispatcher, Modifier.padding(top = Theme.spacing.md))
      }
    }
  }
}

@Composable
private fun PreviewScreen(
  preview: GridPreview,
  picture: @Composable (Modifier, Float?) -> Unit,
  compact: Boolean,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.sm
  val pick = preview.shown
  val state = stringResource(if (preview.playing) Res.string.osd_play else Res.string.osd_pause)
  val osd =
    if (preview.picks.size > 1) {
      stringResource(Res.string.preview_osd_of, state, preview.showing + 1, preview.picks.size)
    } else {
      state
    }
  Box(
    modifier
      .clip(shape)
      .border(Theme.borders.regular, Theme.colors.outline, shape),
    contentAlignment = Alignment.Center,
  ) {
    BlueScreen(Modifier.matchParentSize())
    when {
      pick.inCloud && compact -> Icon(Icons.Cloud, tint = Theme.colors.surface)
      pick.inCloud -> CloudNote()
      else -> picture(Modifier.matchParentSize(), pick.aspect)
    }
    if (!compact) {
      // Sized as a 16:9 screen as wide as the picture, so a tall picture does not set its text too big.
      OsdOverlay(
        modifier =
          Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .aspectRatio(ScreenRatio)
            .clearAndSetSemantics { },
        topLeft = osd,
      )
    }
  }
}

@Composable
private fun CloudNote() {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Icon(Icons.Cloud, tint = Theme.colors.surface)
    Text(Res.string.preview_in_cloud, style = Theme.typography.label, color = Theme.colors.surface)
  }
}

@Composable
private fun PlayRow(
  preview: GridPreview,
  position: () -> Duration,
  dispatcher: Dispatcher<VideoGridAction>,
  modifier: Modifier = Modifier,
) {
  val pick = preview.shown
  Row(
    modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    RoundButton(
      icon = if (preview.playing) Icons.Pause else Icons.Play,
      contentDescription = stringResource(if (preview.playing) Res.string.preview_pause else Res.string.preview_play),
      onClick = { dispatcher(VideoGridAction.TogglePreviewPlay) },
      fill = Theme.colors.highlight,
      enabled = preview.picks.any { !it.inCloud },
    )
    if (preview.picks.size > 1) {
      PickStripe(
        picks = preview.picks,
        showing = preview.showing,
        sleeve = preview.sleeve,
        position = position,
        onSeek = { index, at -> dispatcher(VideoGridAction.ShowPick(index, at)) },
        modifier = Modifier.weight(1f),
      )
    } else {
      val length = pick.length ?: Duration.ZERO
      Slider(
        value = position().inWholeMilliseconds.toFloat(),
        onValueChange = { dispatcher(VideoGridAction.SeekPreview(it.toLong().milliseconds)) },
        modifier = Modifier.weight(1f),
        enabled = !pick.inCloud && length > Duration.ZERO,
        valueRange = 0f..length.inWholeMilliseconds.toFloat().coerceAtLeast(1f),
        contentDescription = stringResource(Res.string.preview_position),
      )
    }
    Text(
      stringResource(Res.string.preview_time, preview.elapsed(position()).clock(), preview.total.clock()),
      style = Theme.typography.caption,
      color = Theme.colors.contentMuted,
    )
  }
}

@Composable
private fun StripFacts(
  pick: PreviewPick,
  zone: TimeZone,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(pick.dated(zone), style = Theme.typography.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    val length = pick.length?.tapeLength().orEmpty()
    Text(
      if (pick.inCloud) stringResource(Res.string.preview_strip_cloud, length) else length,
      style = Theme.typography.caption,
      color = Theme.colors.contentMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun PreviewFooter(
  count: Int,
  dispatcher: Dispatcher<VideoGridAction>,
) {
  Row(
    modifier = Modifier.padding(end = Theme.elevation.sm, bottom = Theme.elevation.sm),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    Button(
      text = Res.string.preview_back,
      onClick = { dispatcher(VideoGridAction.ClosePreview) },
      variant = ButtonVariant.Outline,
    )
    Button(
      onClick = { dispatcher(VideoGridAction.TapePreview) },
      modifier = Modifier.weight(1f),
      size = ButtonSize.Large,
      leadingIcon = Icons.Cassette,
    ) {
      Text(
        if (count > 1) {
          pluralStringResource(Res.plurals.preview_tape_many, count, count)
        } else {
          stringResource(Res.string.preview_tape_one)
        },
      )
    }
  }
}

// A tape is dated from its first video, and one with no recorded date when it is taped, which is now.
@Composable
private fun PreviewPick.dated(zone: TimeZone): String =
  remember(shotAt, zone) { (shotAt ?: Clock.System.now()).toTapeDate(zone) }.date()

private val GridPreview.total: Duration
  get() = picks.fold(Duration.ZERO) { sum, pick -> sum + (pick.length ?: Duration.ZERO) }

private fun GridPreview.elapsed(position: Duration): Duration =
  picks.take(showing).fold(Duration.ZERO) { sum, pick -> sum + (pick.length ?: Duration.ZERO) } + position

private class PreviewSheetSample(
  val picks: Int,
  val cloud: Boolean = false,
  val keyboardUp: Boolean = false,
  val aspect: Float = 16f / 9f,
)

private class PreviewSheetProvider : PreviewParameterProvider<PreviewSheetSample> {
  override val values =
    sequenceOf(
      PreviewSheetSample(picks = 1),
      PreviewSheetSample(picks = 3),
      PreviewSheetSample(picks = 3, cloud = true),
      PreviewSheetSample(picks = 1, keyboardUp = true),
      PreviewSheetSample(picks = 1, aspect = 9f / 16f),
      PreviewSheetSample(picks = 1, keyboardUp = true, aspect = 9f / 16f),
    )
}

private fun samplePreview(sample: PreviewSheetSample): GridPreview {
  val shot = Instant.parse("2024-08-14T18:00:00Z")
  val picks =
    List(sample.picks) { index ->
      PreviewPick(
        ref = VideoRef.Uri("content://videos/$index"),
        id = DeviceVideoId("v$index"),
        length = (1.minutes + 48.seconds) / (index + 1),
        shotAt = shot + (index * 24).hours,
        inCloud = sample.cloud && index == 1,
        aspect = sample.aspect,
      )
    }
  return GridPreview(picks, PreviewFrom.Selection, sleeve = Sleeve.Teal, showing = 0, name = "")
}

@Composable
private fun PreviewSheetSampleBody(sample: PreviewSheetSample) {
  PreviewTheme(fillWindow = false) {
    Column(
      Modifier
        .fillMaxWidth()
        .background(Theme.colors.surface)
        .padding(Theme.spacing.screenSide),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
      PreviewHeader(onClose = {})
      PreviewBody(
        preview = samplePreview(sample),
        position = { 12.seconds },
        picture = { modifier, _ -> Box(modifier) },
        pickPicture = { _, _ -> null },
        zone = TimeZone.UTC,
        keyboardUp = sample.keyboardUp,
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun PreviewSheetPreview(
  @PreviewParameter(PreviewSheetProvider::class) sample: PreviewSheetSample,
) = PreviewSheetSampleBody(sample)

@LargeTextPreview
@Composable
private fun PreviewSheetLargeTextPreview() = PreviewSheetSampleBody(PreviewSheetSample(picks = 3))

@Preview(widthDp = PreviewSizes.ExpandedWidth)
@Composable
private fun PreviewSheetWidePreview() = PreviewSheetSampleBody(PreviewSheetSample(picks = 3))
