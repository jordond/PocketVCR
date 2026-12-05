package com.pocketvcr.feature.library.ui.shelf.components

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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.kit.overlay.rememberPanelAnchor
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.common.TapeSummary
import com.pocketvcr.feature.library.ui.common.secondLine
import com.pocketvcr.feature.library.ui.common.secondLineDanger
import com.pocketvcr.feature.library.ui.common.summary
import com.pocketvcr.feature.library.ui.previewSeveralTapes
import com.pocketvcr.feature.library.ui.shelf.ShelfAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_play
import com.pocketvcr.resources.shelf_put_back
import com.pocketvcr.ui.copy.shortTapeLength
import com.pocketvcr.ui.sequence.mix
import com.pocketvcr.ui.sequence.segment
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.TapeSleeve
import com.pocketvcr.ui.sleeve.TapeSpine
import com.pocketvcr.ui.sleeve.rememberSleeveMeasures
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val RiseMillis = 220

internal const val TurnMillis = 440

private val TurnEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

private const val QuarterTurn = 90f
private const val DegreesToRadians = (PI / 180.0).toFloat()

// In sleeve heights: far enough that the turn reads as a box turning without the near corner looming.
private const val CameraInSleeveHeights = 3.2f

// A layer's camera distance is in inches of 72 pixels.
private const val PixelsPerCameraUnit = 72f

// Capped at Theme.sizes.pulledSleeve.
private const val SleeveWidthFraction = 0.56f

/**
 * Runs the pull in reverse on a tap beside the tape or Back, then calls [onPutBack]. The face that
 * shows is in the screen's plane at both ends, drawn by the same spine and sleeve as the still ones,
 * so the hand-offs to the spine on the case and to the sleeve at rest do not show.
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
  // Milliseconds into the pull: 0 with the tape in its slot, end with it in hand.
  val time = remember { Animatable(if (pulled.settled) end else 0f) }
  // Play, and with reduced motion everything in hand, fades in once the tape is there.
  val shown = remember { Animatable(if (pulled.settled) 1f else 0f) }
  var sinking by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val currentOnPutBack by rememberUpdatedState(onPutBack)
  LaunchedEffect(time) {
    if (!reduced) time.animateTo(end, tween(end.toInt(), easing = LinearEasing))
    time.snapTo(end)
    shown.animateTo(1f, tween(Motion.Base, easing = Motion.EaseOut))
  }
  val putBack = {
    if (!sinking) {
      sinking = true
      scope.launch {
        if (reduced) {
          shown.animateTo(0f, tween(Motion.Base, easing = Motion.EaseOut))
        } else {
          launch { shown.animateTo(0f, tween(Motion.Base, easing = Motion.EaseOut)) }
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
  val origin = { overlay.coordinates?.takeIf { it.isAttached }?.positionInRoot() }
  val cell = {
    val from = overlay.coordinates?.takeIf { it.isAttached }
    val sleeve = place.coordinates?.takeIf { it.isAttached }
    if (from == null || sleeve == null) null else Rect(from.localPositionOf(sleeve, Offset.Zero), sleeve.size.toSize())
  }
  // Reads the time first, so a layer that asks before layout is still redrawn as the time moves on.
  val pose = {
    val millis = time.value
    val at = origin()
    val laidOut = cell()
    if (at == null || laidOut == null) {
      null
    } else {
      TapeCase(
        slot = pulled.spine.translate(-at),
        tilt = pulled.tiltDegrees,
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
    Box(
      Modifier
        .fillMaxSize()
        .graphicsLayer {
          alpha =
            if (reduced) {
              shown.value
            } else {
              riseFraction(time.value, sinking)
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
      // The spine on the case is hidden while the tape is in hand.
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
                  FacePose(slot.bottomRight, TransformOrigin(1f, 1f), 1f, 0f, pulled.tiltDegrees),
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
        case = print.case,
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
 * Draws a layer laid out at [laidOutAt] so its [FacePose.origin] point is at [FacePose.pivot], then
 * scales, turns and tilts it about that point.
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
 * Works in the overlay's pixels, from [slot] tilted [tilt] degrees to [front], the sleeve of the
 * TapeSleeve laid out at [cell]. Both faces turn about the box's near corner, in the screen's plane,
 * so the face that shows at either end is exactly where the still spine or sleeve is, and the box
 * never closes to an edge.
 */
internal class TapeCase(
  private val slot: Rect,
  private val tilt: Float,
  private val cell: Rect,
  private val front: Rect,
) {
  private val depth = slot.width * front.height / slot.height
  private val risen = slot.translate(0f, -slot.height)
  private val camera = front.height * CameraInSleeveHeights
  private val frontOrigin = TransformOrigin(0f, (front.center.y - cell.top) / cell.height)

  /**
   * Gives the pose [millis] into the pull. [sinking] is true on the way back, so it slows into its slot.
   */
  fun at(
    millis: Float,
    sinking: Boolean,
  ): CasePose {
    val turned = TurnEasing.transform(segment(millis, RiseMillis.toFloat(), (RiseMillis + TurnMillis).toFloat()))
    if (turned <= 0f) {
      val rise = riseFraction(millis, sinking)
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

internal fun riseFraction(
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

// Whether the tape's video can be reached. A settled pull shows the tape at rest in hand.
private class PulledTapeProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Composable
private fun PreviewPulledTape(available: Boolean) {
  val tape = previewSeveralTapes().first()
  PulledTape(
    pulled = PulledSpine(tape.id, spine = Rect(40f, 300f, 76f, 470f), settled = true),
    tape = tape,
    summary = tape.summary(),
    picture = null,
    available = available,
    zone = TimeZone.UTC,
    actionsAnchor = rememberPanelAnchor(),
    dispatcher = {},
    onPutBack = {},
  )
}

@WindowPreviews
@Composable
private fun PulledTapePreview(
  @PreviewParameter(PulledTapeProvider::class) available: Boolean,
) {
  PreviewTheme { PreviewPulledTape(available) }
}

@LargeTextPreview
@Composable
private fun PulledTapeLargeTextPreview() {
  PreviewTheme { PreviewPulledTape(available = true) }
}
