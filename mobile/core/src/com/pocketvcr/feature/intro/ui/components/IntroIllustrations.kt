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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.deck_readout_eject
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.deck_readout_tape_in
import com.pocketvcr.resources.deck_status
import com.pocketvcr.resources.intro_cassette_label
import com.pocketvcr.resources.intro_deck_no_tape
import com.pocketvcr.resources.osd_play
import com.pocketvcr.resources.osd_speed_sp
import com.pocketvcr.ui.components.Cassette
import com.pocketvcr.ui.components.CassetteReels
import com.pocketvcr.ui.components.Deck
import com.pocketvcr.ui.components.DeckKeys
import com.pocketvcr.ui.components.DeckTape
import com.pocketvcr.ui.components.NoiseBarOverlay
import com.pocketvcr.ui.components.NoiseBars
import com.pocketvcr.ui.components.OsdOverlay
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.TransportButton
import com.pocketvcr.ui.components.deckFixedHeight
import com.pocketvcr.ui.components.toCounter
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.rememberSkipMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.colors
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

/** How many things are in flight on a card, each a share of the cycle behind the one before. */
private const val InFlight = 3

/** Where in its flight everything in flight is drawn when nothing moves. */
private const val ThumbnailRest = 0.3f
private const val CopyRest = 0.45f

private const val CassetteShare = 0.94f
private const val ThumbnailShare = 92f / 320f
private const val ThumbnailLift = 34f / 320f

/**
 * How long a tape the first card's cassette is taken to hold. A short one turns its hubs a turn or
 * two for each video, where a real tape's would spin to a blur.
 */
private val WindRuntime = 30.seconds

/** The deck's well is this tall for each unit of the deck's width. */
private const val DeckHeightPerWidth = 0.56f

/** A deck narrower than this many of the smallest illustration has no room for its keys. */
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

/** The second the television's counter shows when nothing moves. */
private const val CounterRestSecond = 24
private const val CounterSeconds = 60

private val TrackingBar = NoiseBars(count = 1, thickness = 0.06f, jitterLines = 1, drift = 0.3f)

/** Where something in flight is furthest from the middle, in widths of what it flies to or from, and its tilt there. */
@Immutable
private class Far(
  val x: Float,
  val y: Float,
  val tiltDegrees: Float,
)

/** A video flying into the first card's tape, from [start], in the order they reach it. */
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

/** [flight] towards or away from [far], for a layer that is [share] as wide as what it flies to or from. */
private fun GraphicsLayerScope.fly(
  flight: Flight,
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

/**
 * A cassette that bobs while home videos fly into it from all sides, one after another, each a
 * different picture. It swallows each one and its reels wind the tape on from the left reel to the
 * right, its name written as the first goes in; after the last it rewinds (see [TapeWind]).
 */
@Composable
internal fun PickVideoIllustration(modifier: Modifier = Modifier) {
  val still = rememberSkipMotion()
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
            val squash = gulp(TapeWind.gulpPhase(cycle.value))
            scaleX = squash.x
            scaleY = squash.y
            translationY = -swing(cycle.value) * lift.toPx()
          },
      )
      IncomingVideos.forEachIndexed { index, video ->
        VideoThumbnail(
          picture = video.picture,
          modifier =
            Modifier.fillMaxWidth(ThumbnailShare).graphicsLayer {
              val phase = if (still) ThumbnailRest else staggered(cycle.value, index.toFloat() / TapeWind.Videos)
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

/**
 * The deck on a loop: the lid opens, the cassette comes out of the well, hangs over it and drops
 * back in, the lid shuts, and the tape plays while the counter runs.
 */
@Composable
internal fun PopItInIllustration(modifier: Modifier = Modifier) {
  val loop = rememberIntroLoop(DeckLoop.Steps * DeckStepMillis, label = "IntroDeck", rest = DeckLoop.RestPhase)
  val spin = rememberIntroLoop(DeckReelLoop, label = "IntroDeckReels")
  val step by remember(loop) { derivedStateOf { DeckLoop.step(loop.value) } }
  val seated by remember(loop) { derivedStateOf { DeckLoop.seated(loop.value) } }
  val loaded = step >= DeckLoop.LoadedStep
  val playing = step >= DeckLoop.PlayingStep
  var place by remember { mutableStateOf(Rect.Zero) }
  val label = stringResource(Res.string.intro_cassette_label)
  val reels =
    remember(loop, spin) {
      val turns = { if (DeckLoop.step(loop.value) >= DeckLoop.PlayingStep) spin.value else 0f }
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
    if (loaded) (step - DeckLoop.LoadedStep).seconds.toCounter() else stringResource(Res.string.deck_readout_empty)

  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val keyed = maxWidth >= Theme.sizes.illustrationMin * KeyedDeckWidths
    val width = fitWidth(maxWidth, maxHeight, DeckHeightPerWidth, deckFixedHeight(keyed))
    Box(Modifier.width(width).padding(end = Theme.elevation.lg), contentAlignment = Alignment.BottomCenter) {
      Deck(
        readout = if (keyed || playing) counter else status,
        status = status,
        tape = if (seated) DeckTape(label = label, sleeveColor = SleeveColor.Yellow, reels = reels) else null,
        lid = { DeckLoop.lid(loop.value) },
        elevation = Theme.elevation.lg,
        keys = keys.takeIf { keyed },
        clockUnset = keyed && !seated,
        onCassetteBounds = { place = it },
        modifier = Modifier.fillMaxWidth(),
      )
      // The keys are for show here. This takes the touches meant for them and consumes none, so a swipe still pages.
      Box(Modifier.matchParentSize().pointerInput(Unit) {})
      if (!seated) {
        Cassette(
          label = label,
          sleeveColor = SleeveColor.Yellow,
          elevation = Theme.elevation.lg,
          shadowColor = Theme.colors.shadow,
          lift = { 1f - DeckLoop.insertion(loop.value) },
          modifier =
            Modifier
              .matchParentSize()
              .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints.fixedWidth(place.width.toInt()))
                layout(constraints.maxWidth, constraints.maxHeight) {
                  placeable.place(place.left.toInt(), place.top.toInt())
                }
              }.graphicsLayer {
                val hover = 1f - DeckLoop.insertion(loop.value)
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

/**
 * The television bobbing while the home video plays on it, with the deck's on-screen display and a
 * band of tracking noise, and copies of the tape flying out of it one after another.
 */
@Composable
internal fun MakeACopyIllustration(modifier: Modifier = Modifier) {
  val still = rememberSkipMotion()
  val cycle = rememberIntroLoop(FlightLoop, label = "IntroCopies")
  val bob = rememberIntroLoop(TelevisionBobLoop, label = "IntroTelevisionBob")
  val sun = rememberIntroLoop(SunLoop, label = "IntroSceneSun")
  val hills = rememberIntroLoop(HillsLoop, label = "IntroSceneHills")
  val minute =
    rememberIntroLoop(CounterLoop, label = "IntroCounter", rest = (CounterRestSecond + 0.5f) / CounterSeconds)
  val second by remember(minute) {
    derivedStateOf { (minute.value * CounterSeconds).toInt().coerceIn(0, CounterSeconds - 1) }
  }
  val motion = remember(sun, hills) { SceneMotion(sun = { sway(sun.value) }, hills = { sway(hills.value) }) }
  val lift = Theme.spacing.xs
  val play = stringResource(Res.string.osd_play)
  val speed = stringResource(Res.string.osd_speed_sp)
  val copies = copyArts()

  Box(modifier, contentAlignment = Alignment.Center) {
    Television(
      Modifier.fillMaxWidth().graphicsLayer { translationY = -swing(bob.value) * lift.toPx() },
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
            val phase = if (still) CopyRest else staggered(cycle.value, index.toFloat() / InFlight)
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

/** A copy of the tape in its sleeve, small: a white slipcase with a picture window and a stripe. */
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

/** Motion is frozen so the illustration is drawn as it rests, and not at the start of its loops. */
@Composable
private fun PreviewIllustration(
  ground: Ground = Ground.Takeover,
  illustration: @Composable (Modifier) -> Unit,
) {
  Theme(ground) {
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.xxl)) {
        illustration(Modifier.size(width = 320.dp, height = 300.dp))
      }
    }
  }
}

@Preview
@Composable
private fun PickVideoIllustrationPreview() {
  PreviewIllustration { PickVideoIllustration(it) }
}

@Preview
@Composable
private fun PopItInIllustrationPreview() {
  PreviewIllustration { PopItInIllustration(it) }
}

@Preview
@Composable
private fun MakeACopyIllustrationPreview() {
  PreviewIllustration(Ground.Night) { MakeACopyIllustration(it) }
}
