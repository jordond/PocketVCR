package com.pocketvcr.core.platform.motion

import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal actual fun platformReducedMotion(): ReducedMotion = AndroidReducedMotion()

/**
 * Battery Saver switches animators off, which the first read sees, but the observer watches only the duration scale.
 */
internal class AndroidReducedMotion : ReducedMotion {
  private val state = MutableStateFlow(read())

  override val enabled: StateFlow<Boolean> get() = state

  init {
    val observer =
      object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
          state.value = read()
        }
      }
    AppContext.context.contentResolver.registerContentObserver(
      Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
      false,
      observer,
    )
  }

  private fun read(): Boolean = !ValueAnimator.areAnimatorsEnabled()
}
