package app.bekindrewind.core.domain.library

import app.bekindrewind.core.domain.tape.VideoRef
import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Instant

@JvmInline
value class DeviceVideoId(
  val value: String,
)

/** A video on the device that the library lists, before it is a tape. */
data class DeviceVideo(
  val id: DeviceVideoId,
  val video: VideoRef,
  val duration: Duration,
  val recordedAt: Instant?,
)

enum class LibraryAccess {
  /** Every video may be listed. */
  Full,

  /** Only the videos the user chose may be listed. */
  Limited,

  /** The platform or the user gives no listing, and the system picker is the way in. */
  PickerOnly,

  /** Refused after being asked. */
  None,
}

/** One page of the library, with the [total] number of videos it holds. */
data class VideoPage(
  val videos: List<DeviceVideo>,
  val total: Int,
)
