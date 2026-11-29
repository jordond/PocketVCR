package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.designsystem.theme.Motion

private const val ViewSwitchShare = 0.08f

/**
 * Moves the new view in from the side of its segment in the switcher. Reduced motion keeps only the fade.
 */
internal fun AnimatedContentTransitionScope<ShelfView>.viewSwitch(reducedMotion: Boolean): ContentTransform {
  val enter = fadeIn(tween(Motion.Base, delayMillis = Motion.Fast / 2, easing = Motion.EaseOut))
  val exit = fadeOut(tween(Motion.Fast, easing = Motion.EaseIn))
  if (reducedMotion) return (enter togetherWith exit).using(null)
  val sign = if (targetState.ordinal > initialState.ordinal) 1 else -1
  val slide = tween<IntOffset>(Motion.Base, easing = Motion.Standard)
  return (enter + slideInHorizontally(slide) { (it * ViewSwitchShare).toInt() * sign })
    .togetherWith(exit + slideOutHorizontally(slide) { -(it * ViewSwitchShare).toInt() * sign })
    .using(null)
}
