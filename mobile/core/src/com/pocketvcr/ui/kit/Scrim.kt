package com.pocketvcr.ui.kit

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.pocketvcr.ui.theme.Motion

internal object ScrimDefaults {
  val enter: EnterTransition = fadeIn(tween(Motion.Base))
  val exit: ExitTransition = fadeOut(tween(Motion.Base))
}
