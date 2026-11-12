package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAllButUpsideDown
import platform.UIKit.UIInterfaceOrientationMaskLandscape
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneGeometryPreferencesIOS

@Composable
actual fun LockOrientationEffect(orientation: ScreenOrientation?) {
  DisposableEffect(orientation) {
    turnTo(
      when (orientation) {
        ScreenOrientation.Portrait -> UIInterfaceOrientationMaskPortrait
        ScreenOrientation.Landscape -> UIInterfaceOrientationMaskLandscape
        null -> UIInterfaceOrientationMaskAllButUpsideDown
      },
    )
    onDispose { turnTo(UIInterfaceOrientationMaskAllButUpsideDown) }
  }
}

/**
 * Allows only [orientations] and asks the scene to turn to them. The application delegate answers
 * UIKit with [IosDisplay.orientations], which is what stops the device from turning the display
 * back, and the Swift side tells the view controllers to ask again.
 */
private fun turnTo(orientations: UIInterfaceOrientationMask) {
  IosDisplay.allow(orientations)
  val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
  scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(orientations), errorHandler = null)
}
