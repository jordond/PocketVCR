package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PlayerListTab
import com.pocketvcr.feature.player.ui.RemoteIndex
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private class PreviewPlayer(
  val tube: PlayerTube,
  val osd: PlayerOsd,
  val panel: DeckPanel,
)

private fun previewPlayer(
  transport: Transport,
  status: String?,
  searchRate: Float? = null,
  pending: DeckButton? = null,
  exportFraction: Float? = null,
  listTab: PlayerListTab? = null,
): PreviewPlayer {
  val loaded = transport.loaded
  val readout = if (loaded) "0:12:34" else "-:--:--"
  return PreviewPlayer(
    tube =
      PlayerTube(
        transport = transport,
        on = transport != Transport.Empty,
        loaded = loaded,
        failed = false,
        frameShown = true,
        settle = null,
        settleLength = Duration.ZERO,
        settleStartedAt = null,
        noise = pictureNoise(transport, searchRate, settle = null),
      ),
    osd =
      PlayerOsd(
        readout = { readout },
        tapeSpeed = TapeSpeed.SP,
        format = TapeFormat.Vhs,
        visible = true,
        displayAlways = false,
        speedShown = false,
        searchRate = searchRate,
        tracking = 0f,
        trackingShown = false,
      ),
    panel =
      DeckPanel(
        name = "Summer at the lake, 1994",
        sleeve = Sleeve.Teal,
        deckReadout = { readout },
        deckStatus = status,
        transport = transport,
        pending = pending,
        loaded = loaded,
        exportFraction = exportFraction,
        mechanism = restingMechanismPose(loaded),
        played = { 0.35f },
        runtime = 42.minutes,
        listTab = listTab,
        onDeckBounds = {},
      ),
  )
}

private class PlayerProvider : PreviewParameterProvider<PreviewPlayer> {
  override val values =
    sequenceOf(
      previewPlayer(Transport.Playing, status = "PLAY  SP"),
      previewPlayer(Transport.Playing, status = "PLAY  SP", listTab = PlayerListTab(number = 3, of = 5)),
      previewPlayer(Transport.FastForward, status = "INDEX 4", listTab = PlayerListTab(number = 3, of = 5)),
      previewPlayer(Transport.Paused, status = "PAUSE  SP", exportFraction = 0.4f),
      previewPlayer(Transport.Cue, status = "CUE  SP", searchRate = 5f),
      previewPlayer(Transport.Rewind, status = "REW  SP"),
      previewPlayer(Transport.Stopped, status = "STOP  SP", pending = DeckButton.Play),
      previewPlayer(Transport.Empty, status = null),
    )
}

@Composable
private fun previewRemote(player: PreviewPlayer): RemotePanel =
  RemotePanel(
    controls =
      rememberRemoteControls(
        VhsLook(),
        enabled = player.tube.loaded,
        index = RemoteIndex(number = 1, live = true),
        dispatcher = {},
      ),
    open = false,
  )

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun PortraitPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme { PreviewPortraitPlayer(player) }
}

@LargeTextPreview
@Composable
private fun PortraitPlayerLargeTextPreview() {
  PreviewTheme {
    PreviewPortraitPlayer(previewPlayer(Transport.Playing, status = "PLAY  SP"))
  }
}

// A foldable's cover screen: narrow and tall, so the television is as wide as the column and the gaps grow.
@Preview(widthDp = PreviewSizes.FoldCoverWidth, heightDp = PreviewSizes.FoldCoverHeight)
@Composable
private fun PortraitPlayerCoverScreenPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme { PreviewPortraitPlayer(player) }
}

// A foldable open: wide and not much taller, so the television narrows to fit the height.
@Preview(widthDp = PreviewSizes.UnfoldedWidth, heightDp = PreviewSizes.UnfoldedHeight)
@Composable
private fun PortraitPlayerUnfoldedPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme { PreviewPortraitPlayer(player) }
}

// A short window, which scrolls once the television would be too small.
@Preview(widthDp = PreviewSizes.PhoneShortWidth, heightDp = PreviewSizes.PhoneShortHeight)
@Composable
private fun PortraitPlayerShortPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme { PreviewPortraitPlayer(player) }
}

@Composable
private fun PreviewPieces(
  player: PreviewPlayer,
  content: @Composable (PlayerPieces) -> Unit,
) {
  content(
    rememberPlayerPieces(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      arrival = PlayerArrival.Settled,
      picture = { PreviewPlayerPicture(it) },
      dispatcher = {},
    ),
  )
}

@Composable
private fun PreviewPortraitPlayer(player: PreviewPlayer) {
  PreviewPieces(player) { pieces ->
    PortraitPlayer(
      panel = player.panel,
      remote = previewRemote(player),
      arrival = PlayerArrival.Settled,
      measured = MeasuredStance.Wide,
      onRoom = {},
      pieces = pieces,
      controls = rememberPanelAnchor(),
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun LandscapePlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme {
    PreviewPieces(player) { pieces ->
      LandscapePlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = PlayerArrival.Settled,
        pieces = pieces,
        controls = rememberPanelAnchor(),
        wide = false,
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.MediumWidth, heightDp = PreviewSizes.MediumHeight)
@Composable
private fun MediumPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme {
    PreviewPieces(player) { pieces ->
      MediumPlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = PlayerArrival.Settled,
        measured = MeasuredStance.Wide,
        onRoom = {},
        pieces = pieces,
        controls = rememberPanelAnchor(),
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.ExpandedWidth, heightDp = PreviewSizes.ExpandedHeight)
@Composable
private fun LandscapePlayerWidePreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme {
    PreviewPieces(player) { pieces ->
      LandscapePlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = PlayerArrival.Settled,
        pieces = pieces,
        controls = rememberPanelAnchor(),
        wide = true,
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = PreviewSizes.TabletopWidth, heightDp = PreviewSizes.TabletopHeight)
@Composable
private fun TabletopPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  val fold = with(LocalDensity.current) { previewTabletopFold() }
  PreviewTheme {
    Theme(window = previewTabletopWindow(fold)) {
      PreviewPieces(player) { pieces ->
        TabletopPlayer(
          tube = player.tube,
          osd = player.osd,
          panel = player.panel,
          remote = previewRemote(player),
          arrival = PlayerArrival.Settled,
          pictureAspect = 4f / 3f,
          fold = fold,
          pieces = pieces,
          controls = rememberPanelAnchor(),
          dispatcher = {},
        )
      }
    }
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun FullscreenPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewTheme {
    FullscreenPlayer(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      pictureAspect = 4f / 3f,
      controlsVisible = true,
      picture = { PreviewPlayerPicture(it) },
      dispatcher = {},
    )
  }
}
