package app.bekindrewind.core.platform.files

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import app.bekindrewind.core.domain.library.DeviceVideo
import app.bekindrewind.core.domain.library.DeviceVideoId
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.library.VideoPage
import app.bekindrewind.core.domain.tape.VideoRef
import co.touchlab.kermit.Logger
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private const val ApiPending = 29
private const val MillisPerSecond = 1000L
private val Log = Logger.withTag("VideoLibrary")

private val Columns =
  arrayOf(
    MediaStore.Video.Media._ID,
    MediaStore.Video.Media.DURATION,
    MediaStore.Video.Media.DATE_TAKEN,
    MediaStore.Video.Media.DATE_ADDED,
    MediaStore.Video.Media.SIZE,
  )

private const val NotPending = "${MediaStore.MediaColumns.IS_PENDING} = 0"

private const val Newest =
  "COALESCE(NULLIF(${MediaStore.Video.Media.DATE_TAKEN}, 0), " +
    "${MediaStore.Video.Media.DATE_ADDED} * $MillisPerSecond) DESC, ${MediaStore.Video.Media._ID} DESC"

private const val NewestAdded = "${MediaStore.Video.Media.DATE_ADDED} DESC, ${MediaStore.Video.Media._ID} DESC"

internal fun videoCollection(): Uri = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

internal actual fun platformVideoLibrary(): VideoLibrary = MediaStoreVideoLibrary(FileKit.context)

internal class MediaStoreVideoLibrary(
  context: Context,
  private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val grants: VideoLibraryGrants = VideoLibraryGrants(context),
  private val sdk: Int = Build.VERSION.SDK_INT,
) : VideoLibrary {
  private val resolver: ContentResolver = context.contentResolver

  override fun access(): LibraryAccess = grants.access()

  override val changes: Flow<Unit> =
    callbackFlow {
      if (!access().lists()) {
        awaitClose { }
        return@callbackFlow
      }
      val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
          override fun onChange(selfChange: Boolean) {
            trySend(Unit)
          }
        }
      resolver.registerContentObserver(videoCollection(), true, observer)
      awaitClose { resolver.unregisterContentObserver(observer) }
    }

  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage =
    withContext(dispatcher) {
      try {
        VideoPage(videosOf(offset, size), total = count())
      } catch (denied: SecurityException) {
        Log.w(denied) { "The video library may not be read" }
        VideoPage(emptyList(), total = 0)
      }
    }

  private val selection: String? get() = if (sdk >= ApiPending) NotPending else null

  private fun count(): Int =
    resolver
      .query(videoCollection(), arrayOf(MediaStore.Video.Media._ID), selection, null, null)
      ?.use { it.count } ?: 0

  /**
   * The sort order the media provider may refuse as an expression is retried with a plain column. That
   * column is also what the date of each video is read from then, so the list and its headings agree.
   */
  private fun videosOf(
    offset: Int,
    size: Int,
  ): List<DeviceVideo> =
    try {
      queryPage(Newest, offset, size, byDateAdded = false)
    } catch (_: IllegalArgumentException) {
      queryPage(NewestAdded, offset, size, byDateAdded = true)
    }

  private fun queryPage(
    order: String,
    offset: Int,
    size: Int,
    byDateAdded: Boolean,
  ): List<DeviceVideo> {
    val query = pageQuery(sdk, selection, order, offset, size)
    val cursor =
      if (query.limit != null && query.offset != null) {
        val args =
          Bundle().apply {
            query.selection?.let { putString(ContentResolver.QUERY_ARG_SQL_SELECTION, it) }
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, query.sortOrder)
            putInt(ContentResolver.QUERY_ARG_LIMIT, query.limit)
            putInt(ContentResolver.QUERY_ARG_OFFSET, query.offset)
          }
        resolver.query(videoCollection(), Columns, args, null)
      } else {
        resolver.query(videoCollection(), Columns, query.selection, null, query.sortOrder)
      }
    return cursor?.use { it.toVideos(byDateAdded) }.orEmpty()
  }

  private fun Cursor.toVideos(byDateAdded: Boolean): List<DeviceVideo> {
    val id = getColumnIndexOrThrow(MediaStore.Video.Media._ID)
    val duration = getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
    val taken = getColumnIndexOrThrow(MediaStore.Video.Media.DATE_TAKEN)
    val added = getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
    val bytes = getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
    val videos = mutableListOf<DeviceVideo>()
    while (moveToNext()) {
      val rowId = getLong(id)
      videos +=
        DeviceVideo(
          id = DeviceVideoId(rowId.toString()),
          video =
            VideoRef.Uri(
              uri = ContentUris.withAppendedId(videoCollection(), rowId).toString(),
              stamp = videoStamp(dateAddedSeconds = getLong(added), sizeBytes = getLong(bytes)),
            ),
          duration = getLong(duration).milliseconds,
          recordedAt = recordedAt(takenMillis = if (byDateAdded) 0 else getLong(taken), addedSeconds = getLong(added)),
        )
    }
    return videos
  }
}

private fun recordedAt(
  takenMillis: Long,
  addedSeconds: Long,
): Instant? =
  when {
    takenMillis > 0 -> Instant.fromEpochMilliseconds(takenMillis)
    addedSeconds > 0 -> Instant.fromEpochMilliseconds(addedSeconds * MillisPerSecond)
    else -> null
  }
