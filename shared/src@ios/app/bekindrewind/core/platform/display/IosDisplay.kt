package app.bekindrewind.core.platform.display

import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAllButUpsideDown

/**
 * What the screens ask of the display, for the Swift side of the app to carry out. UIKit takes the
 * orientations an app allows from its application delegate, and SwiftUI owns the status bar and the
 * home indicator, so neither can be set from Compose alone. Read and written on the main thread.
 */
object IosDisplay {
  /** The orientations the app allows now. The application delegate returns this. */
  var orientations: UIInterfaceOrientationMask = UIInterfaceOrientationMaskAllButUpsideDown
    private set

  private var onOrientations: (() -> Unit)? = null

  var systemBarsHidden: Boolean = false
    private set

  private var onSystemBarsHidden: ((Boolean) -> Unit)? = null

  /** Calls [block] now and on every change with whether the system bars are to be hidden. */
  fun observeSystemBars(block: (Boolean) -> Unit) {
    onSystemBarsHidden = block
    block(systemBarsHidden)
  }

  /**
   * Calls [block] whenever [orientations] has changed, for the view controllers to be told that
   * what they support is out of date. Kotlin cannot make that call itself.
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
