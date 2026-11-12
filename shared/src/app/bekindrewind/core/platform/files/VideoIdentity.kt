package app.bekindrewind.core.platform.files

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.jvm.JvmInline

/** Tells whether two refs are one video, where the platform reaches a video by more than one way. */
interface VideoIdentity {
  fun key(video: VideoRef): VideoKey
}

@JvmInline
value class VideoKey(
  val value: String,
)

private const val FilePrefix = "file:"
private const val UriPrefix = "uri:"
private const val KeptPrefix = "kept:"
private const val AssetPrefix = "asset:"

internal fun VideoRef.ownKey(): VideoKey =
  VideoKey(
    when (this) {
      is VideoRef.File -> "$FilePrefix$path"
      is VideoRef.Uri -> "$UriPrefix$uri"
      is VideoRef.Kept -> "$KeptPrefix$name"
      is VideoRef.Asset -> "$AssetPrefix$id"
    },
  )

internal object OwnKeyVideoIdentity : VideoIdentity {
  override fun key(video: VideoRef): VideoKey = video.ownKey()
}

internal expect fun platformVideoIdentity(): VideoIdentity

@BindingContainer
@ContributesTo(AppScope::class)
internal object VideoIdentityModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoIdentity(): VideoIdentity = platformVideoIdentity()
}
