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
 * Asks the scene to turn. The view controller still allows every orientation, so this turns the
 * display once and does not stop the device from turning it back.
 */
private fun turnTo(orientations: UIInterfaceOrientationMask) {
  val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
  scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(orientations), errorHandler = null)
}
