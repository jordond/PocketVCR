package com.pocketvcr.ui.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.locals.WindowPosture
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.offsetShadow

private const val ArrivalScale = 0.9f

/**
 * Where the control that opens a panel is. It is not state: its bounds are worked out when the
 * panel is placed, so a control that moves or scrolls costs nothing.
 */
@Stable
class PanelAnchor {
  internal var coordinates: LayoutCoordinates? = null

  /** For a control that is one of many, such as a row's, which is named only when its panel opens. */
  fun anchorTo(coordinates: LayoutCoordinates?) {
    this.coordinates = coordinates
  }

  /** The control's bounds in the window, or null while it is not laid out. */
  val bounds: () -> Rect? = { coordinates?.takeIf { it.isAttached }?.boundsInWindow() }
}

@Composable
fun rememberPanelAnchor(): PanelAnchor = remember { PanelAnchor() }

/** Marks the control that [anchor]'s panel opens from. */
fun Modifier.panelAnchor(anchor: PanelAnchor): Modifier = onPlaced { anchor.coordinates = it }

/**
 * A sheet on a window with the phone layouts, and a panel beside what opened it on a large one,
 * where a sheet across the whole width has nothing to do with the thing it is about.
 *
 * [anchor] is the bounds in the window of what opened it, read when the panel is placed. [scrim]
 * dims what is behind the sheet. A panel never does.
 */
@Composable
fun AdaptiveSheet(
  visible: Boolean,
  onDismiss: () -> Unit,
  anchor: () -> Rect?,
  modifier: Modifier = Modifier,
  scrim: Boolean = true,
  side: PanelSide = PanelSide.Beside,
  panelWidth: Dp = Theme.sizes.panelWidth,
  content: @Composable ColumnScope.() -> Unit,
) {
  if (LocalWindowClass.current.large) {
    AnchoredPanel(visible, onDismiss, anchor, modifier, side, panelWidth, content)
  } else {
    Sheet(visible, onDismiss, modifier, scrim, content)
  }
}

/**
 * A panel placed against [anchor], the bounds in the window of what opened it, and kept inside the
 * window and off a fold. A touch outside it, the back gesture and Esc dismiss it, as they do a
 * sheet. Content taller than the window scrolls.
 */
@Composable
fun AnchoredPanel(
  visible: Boolean,
  onDismiss: () -> Unit,
  anchor: () -> Rect?,
  modifier: Modifier = Modifier,
  side: PanelSide = PanelSide.Beside,
  width: Dp = Theme.sizes.panelWidth,
  content: @Composable ColumnScope.() -> Unit,
) {
  val shown = remember { MutableTransitionState(false) }
  shown.targetState = visible
  if (!shown.currentState && !shown.targetState) return

  val colors = Theme.colors
  val shape = Theme.shapes.md
  val elevation = Theme.elevation.lg
  val margin = Theme.spacing.md
  val window = LocalWindowClass.current
  val density = LocalDensity.current
  val gap = Theme.spacing.xs
  val still = LocalReducedMotion.current
  val host = rememberPanelAnchor()
  val position =
    remember(anchor, host, side, window, density, gap, margin, elevation) {
      with(density) {
        PanelPosition(anchor, host.bounds, side, window, gap.roundToPx(), margin.roundToPx(), elevation.roundToPx())
      }
    }

  Box(Modifier.panelAnchor(host)) {
    AnchoredPopup(position, onDismiss) {
      AnimatedVisibility(
        visibleState = shown,
        enter =
          if (still) {
            fadeIn(tween(Motion.Fast))
          } else {
            fadeIn(tween(Motion.Fast)) + scaleIn(Motion.Pop, ArrivalScale, TransformOrigin(0f, 0f))
          },
        exit = fadeOut(tween(Motion.Fast)),
      ) {
        // The popup is its own window, clipped to its bounds: the padding is where the offset
        // shadow is drawn.
        Box(Modifier.padding(end = elevation, bottom = elevation)) {
          CompositionLocalProvider(LocalContentColor provides colors.content) {
            Column(
              modifier =
                modifier
                  .width(width)
                  .heightIn(max = LocalWindowInfo.current.containerDpSize.height - margin * 2 - elevation)
                  .offsetShadow(elevation, shape, colors.shadow)
                  .clip(shape)
                  .background(colors.surface, shape)
                  .border(Theme.borders.regular, colors.outline, shape)
                  .verticalScroll(rememberScrollState())
                  .padding(Theme.spacing.lg),
              content = content,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AnchoredPopup(
  position: PopupPositionProvider,
  onDismiss: () -> Unit,
  content: @Composable () -> Unit,
) {
  Popup(
    popupPositionProvider = position,
    onDismissRequest = onDismiss,
    properties = PopupProperties(focusable = true),
    content = content,
  )
}

/**
 * [shadow] is the part of the popup's size that the panel's shadow takes, which is not placed.
 *
 * A popup is placed in its own space, which on iOS is not the window's: it starts under the status
 * bar. [host] is where the popup is called from as the window has it, and the popup is told the
 * same place as it has it, so the difference moves the anchor and the fold into the popup's space.
 */
private class PanelPosition(
  private val anchor: () -> Rect?,
  private val host: () -> Rect?,
  private val side: PanelSide,
  private val window: WindowClass,
  private val gap: Int,
  private val margin: Int,
  private val shadow: Int,
) : PopupPositionProvider {
  override fun calculatePosition(
    anchorBounds: IntRect,
    windowSize: IntSize,
    layoutDirection: LayoutDirection,
    popupContentSize: IntSize,
  ): IntOffset {
    val shift = host()?.let { anchorBounds.topLeft - it.roundToIntRect().topLeft } ?: IntOffset.Zero
    return placePanel(
      anchor = anchor()?.roundToIntRect()?.translate(shift),
      panel = IntSize(popupContentSize.width - shadow, popupContentSize.height - shadow),
      window = windowSize,
      side = side,
      gap = gap,
      margin = margin,
      rightToLeft = layoutDirection == LayoutDirection.Rtl,
      fold =
        window.fold
          ?.takeIf { window.posture == WindowPosture.Tabletop }
          ?.roundToIntRect()
          ?.translate(shift),
    )
  }
}

@Preview(widthDp = 820, heightDp = 480)
@Composable
private fun AnchoredPanelPreview() {
  Theme(window = WindowClass.of(widthDp = 820f, heightDp = 480f)) {
    Box(Modifier.fillMaxSize().background(Theme.colors.ground)) {
      AnchoredPanel(visible = true, onDismiss = {}, anchor = { Rect(120f, 80f, 164f, 124f) }) {
        Text("Lake weekend", style = Theme.typography.title)
        Text("Your original video is never deleted.", style = Theme.typography.caption)
      }
    }
  }
}
