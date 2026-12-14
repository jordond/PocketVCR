package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.components.DeckPanel
import com.pocketvcr.feature.player.ui.components.PlayerArrival
import com.pocketvcr.feature.player.ui.components.PlayerOsd
import com.pocketvcr.feature.player.ui.components.PlayerTube
import com.pocketvcr.feature.player.ui.components.PreviewPlayerPicture
import com.pocketvcr.feature.player.ui.components.pictureNoise
import com.pocketvcr.feature.player.ui.components.previewTabletopFold
import com.pocketvcr.feature.player.ui.components.previewTabletopWindow
import com.pocketvcr.feature.player.ui.components.restingMechanismPose
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.takeover.TakeoverStage
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private class PreviewPlayerScreen(
  val transport: Transport,
  val status: String?,
  val takeover: TakeoverStage? = null,
  val wait: PlayerWait? = null,
  val failure: MediaError? = null,
  val fullscreen: Boolean = false,
  val pictureControls: Boolean = false,
  val remote: Boolean = false,
) {
  val loaded = transport.loaded
  val readout = if (loaded) "0:12:34" else "-:--:--"

  val tube =
    PlayerTube(
      transport = transport,
      on = transport != Transport.Empty || failure != null,
      loaded = loaded,
      failed = failure != null,
      frameShown = true,
      settle = null,
      settleLength = Duration.ZERO,
      settleStartedAt = null,
      noise = pictureNoise(transport, searchRate = null, settle = null),
    )

  val osd =
    PlayerOsd(
      readout = { readout },
      tapeSpeed = TapeSpeed.SP,
      format = TapeFormat.Vhs,
      visible = true,
      displayAlways = false,
      speedShown = false,
      searchRate = null,
      indexing = null,
      tracking = 0f,
      trackingShown = false,
    )

  val panel =
    DeckPanel(
      name = "Summer at the lake, 1994",
      sleeve = Sleeve.Teal,
      deckReadout = { readout },
      deckStatus = status,
      transport = transport,
      pending = null,
      loaded = loaded,
      exportFraction = null,
      mechanism = restingMechanismPose(loaded),
      played = { 0.35f },
      runtime = 42.minutes,
      onDeckBounds = {},
    )
}

private class PlayerScreenProvider : PreviewParameterProvider<PreviewPlayerScreen> {
  override val values =
    sequenceOf(
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP"),
      PreviewPlayerScreen(Transport.Paused, status = "PAUSE  SP", pictureControls = true),
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP", remote = true),
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP", fullscreen = true),
      PreviewPlayerScreen(Transport.Empty, status = null),
      PreviewPlayerScreen(
        transport = Transport.Loading,
        status = null,
        takeover = TakeoverStage.Seating,
        wait = PlayerWait(PlayerWait.Reason.Copying, fraction = 0.6f),
      ),
      PreviewPlayerScreen(Transport.Loading, status = null, takeover = TakeoverStage.Seating),
      PreviewPlayerScreen(Transport.Stopped, status = "STOP  SP", failure = MediaError.NoSpace),
    )
}

@Composable
private fun PreviewScreen(screen: PreviewPlayerScreen) {
  PlayerScreen(
    tube = screen.tube,
    osd = screen.osd,
    panel = screen.panel,
    look = VhsLook(),
    formats = listOf(PackChoice(TapeFormat.Vhs, usable = true)),
    deck = DeckStyle.Rental,
    decks = listOf(PackChoice(DeckStyle.Rental, usable = true)),
    remote = screen.remote,
    remoteIndex = RemoteIndex(number = 1, live = true),
    arrival = PlayerArrival.Settled,
    takeover =
      screen.takeover?.let {
        PlayerTakeover(
          stage = it,
          progress = { 0.5f },
          origin = null,
          reducedMotion = false,
          deckBounds = { null },
          wound = null,
        )
      },
    wait = screen.wait,
    failed = screen.failure != null,
    failure = screen.failure,
    pictureAspect = 4f / 3f,
    fullscreen = screen.fullscreen,
    controlsVisible = true,
    pictureControls = screen.pictureControls,
    list =
      PlayerList(
        visible = false,
        entries = emptyList(),
        pictures = emptyMap(),
        running = Duration.ZERO,
        playing = null,
        at = { Duration.ZERO },
      ),
    picture = { PreviewPlayerPicture(it) },
    dispatcher = {},
  )
}

@WindowPreviews
@Composable
private fun PlayerScreenPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewTheme { PreviewScreen(screen) }
}

@LargeTextPreview
@Composable
private fun PlayerScreenLargeTextPreview() {
  PreviewTheme {
    PreviewScreen(PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP"))
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PlayerScreenLandscapePreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewTheme { PreviewScreen(screen) }
}

@Preview(widthDp = PreviewSizes.TabletopWidth, heightDp = PreviewSizes.TabletopHeight)
@Composable
private fun PlayerScreenTabletopPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  val fold = with(LocalDensity.current) { previewTabletopFold() }
  PreviewTheme {
    Theme(window = previewTabletopWindow(fold)) { PreviewScreen(screen) }
  }
}

private class PlayerHolidayProvider : PreviewParameterProvider<PreviewPlayerScreen> {
  override val values =
    sequenceOf(
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP"),
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP", fullscreen = true),
    )
}

@WindowPreviews
@Composable
private fun PlayerScreenHolidayPreview(
  @PreviewParameter(PlayerHolidayProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewTheme(holiday = true) { PreviewScreen(screen) }
}

@WindowPreviews
@Composable
private fun PlayerScreenHolidayOffPreview() {
  PreviewTheme(holiday = false) { PreviewScreen(PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP")) }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PlayerScreenHolidayLandscapePreview() {
  PreviewTheme(holiday = true) { PreviewScreen(PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP")) }
}
