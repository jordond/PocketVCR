package com.pocketvcr.core.model.tape.video

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Only platform code can open the video a reference names.
 */
@Immutable
@Serializable
internal sealed interface VideoRef {
  @Serializable
  @SerialName("com.pocketvcr.core.domain.tape.VideoRef.File")
  data class File(
    val path: String,
  ) : VideoRef

  /**
   * Holds a content URI on Android, a URL on iOS, an object URL on web. [stamp] fingerprints the video behind
   * a device-local id, so a tape restored onto a device that gave the id to another video is missing and does
   * not play that one. A tape stored without one decodes with null.
   */
  @Serializable
  @SerialName("com.pocketvcr.core.domain.tape.VideoRef.Uri")
  data class Uri(
    val uri: String,
    val stamp: String? = null,
  ) : VideoRef

  /**
   * Names a copy in the app's own storage by its file name. A full path would stop working on iOS when an
   * update moves the app's container.
   */
  @Serializable
  @SerialName("com.pocketvcr.core.domain.tape.VideoRef.Kept")
  data class Kept(
    val name: String,
  ) : VideoRef

  /**
   * Holds the iOS photo library's `PHAsset.localIdentifier` as [id].
   */
  @Serializable
  @SerialName("com.pocketvcr.core.domain.tape.VideoRef.Asset")
  data class Asset(
    val id: String,
  ) : VideoRef
}
