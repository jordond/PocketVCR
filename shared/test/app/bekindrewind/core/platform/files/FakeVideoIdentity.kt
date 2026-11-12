package app.bekindrewind.core.platform.files

import app.bekindrewind.core.domain.tape.VideoRef

/** Every ref is its own video, except the ones in [sameAs], which are the video they map to. */
class FakeVideoIdentity : VideoIdentity {
  val sameAs = mutableMapOf<VideoRef, VideoRef>()

  override fun key(video: VideoRef): VideoKey = (sameAs[video] ?: video).ownKey()
}
