package com.pocketvcr.feature.library.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.DefaultCameraDistance
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.shelf_put_back
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.TapeSleeve
import com.pocketvcr.ui.components.TapeSpine
import com.pocketvcr.ui.components.rememberSleeveMeasures
import com.pocketvcr.ui.components.shortTapeLength
import com.pocketvcr.ui.components.takeover.mix
import com.pocketvcr.ui.components.takeover.segment
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.PanelAnchor
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The tape slides up out of its slot, and sinks back into it. */
internal const val RiseMillis = 220

/** The tape turns face out on its way to the middle, and back. */
internal const val TurnMillis = 440

/** Play fades in once the tape is in hand; with reduced motion the sleeve and Play fade in together. */
private const val FadeMillis = 200

/** The turn eases in and out, the same both ways. */
private val TurnEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

private const val QuarterTurn = 90f
private const val DegreesToRadians = (PI / 180.0).toFloat()

/**
 * How far the camera stands from the case, in sleeve heights: far enough that the turn reads as a
 * box turning without the near corner looming. The prototype's perspective (1000 over 315).
 */
private const val CameraInSleeveHeights = 3.2f

/** A layer's camera distance is in inches of 72 pixels. */
private const val PixelsPerCameraUnit = 72f

/** The share of the window's width the sleeve in hand takes, up to [Theme.sizes].pulledSleeve. */
private const val SleeveWidthFraction = 0.56f

/**
 * A tape taken off the case of the Shelf view: which, where its spine stood, in root
 * coordinates and as laid out, and the degrees it was tilted by about its bottom right corner (the
 * tape that leans).
 */
@Immutable
internal data class PulledSpine(
  val tape: TapeId,
  val spine: Rect,
  val tilt: Float = 0f,
  /** It has been played, so on the shelf's return it is shown at rest, with no pull. */
  val settled: Boolean = false,
)

/**
 * A tape in hand, taken off the case of the Shelf view. It slides up out of its slot, then
 * turns face out like a tape case, a quarter about its upright axis with the spine on its side and
 * the sleeve on its front, growing to the sleeve's size on its way to the middle of the screen over
 * a dimmed shelf. Play fades in under it. A tap on the sleeve or on Play plays it, from that sleeve
 * as the Sleeves view does. A tap beside it or Back puts it back, the same way in reverse,
 * and then calls [onPutBack]. Its more button and a long press open its actions.
 *
 * The face that shows is in the screen's plane at both ends, drawn by the same spine and sleeve as
 * the still ones, so the hand-offs to the spine on the case and to the sleeve at rest do not show.
 */
@Composable
internal fun PulledTape(
  pulled: PulledSpine,
  tape: Tape,
  summary: TapeSummary,
  picture: ImageBitmap?,
  available: Boolean,
  zone: TimeZone,
  actionsAnchor: PanelAnchor,
  dispatcher: Dispatcher<ShelfAction>,
  onPutBack: () -> Unit,
) {
  val reduced = LocalReducedMotion.current
  val end = (RiseMillis + TurnMillis).toFloat()
  // Milliseconds into the pull: 0 with the tape in its slot, [end] with it in hand.
  val time = remember { Animatable(if (pulled.settled) end else 0f) }
  // Play, and with reduced motion everything in hand, fades in once the tape is there.
  val shown = remember { Animatable(if (pulled.settled) 1f else 0f) }
  var sinking by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val currentOnPutBack by rememberUpdatedState(onPutBack)
  LaunchedEffect(time) {
    if (!reduced) time.animateTo(end, tween(end.toInt(), easing = LinearEasing))
    time.snapTo(end)
    shown.animateTo(1f, tween(FadeMillis, easing = Motion.EaseOut))
  }
  val putBack = {
    if (!sinking) {
      sinking = true
      scope.launch {
        if (reduced) {
          shown.animateTo(0f, tween(FadeMillis, easing = Motion.EaseOut))
        } else {
          launch { shown.animateTo(0f, tween(FadeMillis, easing = Motion.EaseOut)) }
          time.animateTo(0f, tween(end.toInt(), easing = LinearEasing))
        }
        currentOnPutBack()
      }
    }
  }
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = true,
    onBackCompleted = { putBack() },
  )

  // The overlay's and the sleeve's layout, read as each frame is drawn: both are laid out by then.
  val overlay = remember { SleevePlace() }
  val place = remember { SleevePlace() }
  val measures = rememberSleeveMeasures()
  val print = shelfPrint(tape, summary, picture, zone)
  val inHand = { !sinking && time.value >= end }
  val play = {
    if (inHand()) dispatcher(ShelfAction.Play(tape.id, place.origin(measures, print)))
  }
  val openActions = {
    if (inHand()) {
      actionsAnchor.anchorTo(place.more)
      dispatcher(ShelfAction.OpenActions(tape.id))
    }
  }
  val putBackLabel = stringResource(Res.string.shelf_put_back)
  // The overlay's top left in the root, and the sleeve in hand as laid out in the overlay.
  val origin = { overlay.coordinates?.takeIf { it.isAttached }?.positionInRoot() }
  val cell = {
    val from = overlay.coordinates?.takeIf { it.isAttached }
    val sleeve = place.coordinates?.takeIf { it.isAttached }
    if (from == null || sleeve == null) null else Rect(from.localPositionOf(sleeve, Offset.Zero), sleeve.size.toSize())
  }
  // Where the case is at the present time, once the sleeve in hand has been laid out. It reads the
  // time first, so a layer that asks before layout is still redrawn as the time moves on.
  val pose = {
    val millis = time.value
    val at = origin()
    val laidOut = cell()
    if (at == null || laidOut == null) {
      null
    } else {
      TapeCase(
        slot = pulled.spine.translate(-at),
        tilt = pulled.tilt,
        cell = laidOut,
        front = SleeveLayout.of(laidOut.width, measures).sleeve.translate(laidOut.topLeft),
      ).at(millis, sinking)
    }
  }

  BoxWithConstraints(
    Modifier
      .fillMaxSize()
      .onPlaced { overlay.coordinates = it },
  ) {
    val sleeveWidth = min(maxWidth * SleeveWidthFraction, Theme.sizes.pulledSleeve)
    // The dimmed shelf. A tap on it puts the tape back.
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer {
          alpha =
            if (reduced) {
              shown.value
            } else {
              risen(time.value, sinking)
            }
        }.background(Theme.colors.scrim)
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { putBack() }
        .semantics {
          onClick(label = putBackLabel) {
            putBack()
            true
          }
        },
    )
    if (!reduced) {
      // The case's spine side. The spine on the case is hidden while the tape is in hand.
      TapeSpine(
        name = print.name,
        duration = summary.running.shortTapeLength(),
        sleeveColor = print.sleeveColor,
        onClick = {},
        available = available,
        blocks = print.blocks,
        durationDanger = print.durationDanger,
        modifier =
          Modifier.clearAndSetSemantics {}.graphicsLayer {
            val case = pose()
            if (case == null) {
              // Until the sleeve in hand is laid out it stands in its slot.
              val slot = origin()?.let { pulled.spine.translate(-it) }
              alpha = if (slot == null) 0f else 1f
              if (slot !=
                null
              ) {
                place(
                  FacePose(slot.bottomRight, TransformOrigin(1f, 1f), 1f, 0f, pulled.tilt),
                  Offset.Zero,
                  DefaultCameraDistance * PixelsPerCameraUnit,
                )
              }
            } else {
              alpha = if (case.spine.turn > -QuarterTurn) 1f else 0f
              place(case.spine, Offset.Zero, case.camera)
            }
          },
      )
    }
    Column(
      modifier = Modifier.align(Alignment.Center),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      // The sleeve in hand, and the case's front on the way there.
      TapeSleeve(
        name = print.name,
        secondLine = print.secondLine,
        duration = print.duration,
        sleeveColor = print.sleeveColor,
        onClick = play,
        modifier =
          Modifier
            .width(sleeveWidth)
            .onPlaced { place.coordinates = it }
            .graphicsLayer {
              if (reduced) {
                alpha = shown.value
                return@graphicsLayer
              }
              val laidOut = cell()
              val case = pose()
              if (case == null || laidOut == null) {
                alpha = 0f
                return@graphicsLayer
              }
              alpha = if (case.front.turn < QuarterTurn) 1f else 0f
              place(case.front, laidOut.topLeft, case.camera)
            },
        style = print.style,
        stickers = print.stickers,
        blocks = print.blocks,
        secondLineDanger = print.secondLineDanger,
        durationDanger = print.durationDanger,
        available = available,
        onLongClick = openActions,
        onMoreClick = openActions,
        moreModifier = Modifier.onPlaced { place.more = it },
        thumbnail = print.picture?.let { { LabelPicture(it) } },
      )
      Button(
        text = Res.string.action_play,
        onClick = play,
        modifier = Modifier.graphicsLayer { alpha = shown.value },
        size = ButtonSize.Large,
        leadingIcon = Icons.Play,
      )
    }
  }
}

/**
 * Draws a layer laid out at [laidOutAt] so that its [FacePose.origin] point is at [FacePose.pivot],
 * scaled, turned about its upright axis and tilted about that point.
 */
private fun GraphicsLayerScope.place(
  face: FacePose,
  laidOutAt: Offset,
  camera: Float,
) {
  transformOrigin = face.origin
  scaleX = face.scale
  scaleY = face.scale
  rotationY = face.turn
  rotationZ = face.tilt
  cameraDistance = camera / PixelsPerCameraUnit
  translationX = face.pivot.x - laidOutAt.x - face.origin.pivotFractionX * size.width
  translationY = face.pivot.y - laidOutAt.y - face.origin.pivotFractionY * size.height
}

/**
 * How one face of the tape case is drawn: the point of it at [origin] (fractions of its laid out
 * size) goes to [pivot], and it is scaled by [scale], turned [turn] degrees about its upright axis
 * and tilted [tilt] degrees in the screen's plane, all about that point.
 */
@Immutable
internal data class FacePose(
  val pivot: Offset,
  val origin: TransformOrigin,
  val scale: Float,
  val turn: Float,
  val tilt: Float,
)

/**
 * The two faces of the case at one time: each is drawn while it turns less than a quarter from the
 * screen. [camera] is how far the camera stands from them, in pixels.
 */
@Immutable
internal data class CasePose(
  val spine: FacePose,
  val front: FacePose,
  val camera: Float,
)

/**
 * The tape as a case: a box with the spine on its left side and the sleeve on its front. It
 * stands at [slot], tilted [tilt] degrees about its bottom right corner, rises by its own height
 * and straightens, then turns a quarter about its upright axis, face out, on its way to [front]
 * (the sleeve of the TapeSleeve laid out at [cell]) and grows from the spine's height to the
 * sleeve's. All in the overlay's pixels.
 *
 * The two faces meet at the box's near corner, which is where both turn about, in the screen's
 * plane; so the face that shows at either end is flat and exactly where the still spine or sleeve
 * is, and the box never closes to an edge: at its narrowest it is as wide as the spine.
 */
internal class TapeCase(
  private val slot: Rect,
  private val tilt: Float,
  private val cell: Rect,
  private val front: Rect,
) {
  /** The spine side as deep as the box is, at the sleeve's scale. */
  private val depth = slot.width * front.height / slot.height
  private val risen = slot.translate(0f, -slot.height)
  private val camera = front.height * CameraInSleeveHeights
  private val frontOrigin = TransformOrigin(0f, (front.center.y - cell.top) / cell.height)

  /** Where the case is [millis] into the pull; [sinking] when it is on its way back, so it slows into its slot. */
  fun at(
    millis: Float,
    sinking: Boolean,
  ): CasePose {
    val turned = TurnEasing.transform(segment(millis, RiseMillis.toFloat(), (RiseMillis + TurnMillis).toFloat()))
    if (turned <= 0f) {
      val rise = risen(millis, sinking)
      val spine =
        FacePose(
          pivot = lerp(slot.bottomRight, risen.bottomRight, rise),
          origin = TransformOrigin(1f, 1f),
          scale = 1f,
          turn = 0f,
          tilt = tilt * (1f - rise),
        )
      // The front is edge on, out of sight, until the turn starts.
      val front = FacePose(spine.pivot, frontOrigin, slot.height / front.height, QuarterTurn, 0f)
      return CasePose(spine, front, camera)
    }
    val angle = QuarterTurn * (1f - turned)
    val radians = angle * DegreesToRadians
    val scale = mix(slot.height / front.height, 1f, turned)
    val centre = lerp(risen.center, front.center, turned)
    // The near corner, where the spine side meets the front, put so the silhouette is centred.
    val corner = Offset(centre.x - scale * (front.width * cos(radians) - depth * sin(radians)) / 2f, centre.y)
    return CasePose(
      spine =
        FacePose(
          pivot = corner,
          origin = TransformOrigin(1f, Half),
          scale = scale * front.height / slot.height,
          turn = angle - QuarterTurn,
          tilt = 0f,
        ),
      front =
        FacePose(
          pivot = corner,
          origin = frontOrigin,
          scale = scale,
          turn = angle,
          tilt = 0f,
        ),
      camera = camera,
    )
  }
}

private const val Half = 0.5f

/**
 * How far the tape has risen out of its slot [millis] into the pull, from 0 to 1. It eases out both
 * ways: on the way up it slows at the top, and [sinking] back it slows into its slot.
 */
internal fun risen(
  millis: Float,
  sinking: Boolean,
): Float {
  val linear = segment(millis, 0f, RiseMillis.toFloat())
  return if (sinking) 1f - Motion.EaseOut.transform(1f - linear) else Motion.EaseOut.transform(linear)
}

private fun lerp(
  start: Offset,
  end: Offset,
  fraction: Float,
): Offset = Offset(mix(start.x, end.x, fraction), mix(start.y, end.y, fraction))
