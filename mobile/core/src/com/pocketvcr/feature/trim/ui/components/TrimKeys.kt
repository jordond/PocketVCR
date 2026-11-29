package com.pocketvcr.feature.trim.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.feature.trim.ui.TrimAction
import com.pocketvcr.feature.trim.ui.TrimWay
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_pause
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.trim_key_back_frame
import com.pocketvcr.resources.trim_key_forward
import com.pocketvcr.resources.trim_key_in_mark
import com.pocketvcr.resources.trim_key_in_word
import com.pocketvcr.resources.trim_key_on_frame
import com.pocketvcr.resources.trim_key_out_mark
import com.pocketvcr.resources.trim_key_out_word
import com.pocketvcr.resources.trim_key_preview_mark
import com.pocketvcr.resources.trim_key_preview_word
import com.pocketvcr.resources.trim_key_rewind
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.hardware.HardwareKey
import com.pocketvcr.ui.hardware.KeyHoldEffect
import com.pocketvcr.ui.hardware.KeyHoldTracker
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.LocalKeySkin
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TrimKeys(
  playing: Boolean,
  previewing: Boolean,
  enabled: Boolean,
  oneRow: Boolean,
  dispatcher: Dispatcher<TrimAction>,
  modifier: Modifier = Modifier,
) {
  val deck = LocalHardwareSet.current.deck
  CompositionLocalProvider(LocalKeySkin provides deck.keys) {
    Surface(
      modifier.fillMaxWidth(),
      shape = Theme.shapes.sm,
      color = deck.face,
      borderColor = Ground.Night.colors.shadow,
    ) {
      val transport: @Composable RowScope.() -> Unit = { TransportKeys(playing, enabled, dispatcher) }
      val marks: @Composable RowScope.() -> Unit = { MarkKeys(previewing, enabled, dispatcher) }
      if (oneRow) {
        KeyRow(Modifier.padding(Theme.spacing.xs)) {
          transport()
          marks()
        }
      } else {
        Column(Modifier.padding(Theme.spacing.xs), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          KeyRow(content = transport)
          KeyRow(content = marks)
        }
      }
    }
  }
}

@Composable
private fun KeyRow(
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) {
  Row(
    modifier.fillMaxWidth().height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    content = content,
  )
}

@Composable
private fun RowScope.TransportKeys(
  playing: Boolean,
  enabled: Boolean,
  dispatcher: Dispatcher<TrimAction>,
) {
  val backWord = stringResource(if (playing) Res.string.trim_key_rewind else Res.string.trim_key_back_frame)
  val onWord = stringResource(if (playing) Res.string.trim_key_forward else Res.string.trim_key_on_frame)
  OuterKey(
    icon = if (playing) Icons.Rewind else Icons.StepBack,
    word = backWord,
    way = TrimWay.Back,
    playing = playing,
    enabled = enabled,
    dispatcher = dispatcher,
  )
  val play = stringResource(if (playing) Res.string.action_pause else Res.string.action_play)
  HardwareKey(
    icon = if (playing) Icons.Pause else Icons.Play,
    contentDescription = null,
    label = play,
    onClick = { dispatcher(TrimAction.PlayPause) },
    modifier = keyModifier(),
    latched = playing,
    dead = !enabled,
    skin = LocalHardwareSet.current.deck.playKeys,
  )
  OuterKey(
    icon = if (playing) Icons.FastForward else Icons.StepForward,
    word = onWord,
    way = TrimWay.On,
    playing = playing,
    enabled = enabled,
    dispatcher = dispatcher,
  )
}

@Composable
private fun RowScope.OuterKey(
  icon: ImageVector,
  word: String,
  way: TrimWay,
  playing: Boolean,
  enabled: Boolean,
  dispatcher: Dispatcher<TrimAction>,
) {
  val source = remember { MutableInteractionSource() }
  val hold = remember { KeyHoldTracker() }
  val searching by rememberUpdatedState(playing)
  KeyHoldEffect(source, hold) { held -> if (searching || !held) dispatcher(TrimAction.Search(way, held)) }
  HardwareKey(
    icon = icon,
    contentDescription = null,
    label = word,
    onClick = { if (!hold.consumeClick()) dispatcher(TrimAction.Outer(way)) },
    modifier = keyModifier(),
    dead = !enabled,
    interactionSource = source,
  )
}

@Composable
private fun RowScope.MarkKeys(
  previewing: Boolean,
  enabled: Boolean,
  dispatcher: Dispatcher<TrimAction>,
) {
  MarkKey(
    mark = stringResource(Res.string.trim_key_in_mark),
    word = stringResource(Res.string.trim_key_in_word),
    enabled = enabled,
    tag = TestTags.TrimKeyStart,
    onClick = { dispatcher(TrimAction.StampStart) },
  )
  MarkKey(
    mark = stringResource(Res.string.trim_key_out_mark),
    word = stringResource(Res.string.trim_key_out_word),
    enabled = enabled,
    tag = TestTags.TrimKeyEnd,
    onClick = { dispatcher(TrimAction.StampEnd) },
  )
  MarkKey(
    mark = stringResource(Res.string.trim_key_preview_mark),
    word = stringResource(Res.string.trim_key_preview_word),
    enabled = enabled,
    latched = previewing,
    onClick = { dispatcher(TrimAction.Preview) },
  )
}

@Composable
private fun RowScope.MarkKey(
  mark: String,
  word: String,
  enabled: Boolean,
  onClick: () -> Unit,
  latched: Boolean = false,
  tag: String? = null,
) {
  HardwareKey(
    text = mark,
    label = word,
    onClick = onClick,
    modifier = keyModifier().then(if (tag != null) Modifier.testTag(tag) else Modifier),
    latched = latched,
    dead = !enabled,
  )
}

@Composable
private fun RowScope.keyModifier(): Modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = Theme.sizes.trimKey)

private class PreviewTrimKeys(
  val playing: Boolean = false,
  val previewing: Boolean = false,
  val enabled: Boolean = true,
)

private class TrimKeysProvider : PreviewParameterProvider<PreviewTrimKeys> {
  override val values =
    sequenceOf(PreviewTrimKeys(), PreviewTrimKeys(playing = true, previewing = true), PreviewTrimKeys(enabled = false))
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TrimKeysPreview(
  @PreviewParameter(TrimKeysProvider::class) keys: PreviewTrimKeys,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TrimKeys(keys.playing, keys.previewing, keys.enabled, oneRow = false, dispatcher = {
    })
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth)
@Composable
private fun TrimKeysOneRowPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    TrimKeys(playing = false, previewing = false, enabled = true, oneRow = true, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun TrimKeysLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TrimKeys(playing = false, previewing = false, enabled = true, oneRow = false, dispatcher = {})
  }
}
