package app.bekindrewind.core.domain.tape

import androidx.compose.runtime.Immutable

/** Where a video lives. Only platform code can open one. */
@Immutable
sealed interface VideoRef {
  data class File(
    val path: String,
  ) : VideoRef

  /** A content URI on Android, a URL on iOS, an object URL on web. */
  data class Uri(
    val uri: String,
  ) : VideoRef
}
