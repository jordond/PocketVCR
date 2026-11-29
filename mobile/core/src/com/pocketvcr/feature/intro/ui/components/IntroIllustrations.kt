package com.pocketvcr.feature.intro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_eject
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.deck_readout_tape_in
import com.pocketvcr.resources.deck_status
import com.pocketvcr.resources.intro_cassette_label
import com.pocketvcr.resources.intro_deck_no_tape
import com.pocketvcr.resources.osd_play
import com.pocketvcr.resources.osd_speed_sp
import com.pocketvcr.ui.copy.toCounter
import com.pocketvcr.ui.hardware.cassette.Cassette
import com.pocketvcr.ui.hardware.cassette.CassetteReels
import com.pocketvcr.ui.hardware.deck.DeckKeys
import com.pocketvcr.ui.hardware.deck.DeckTape
import com.pocketvcr.ui.hardware.deck.TransportButton
import com.pocketvcr.ui.hardware.deck.VcrDeck
import com.pocketvcr.ui.hardware.deck.deckFixedHeight
import com.pocketvcr.ui.hardware.television.NoiseBarOverlay
import com.pocketvcr.ui.hardware.television.NoiseBars
import com.pocketvcr.ui.hardware.television.OsdOverlay
import com.pocketvcr.ui.hardware.television.Television
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

private const val FlightLoop = 3600
private const val VideoBeatMillis = 1200
private const val DeckStepMillis = 1000
private const val DeckReelLoop = 1600
private const val TelevisionBobLoop = 4000
private const val SunLoop = 5000
private const val HillsLoop = 6000
private const val CounterLoop = 60_000

private const val InFlight = 3

private const val ThumbnailRest = 0.3f
private const val CopyRest = 0.45f

private const val CassetteShare = 0.94f
private const val ThumbnailShare = 92f / 320f
private const val ThumbnailLift = 34f / 320f

// A short tape turns its hubs a turn or two per video, where a real tape's would spin to a blur.
private val WindRuntime = 30.seconds

private const val DeckHeightPerWidth = 0.56f

// A deck narrower than this many of the smallest illustration has no room for its keys.
private const val KeyedDeckWidths = 2f
private const val HoverRise = 0.5f
private const val HoverScale = 1.12f

private const val CopyShare = 0.165f
private const val CopyAspectRatio = 56f / 78f
private const val CopyInset = 6f / 56f
private const val CopyWindowHeight = 30f / 78f
private const val CopyStripeTop = 42f / 78f
private const val CopyStripeHeight = 8f / 78f
private const val CopyLineHeight = 3f / 78f

private const val CounterRestSecond = 24
private const val CounterSeconds = 60

private val TrackingBar = NoiseBars(count = 1, thickness = 0.06f, jitterLines = 1, drift = 0.3f)

// In widths of what it flies to or from.
@Immutable
private class Far(
  val x: Float,
  val y: Float,
  val tiltDegrees: Float,
)

@Immutable
private class IncomingVideo(
  val picture: VideoPicture,
  val start: Far,
)

private val IncomingVideos =
  listOf(
    IncomingVideo(VideoPicture.Sunset, Far(x = -0.59f, y = -0.53f, tiltDegrees = -16f)),
    IncomingVideo(VideoPicture.Beach, Far(x = 0.59f, y = 0.53f, tiltDegrees = -10f)),
    IncomingVideo(VideoPicture.Birthday, Far(x = 0.59f, y = -0.47f, tiltDegrees = 14f)),
    IncomingVideo(VideoPicture.Pet, Far(x = -0.59f, y = 0.47f, tiltDegrees = 12f)),
  )

private val CopyEnds =
  listOf(
    Far(x = -0.44f, y = -0.56f, tiltDegrees = -14f),
    Far(x = 0.44f, y = -0.59f, tiltDegrees = 16f),
    Far(x = -0.5f, y = 0.44f, tiltDegrees = 12f),
  )

private fun fitWidth(
  maxWidth: Dp,
  maxHeight: Dp,
  heightPerWidth: Float,
  fixedHeight: Dp = Dp.Hairline,
): Dp = minOf(maxWidth, ((maxHeight - fixedHeight) / heightPerWidth).coerceAtLeast(Dp.Hairline))

// [share] is the layer's width as a share of what it flies to or from.
private fun GraphicsLayerScope.fly(
  flight: IntroFlight,
  far: Far,
  share: Float,
  lift: Float = 0f,
) {
  val unit = size.width / share
  translationX = far.x * flight.reach * unit
  translationY = (far.y * flight.reach - lift * flight.lift) * unit
  rotationZ = far.tiltDegrees * flight.turn
  scaleX = flight.scale
  scaleY = flight.scale
  alpha = flight.alpha
}

@Composable
internal fun PickVideoIllustration(modifier: Modifier = Modifier) {
  val still = skipMotion()
  val cycle = rememberIntroLoop(VideoBeatMillis * TapeWind.Videos, label = "IntroVideos")
  val lift = Theme.spacing.xs

  Box(modifier, contentAlignment = Alignment.Center) {
    Box(Modifier.fillMaxWidth(CassetteShare), contentAlignment = Alignment.Center) {
      Cassette(
        label = stringResource(Res.string.intro_cassette_label),
        sleeveColor = SleeveColor.Magenta,
        played = { if (still) TapeWind.RestPlayed else TapeWind.played(cycle.value) },
        runtime = WindRuntime,
        elevation = Theme.elevation.lg,
        nameReveal = { if (still) 1f else TapeWind.nameWritten(cycle.value) },
        modifier =
          Modifier.fillMaxWidth().graphicsLayer {
            if (still) return@graphicsLayer
            val squash = cassetteGulp(TapeWind.gulpPhase(cycle.value))
            scaleX = squash.x
            scaleY = squash.y
            translationY = -loopSwing(cycle.value) * lift.toPx()
          },
      )
      IncomingVideos.forEachIndexed { index, video ->
        VideoThumbnail(
          picture = video.picture,
          modifier =
            Modifier.fillMaxWidth(ThumbnailShare).graphicsLayer {
              val phase = if (still) ThumbnailRest else staggeredPhase(cycle.value, index.toFloat() / TapeWind.Videos)
              fly(thumbnailFlight(phase), video.start, ThumbnailShare, ThumbnailLift)
            },
        )
      }
    }
  }
}

@Composable
private fun VideoThumbnail(
  picture: VideoPicture,
  modifier: Modifier = Modifier,
) {
  Box(modifier.background(Theme.colors.surface, Theme.shapes.xs).padding(Theme.borders.bold)) {
    VideoPictureFrame(picture)
  }
}

@Composable
internal fun PopItInIllustration(modifier: Modifier = Modifier) {
  val loop = rememberIntroLoop(DeckCardLoop.Steps * DeckStepMillis, label = "IntroDeck", rest = DeckCardLoop.RestPhase)
  val spin = rememberIntroLoop(DeckReelLoop, label = "IntroDeckReels")
  val step by remember(loop) { derivedStateOf { DeckCardLoop.step(loop.value) } }
  val seated by remember(loop) { derivedStateOf { DeckCardLoop.seated(loop.value) } }
  val loaded = step >= DeckCardLoop.LoadedStep
  val playing = step >= DeckCardLoop.PlayingStep
  var place by remember { mutableStateOf(Rect.Zero) }
  val label = stringResource(Res.string.intro_cassette_label)
  val reels =
    remember(loop, spin) {
      val turns = { if (DeckCardLoop.step(loop.value) >= DeckCardLoop.PlayingStep) spin.value else 0f }
      CassetteReels(supplyTurns = turns, takeUpTurns = turns)
    }
  val keys =
    remember(playing) {
      DeckKeys(
        onCommand = {},
        onEject = {},
        active = if (playing) TransportButton.PlayPause else null,
        playing = playing,
      )
    }
  val status =
    when {
      !loaded -> {
        stringResource(if (seated) Res.string.deck_readout_eject else Res.string.intro_deck_no_tape)
      }
      !playing -> {
        stringResource(Res.string.deck_readout_tape_in)
      }
      else -> {
        stringResource(
          Res.string.deck_status,
          stringResource(Res.string.osd_play),
          stringResource(Res.string.osd_speed_sp),
        )
      }
    }
  val counter =
    if (loaded) (step - DeckCardLoop.LoadedStep).seconds.toCounter() else stringResource(Res.string.deck_readout_empty)

  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val keyed = maxWidth >= Theme.sizes.illustrationMin * KeyedDeckWidths
    val width = fitWidth(maxWidth, maxHeight, DeckHeightPerWidth, deckFixedHeight(keyed))
    Box(Modifier.width(width).padding(end = Theme.elevation.lg), contentAlignment = Alignment.BottomCenter) {
      VcrDeck(
        readout = if (keyed || playing) counter else status,
        status = status,
        tape = if (seated) DeckTape(label = label, sleeveColor = SleeveColor.Yellow, reels = reels) else null,
        lid = { DeckCardLoop.lid(loop.value) },
        elevation = Theme.elevation.lg,
        keys = keys.takeIf { keyed },
        clockUnset = keyed && !seated,
        onCassetteBounds = { place = it },
        modifier = Modifier.fillMaxWidth(),
      )
      // The keys are for show: this takes their touches and consumes none, so a swipe still pages.
      Box(Modifier.matchParentSize().pointerInput(Unit) {})
      if (!seated) {
        Cassette(
          label = label,
          sleeveColor = SleeveColor.Yellow,
          elevation = Theme.elevation.lg,
          shadowColor = Theme.colors.shadow,
          lift = { 1f - DeckCardLoop.insertion(loop.value) },
          modifier =
            Modifier
              .matchParentSize()
              .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixedWidth(place.width.toInt()))
                layout(constraints.maxWidth, constraints.maxHeight) {
                  placeable.place(place.left.toInt(), place.top.toInt())
                }
              }.graphicsLayer {
                val hover = 1f - DeckCardLoop.insertion(loop.value)
                translationY = -hover * size.height * HoverRise
                scaleX = lerp(1f, HoverScale, hover)
                scaleY = scaleX
                transformOrigin = TransformOrigin.Center
              },
        )
      }
    }
  }
}

@Composable
internal fun MakeACopyIllustration(modifier: Modifier = Modifier) {
  val still = skipMotion()
  val cycle = rememberIntroLoop(FlightLoop, label = "IntroCopies")
  val bob = rememberIntroLoop(TelevisionBobLoop, label = "IntroTelevisionBob")
  val sun = rememberIntroLoop(SunLoop, label = "IntroSceneSun")
  val hills = rememberIntroLoop(HillsLoop, label = "IntroSceneHills")
  val minute =
    rememberIntroLoop(CounterLoop, label = "IntroCounter", rest = (CounterRestSecond + 0.5f) / CounterSeconds)
  val second by remember(minute) {
    derivedStateOf { (minute.value * CounterSeconds).toInt().coerceIn(0, CounterSeconds - 1) }
  }
  val motion = remember(sun, hills) { SceneMotion(sun = { loopSway(sun.value) }, hills = { loopSway(hills.value) }) }
  val lift = Theme.spacing.xs
  val play = stringResource(Res.string.osd_play)
  val speed = stringResource(Res.string.osd_speed_sp)
  val copies = copyArts()

  Box(modifier, contentAlignment = Alignment.Center) {
    Television(
      Modifier.fillMaxWidth().graphicsLayer { translationY = -loopSwing(bob.value) * lift.toPx() },
    ) {
      HomeVideoScene(Modifier.fillMaxSize(), framed = false, motion = motion)
      if (!still) NoiseBarOverlay(TrackingBar, Modifier.matchParentSize())
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = play,
        topRight = speed,
        bottomLeft = second.seconds.toCounter(),
      )
    }
    CopyEnds.forEachIndexed { index, end ->
      TapeCopy(
        art = copies[index],
        modifier =
          Modifier.fillMaxWidth(CopyShare).graphicsLayer {
            val phase = if (still) CopyRest else staggeredPhase(cycle.value, index.toFloat() / InFlight)
            fly(copyFlight(phase), end, CopyShare)
          },
      )
    }
  }
}

@Immutable
private class CopyArt(
  val window: Color,
  val stripe: Color,
  val line: Color,
)

@Composable
private fun copyArts(): List<CopyArt> {
  val colors = Theme.colors
  return remember(colors) {
    listOf(
      CopyArt(window = colors.secondary, stripe = colors.primary, line = colors.highlight),
      CopyArt(window = colors.primary, stripe = Ground.Paper.colors.secondary, line = colors.highlight),
      CopyArt(window = colors.surface, stripe = colors.highlight, line = colors.primary),
    )
  }
}

@Composable
private fun TapeCopy(
  art: CopyArt,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.xs
  val face = Ground.Paper.colors.surface
  val outline = Theme.colors.shadow
  val border = Theme.borders.regular
  val windowBorder = Theme.borders.thin
  val elevation = Theme.elevation.sm
  Spacer(
    modifier.aspectRatio(CopyAspectRatio).drawBehind {
      drawCopy(art, shape, face, outline, border.toPx(), windowBorder.toPx(), elevation.toPx())
    },
  )
}

private fun DrawScope.drawCopy(
  art: CopyArt,
  shape: Shape,
  face: Color,
  outline: Color,
  border: Float,
  windowBorder: Float,
  elevation: Float,
) {
  val sleeve = shape.createOutline(size, layoutDirection, this)
  translate(elevation, elevation) { drawOutline(sleeve, outline) }
  drawOutline(sleeve, face)

  val inset = size.width * CopyInset
  val window = Size(size.width - inset * 2, size.height * CopyWindowHeight)
  drawRect(art.window, topLeft = Offset(inset, inset), size = window)
  drawRect(outline, topLeft = Offset(inset, inset), size = window, style = Stroke(windowBorder))

  val stripeTop = size.height * CopyStripeTop
  val stripeHeight = size.height * CopyStripeHeight
  drawRect(art.stripe, topLeft = Offset(0f, stripeTop), size = Size(size.width, stripeHeight))
  drawRect(
    color = art.line,
    topLeft = Offset(0f, stripeTop + stripeHeight),
    size = Size(size.width, size.height * CopyLineHeight),
  )
  drawOutline(sleeve, outline, style = Stroke(border))
}

// Freezes motion so the illustration is drawn at rest, not at the start of its loops.
@Composable
private fun IllustrationAtRest(
  ground: Ground,
  illustration: @Composable (Modifier) -> Unit,
) {
  PreviewTheme(ground) {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      illustration(Modifier.fillMaxSize().padding(Theme.spacing.xxl))
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PickVideoIllustrationPreview() {
  IllustrationAtRest(Ground.Takeover) { PickVideoIllustration(it) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PopItInIllustrationPreview() {
  IllustrationAtRest(Ground.Takeover) { PopItInIllustration(it) }
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PopItInIllustrationNarrowPreview() {
  IllustrationAtRest(Ground.Takeover) { PopItInIllustration(it) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun MakeACopyIllustrationPreview() {
  IllustrationAtRest(Ground.Night) { MakeACopyIllustration(it) }
}
