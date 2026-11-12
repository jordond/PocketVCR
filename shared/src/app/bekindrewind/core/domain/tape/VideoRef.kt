package app.bekindrewind.core.domain.tape

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** Where a video lives. Only platform code can open one. */
@Immutable
@Serializable
sealed interface VideoRef {
  @Serializable
  data class File(
    val path: String,
  ) : VideoRef

  /** A content URI on Android, a URL on iOS, an object URL on web. */
  @Serializable
  data class Uri(
    val uri: String,
  ) : VideoRef
}
