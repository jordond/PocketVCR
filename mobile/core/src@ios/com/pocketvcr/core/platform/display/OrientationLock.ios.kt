package com.pocketvcr.core.platform.display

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
internal actual fun LockOrientationEffect(orientation: ScreenOrientation?) {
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
 * Asks the scene to turn to [orientations]. The application delegate answers UIKit with
 * [IosDisplay.orientations], which stops the device turning back, and the Swift side tells the view
 * controllers to ask again.
 */
private fun turnTo(orientations: UIInterfaceOrientationMask) {
  IosDisplay.allow(orientations)
  val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
  scene?.requestGeometryUpdateWithPreferences(UIWindowSceneGeometryPreferencesIOS(orientations), errorHandler = null)
}
