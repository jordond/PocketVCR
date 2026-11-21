package com.pocketvcr.feature.deck.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.PlayerListTab
import com.pocketvcr.feature.deck.ui.RemoteIndex
import com.pocketvcr.feature.deck.ui.activeButton
import com.pocketvcr.feature.deck.ui.transportButton
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_exit_fullscreen
import com.pocketvcr.resources.action_picture_controls
import com.pocketvcr.resources.action_remote
import com.pocketvcr.resources.player_export
import com.pocketvcr.resources.player_list_description
import com.pocketvcr.resources.player_list_tab
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckList
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.Remote
import com.pocketvcr.ui.components.RemoteControls
import com.pocketvcr.ui.components.TelevisionStance
import com.pocketvcr.ui.components.TransportBar
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.rememberPanelAnchor
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.locals.WindowPosture
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private class PreviewPlayer(
  val tube: Tube,
  val osd: Osd,
  val panel: Panel,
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
      Tube(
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
      Osd(
        readout = readout,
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
      Panel(
        name = "Summer at the lake, 1994",
        sleeve = Sleeve.Teal,
        deckReadout = readout,
        deckStatus = status,
        transport = transport,
        pending = pending,
        loaded = loaded,
        exportFraction = exportFraction,
        mechanism = restingDeckMechanism(loaded),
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

@Composable
private fun PreviewLayoutPicture(modifier: Modifier) {
  Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))))
}

@Preview
@Composable
private fun PortraitPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewPortraitPlayer(player)
}

/** A foldable's cover screen: narrow and tall, so the television is as wide as the column and the gaps grow. */
@Preview(widthDp = 411, heightDp = 960)
@Composable
private fun PortraitPlayerCoverScreenPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewPortraitPlayer(player)
}

/** A foldable open: wide and not much taller, so the television narrows to fit the height. */
@Preview(widthDp = 737, heightDp = 820)
@Composable
private fun PortraitPlayerUnfoldedPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewPortraitPlayer(player)
}

/** A short window, which scrolls once the television would be too small. */
@Preview(widthDp = 360, heightDp = 560)
@Composable
private fun PortraitPlayerShortPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  PreviewPortraitPlayer(player)
}

@Composable
private fun PreviewParts(
  player: PreviewPlayer,
  content: @Composable (PlayerParts) -> Unit,
) {
  content(
    rememberPlayerParts(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      arrival = Arrival.Settled,
      picture = { PreviewLayoutPicture(it) },
      dispatcher = {},
    ),
  )
}

@Composable
private fun PreviewPortraitPlayer(player: PreviewPlayer) {
  Theme {
    PreviewParts(player) { parts ->
      PortraitPlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = Arrival.Settled,
        stance = TelevisionStance.Wide,
        onRoom = {},
        parts = parts,
        controls = rememberPanelAnchor(),
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun LandscapePlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme {
    PreviewParts(player) { parts ->
      LandscapePlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = Arrival.Settled,
        parts = parts,
        controls = rememberPanelAnchor(),
        wide = false,
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun MediumPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme(window = WindowClass.of(widthDp = 820f, heightDp = 1180f)) {
    PreviewParts(player) { parts ->
      MediumPlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = Arrival.Settled,
        stance = TelevisionStance.Wide,
        onRoom = {},
        parts = parts,
        controls = rememberPanelAnchor(),
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun ExpandedPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme(window = WindowClass.of(widthDp = 1280f, heightDp = 800f)) {
    PreviewParts(player) { parts ->
      LandscapePlayer(
        panel = player.panel,
        remote = previewRemote(player),
        arrival = Arrival.Settled,
        parts = parts,
        controls = rememberPanelAnchor(),
        wide = true,
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 841, heightDp = 701)
@Composable
private fun TabletopPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  val fold = with(LocalDensity.current) { Rect(0f, 342.dp.toPx(), 841.dp.toPx(), 359.dp.toPx()) }
  Theme(window = WindowClass.of(widthDp = 841f, heightDp = 701f, posture = WindowPosture.Tabletop, fold = fold)) {
    PreviewParts(player) { parts ->
      TabletopPlayer(
        tube = player.tube,
        osd = player.osd,
        panel = player.panel,
        remote = previewRemote(player),
        arrival = Arrival.Settled,
        pictureAspect = 4f / 3f,
        fold = fold,
        parts = parts,
        controls = rememberPanelAnchor(),
        dispatcher = {},
      )
    }
  }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun FullscreenPlayerPreview(
  @PreviewParameter(PlayerProvider::class) player: PreviewPlayer,
) {
  Theme {
    FullscreenPlayer(
      tube = player.tube,
      osd = player.osd,
      panel = player.panel,
      pictureAspect = 4f / 3f,
      controlsVisible = true,
      picture = { PreviewLayoutPicture(it) },
      dispatcher = {},
    )
  }
}
