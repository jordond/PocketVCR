package com.pocketvcr.core.platform.files

import android.os.Process
import com.pocketvcr.core.domain.tape.VideoIdentity

/** A uid is the user's id times this plus the app's id, which is how the picker names the user in its URIs. */
private const val UidsPerUser = 100000

internal actual fun platformVideoIdentity(): VideoIdentity =
  MediaStoreVideoIdentity(
    userId =
      Process.myUid() / UidsPerUser,
  )
