package com.pocketvcr.core.platform.video

import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef

private const val ContentPrefix = "content://"
private const val MediaAuthority = "media"
private const val LocalPickerAuthority = "com.android.providers.media.photopicker"
private const val VideoSegment = "video"
private const val MediaSegment = "media"
private const val PickerSegment = "picker"
private const val PickerGetContentSegment = "picker_get_content"
private const val AuthorityIndex = 0
private const val VolumeIndex = 1
private const val KindIndex = 2
private const val MediaStoreTableIndex = 3
private const val MediaStoreIdIndex = 4
private const val PickerProviderIndex = 3
private const val PickerMediaIndex = 4
private const val PickerIdIndex = 5
private const val MediaStoreSegments = 5
private const val PickerSegments = 6
private const val UserIndex = 2
private const val DocumentsAuthority = "com.android.providers.media.documents"
private const val DocumentSegment = "document"
private const val DocumentSegments = 3
private const val DocumentIdIndex = 2
private const val DocumentVideoPrefix = "video"
private const val DocumentIdSeparator = ":"
private const val EncodedDocumentIdSeparator = "%3A"
private const val MediaKeyPrefix = "media:"
private const val StampSeparator = ":"

private fun segmentsOf(uri: String): List<String>? =
  if (uri.startsWith(ContentPrefix)) {
    uri
      .removePrefix(ContentPrefix)
      .substringBefore('?')
      .substringBefore('#')
      .split('/')
  } else {
    null
  }

/**
 * Not a photo picker URI, so the provider itself says whether the row is there.
 */
internal fun isMediaStoreVideo(uri: String): Boolean {
  val segments = segmentsOf(uri) ?: return false
  return segments[AuthorityIndex] == MediaAuthority &&
    segments.getOrNull(VolumeIndex).let { it != PickerSegment && it != PickerGetContentSegment }
}

// `content://media/<volume>/video/media/<id>`
private fun mediaStoreVideoId(uri: String): Long? {
  val segments = segmentsOf(uri) ?: return null
  val isVideoRow =
    segments.size == MediaStoreSegments &&
      isMediaStoreVideo(uri) &&
      segments[KindIndex] == VideoSegment &&
      segments[MediaStoreTableIndex] == MediaSegment
  return if (isVideoRow) segments[MediaStoreIdIndex].toLongOrNull() else null
}

// `content://media/picker/<user>/com.android.providers.media.photopicker/media/<id>`
// A local picker id is the MediaStore `_ID` (an AOSP detail). Cloud and other-profile ids give null.
private fun localPickerMediaId(
  uri: String,
  userId: Int,
): Long? {
  val segments = segmentsOf(uri) ?: return null
  val isLocal =
    segments.size == PickerSegments &&
      segments[UserIndex] == userId.toString() &&
      segments[AuthorityIndex] == MediaAuthority &&
      segments[VolumeIndex] == PickerSegment &&
      segments[PickerProviderIndex] == LocalPickerAuthority &&
      segments[PickerMediaIndex] == MediaSegment
  return if (isLocal) segments[PickerIdIndex].toLongOrNull() else null
}

// `content://com.android.providers.media.documents/document/video:<id>`
private fun documentMediaId(uri: String): Long? {
  val segments = segmentsOf(uri) ?: return null
  val isDocument =
    segments.size == DocumentSegments &&
      segments[AuthorityIndex] == DocumentsAuthority &&
      segments[VolumeIndex] == DocumentSegment
  if (!isDocument) return null
  val parts =
    segments[DocumentIdIndex]
      .replace(
        EncodedDocumentIdSeparator,
        DocumentIdSeparator,
      ).split(DocumentIdSeparator)
  return if (parts.size == 2 && parts[0] == DocumentVideoPrefix) parts[1].toLongOrNull() else null
}

internal fun videoStamp(
  dateAddedSeconds: Long,
  sizeBytes: Long,
): String = "$dateAddedSeconds$StampSeparator$sizeBytes"

/**
 * Counts a MediaStore video missing when its row is gone, or when [stamp] is set and the row's differs,
 * since the id then belongs to another video. Anything else needs the persisted grant as well. [hasRow]
 * answers false and [stampOf] null when the provider throws.
 */
internal fun isMissingContent(
  uri: String,
  stamp: String?,
  granted: Set<String>,
  hasRow: (String) -> Boolean,
  stampOf: (String) -> String?,
): Boolean =
  if (isMediaStoreVideo(uri)) {
    !hasRow(uri) || (stamp != null && stampOf(uri) != stamp)
  } else {
    uri !in granted || !hasRow(uri)
  }

/**
 * Matches one video however it was reached. [userId] is the user the app runs as.
 */
internal class MediaStoreVideoIdentity(
  private val userId: Int,
) : VideoIdentity {
  override fun key(video: VideoRef): VideoKey {
    val uri = (video as? VideoRef.Uri)?.uri ?: return video.ownKey()
    val id = mediaStoreVideoId(uri) ?: localPickerMediaId(uri, userId) ?: documentMediaId(uri)
    return if (id != null) VideoKey("$MediaKeyPrefix$id") else video.ownKey()
  }
}
