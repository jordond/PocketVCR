package com.pocketvcr.app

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
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.Scene
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.navigation.ScreenMotion
import com.pocketvcr.navigation.motion

// Fraction of its width that a covered screen moves while the covering screen slides the full width.
private const val CoveredShare = 0.3f

private val Cut = ContentTransform(EnterTransition.None, ExitTransition.None)

internal object ScreenTransitions {
  fun <T : Any> AnimatedContentTransitionScope<Scene<T>>.forward(reducedMotion: Boolean): ContentTransform =
    when (targetState.motion.reducedTo(reducedMotion)) {
      null -> {
        crossfade()
      }
      ScreenMotion.None -> {
        // The screen under it stays until this one covers it, so its own way in never starts from a bare ground.
        fadeIn(tween(Motion.Base)) togetherWith ExitTransition.KeepUntilTransitionsFinished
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

  /**
   * Serves a pop and a predictive back alike: the gesture seeks the same transition.
   */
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

  // Null where reduced motion swaps the move for a crossfade. None stays as it is.
  private fun ScreenMotion.reducedTo(reducedMotion: Boolean): ScreenMotion? =
    takeUnless { reducedMotion && it != ScreenMotion.None }

  private fun slide(): FiniteAnimationSpec<IntOffset> = tween(Motion.ScreenSlide, easing = Motion.Standard)

  private fun crossfade(): ContentTransform = fadeIn(tween(Motion.Base)) togetherWith fadeOut(tween(Motion.Base))
}
