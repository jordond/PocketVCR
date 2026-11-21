package com.pocketvcr.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import com.pocketvcr.ui.theme.Motion

/**
 * How a screen arrives and leaves. A route registers one with `entry<Route>(metadata = ...)`;
 * a route that names none is [Push]. The screen being arrived at decides a forward move, and the
 * screen being left decides a back move, so a screen leaves the way it came.
 */
enum class ScreenMotion {
  /** Slides in from the end edge while the screen under it slides part of the way out. Back reverses both. */
  Push,

  /** Comes up from the bottom edge over a screen that stays still, and goes back down. */
  SlideUp,

  /** Cuts. The screen draws its own way in and out, as the player does with the takeover. */
  None,
  ;

  val metadata: Map<String, Any> get() = metadata { put(ScreenMotionKey, this@ScreenMotion) }
}

private data object ScreenMotionKey : NavMetadataKey<ScreenMotion>

private val Scene<*>.motion: ScreenMotion get() = metadata[ScreenMotionKey] ?: ScreenMotion.Push

/** The share of its width a covered screen moves while the screen over it slides the whole way. */
private const val CoveredShare = 0.3f

private val Cut = ContentTransform(EnterTransition.None, ExitTransition.None)

/** Every screen-level transition of the navigation display, so the display has one rule for all of them. */
internal object ScreenTransitions {
  fun <T : Any> AnimatedContentTransitionScope<Scene<T>>.forward(reducedMotion: Boolean): ContentTransform =
    when (targetState.motion.reducedTo(reducedMotion)) {
      null -> {
        crossfade()
      }
      ScreenMotion.None -> {
        Cut
      }
      ScreenMotion.Push -> {
        slideIntoContainer(SlideDirection.Start, slide()) togetherWith
          slideOutOfContainer(SlideDirection.Start, slide()) { (it * CoveredShare).toInt() }
      }
      ScreenMotion.SlideUp -> {
        // The screen under it stays still, so this one arrives alone. An ease that starts slowly
        // shows a sliver at the bottom edge for the first frames and then jumps.
        slideInVertically(tween(Motion.ScreenRise, easing = Motion.EaseOut)) { it } togetherWith
          ExitTransition.KeepUntilTransitionsFinished
      }
    }

  /** A pop and a predictive back alike: the gesture seeks the same transition. */
  fun <T : Any> AnimatedContentTransitionScope<Scene<T>>.back(reducedMotion: Boolean): ContentTransform =
    when (initialState.motion.reducedTo(reducedMotion)) {
      null -> {
        crossfade()
      }
      ScreenMotion.None -> {
        Cut
      }
      ScreenMotion.Push -> {
        slideIntoContainer(SlideDirection.End, slide()) { (it * CoveredShare).toInt() } togetherWith
          slideOutOfContainer(SlideDirection.End, slide())
      }
      ScreenMotion.SlideUp -> {
        EnterTransition.None togetherWith
          slideOutVertically(tween(Motion.ScreenFall, easing = Motion.Standard)) { it }
      }
    }

  /** Null where reduced motion swaps the move for a crossfade. A cut stays a cut. */
  private fun ScreenMotion.reducedTo(reducedMotion: Boolean): ScreenMotion? =
    takeUnless { reducedMotion && it != ScreenMotion.None }

  private fun slide(): FiniteAnimationSpec<IntOffset> = tween(Motion.ScreenSlide, easing = Motion.Standard)

  private fun crossfade(): ContentTransform = fadeIn(tween(Motion.Base)) togetherWith fadeOut(tween(Motion.Base))
}
