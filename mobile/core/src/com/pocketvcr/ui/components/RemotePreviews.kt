package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.ui.theme.Theme

private const val PreviewTracking = 0f
private const val PreviewWear = 0.7f
private const val PreviewVideo = 3
private const val PhoneWidth = 360

/** A deck's remote, for a tape of several videos or a tape of one. */
private class PreviewRemote(
  val style: DeckStyle,
  val live: Boolean,
)

private class RemoteProvider : PreviewParameterProvider<PreviewRemote> {
  override val values =
    DeckStyle.entries.asSequence().flatMap { style ->
      sequenceOf(PreviewRemote(style, live = true), PreviewRemote(style, live = false))
    }
}

/** Each deck's remote at the width it has on a larger phone. */
@Preview
@Composable
private fun RemotePreview(
  @PreviewParameter(RemoteProvider::class) remote: PreviewRemote,
) {
  Theme {
    PreviewRemoteView(
      remote,
      Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).width(Theme.sizes.remoteWidth),
    )
  }
}

/** On a 360 dp phone the remote has the screen's width less its side padding, and the foot's word wraps at the larger text sizes. */
@Preview(name = "360 dp, text 1.3", widthDp = PhoneWidth, fontScale = 1.3f)
@Preview(name = "360 dp, text 1.5", widthDp = PhoneWidth, fontScale = 1.5f)
@Composable
private fun RemotePhonePreview(
  @PreviewParameter(RemoteProvider::class) remote: PreviewRemote,
) {
  Theme {
    PreviewRemoteView(
      remote,
      Modifier
        .background(
          Theme.colors.ground,
        ).padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
    )
  }
}

@Composable
private fun PreviewRemoteView(
  remote: PreviewRemote,
  modifier: Modifier,
) {
  CompositionLocalProvider(LocalHardwareSet provides remote.style.hardware) {
    Remote(
      controls =
        RemoteControls(
          tracking = PreviewTracking,
          wear = PreviewWear,
          tapeSpeed = TapeSpeed.SP,
          onTracking = {},
          onWear = {},
          onTapeSpeed = {},
          onReset = {},
          onIndexBack = {},
          onIndexForward = {},
          indexNumber = PreviewVideo,
          indexLive = remote.live,
        ),
      modifier = modifier,
    )
  }
}
