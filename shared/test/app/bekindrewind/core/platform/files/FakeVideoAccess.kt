package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef

class FakeVideoAccess : VideoAccess {
  /** The videos that cannot be reached. */
  var gone: Set<VideoRef> = emptySet()

  /** Each call to [missing], with what it was asked about. */
  val asked = mutableListOf<List<VideoRef>>()

  override fun keep(video: VideoRef) = Unit

  override suspend fun missing(videos: List<VideoRef>): Set<VideoRef> {
    asked += videos
    return videos.filter { it in gone }.toSet()
  }
}
