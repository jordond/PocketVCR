package app.bekindrewind.core.platform.files

import android.os.Process

/** A uid is the user's id times this plus the app's id, which is how the picker names the user in its URIs. */
private const val UidsPerUser = 100000

internal actual fun platformVideoIdentity(): VideoIdentity =
  MediaStoreVideoIdentity(
    userId =
      Process.myUid() / UidsPerUser,
  )
