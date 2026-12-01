package com.pocketvcr.core.platform.share

internal interface InstagramStories {
  /**
   * True when Instagram is installed and answers the story share, and [MetaAppId] is set.
   */
  fun isAvailable(): Boolean

  /**
   * Hands the MP4 at [path] to Instagram's story composer as the background and leaves the app. The video goes as it
   * is: one that is not 9:16 is Instagram's to fit. False when it could not be handed over.
   */
  suspend fun share(path: String): Boolean
}

internal expect fun instagramStories(): InstagramStories
