package com.pocketvcr.core.platform.display

import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAllButUpsideDown

/**
 * Holds what the screens ask of the display, for the Swift side to carry out: UIKit takes the allowed
 * orientations from the application delegate, and SwiftUI owns the status bar and the home indicator.
 * Read and written on the main thread.
 */
object IosDisplay {
  /**
   * The application delegate returns this.
   */
  var orientations: UIInterfaceOrientationMask = UIInterfaceOrientationMaskAllButUpsideDown
    private set

  private var onOrientations: (() -> Unit)? = null

  var systemBarsHidden: Boolean = false
    private set

  private var onSystemBarsHidden: ((Boolean) -> Unit)? = null

  /**
   * Calls [block] now and on every change.
   */
  fun observeSystemBars(block: (Boolean) -> Unit) {
    onSystemBarsHidden = block
    block(systemBarsHidden)
  }

  /**
   * Tells the view controllers that what they support is out of date, a call Kotlin cannot make itself.
   */
  fun observeOrientations(block: () -> Unit) {
    onOrientations = block
  }

  internal fun allow(orientations: UIInterfaceOrientationMask) {
    if (this.orientations == orientations) return
    this.orientations = orientations
    onOrientations?.invoke()
  }

  internal fun hideSystemBars(hidden: Boolean) {
    if (systemBarsHidden == hidden) return
    systemBarsHidden = hidden
    onSystemBarsHidden?.invoke(hidden)
  }
}
