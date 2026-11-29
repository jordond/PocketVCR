package com.pocketvcr.core.platform.video

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.video.VideoKey
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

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
internal object VideoIdentityBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideVideoIdentity(): VideoIdentity = platformVideoIdentity()
}
