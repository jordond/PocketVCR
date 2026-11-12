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

  /**
   * A copy in the app's own storage, by its file name. A full path would stop working on iOS when
   * an update moves the app's container.
   */
  @Serializable
  data class Kept(
    val name: String,
  ) : VideoRef

  /** A video in the iOS photo library, by its `PHAsset.localIdentifier`. */
  @Serializable
  data class Asset(
    val id: String,
  ) : VideoRef
}
