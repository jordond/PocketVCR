package app.bekindrewind.core.platform.files

import android.content.ContentResolver
import android.content.Intent
import androidx.core.net.toUri
import app.bekindrewind.core.domain.tape.VideoRef
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual fun platformVideoAccess(): VideoAccess =
  VideoAccess { video ->
    val uri = (video as? VideoRef.Uri)?.uri?.toUri()
    if (uri != null && uri.scheme == ContentResolver.SCHEME_CONTENT) {
      try {
        FileKit.context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      } catch (_: SecurityException) {
        // Not every provider gives a grant that can be kept. Such a tape plays now and is missing later.
      }
    }
  }
