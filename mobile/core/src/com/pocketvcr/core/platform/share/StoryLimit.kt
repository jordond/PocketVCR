package com.pocketvcr.core.platform.share

import com.pocketvcr.core.platform.app.BuildValues
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Says why Instagram would not take a video as a story's background. Meta's "Sharing to Stories" page gives a
 * background video up to 20 seconds and 1080p, in H.264, and asks for under 50 MB. Every copy is H.264, and only a 4K
 * copy is taller than 1080p.
 */
internal enum class StoryLimit {
  TooLong,
  TooLarge,
  TooSharp,
  ;

  companion object {
    val LongestStory: Duration = 20.seconds
    const val LargestStoryBytes: Long = 50_000_000L
    const val TallestStoryPx: Int = 1080

    /**
     * Null for a copy a story takes. A size that is not known is not held against it. [heightPx] is the quality the
     * copy was made at.
     */
    fun of(
      length: Duration,
      bytes: Long?,
      heightPx: Int,
    ): StoryLimit? =
      when {
        length > LongestStory -> TooLong
        heightPx > TallestStoryPx -> TooSharp
        bytes != null && bytes > LargestStoryBytes -> TooLarge
        else -> null
      }
  }
}

/**
 * The Meta app id a story is shared under: `source_application` on the Android intent and on the iOS scheme. Since
 * January 2023 Instagram refuses a share with none, saying "The app you shared from doesn't currently support
 * sharing to Stories".
 *
 * Read from `PVCR_META_APP_ID` when the app is built (`release.buildValues` in .kit/kit.config.ts). While it is blank the story is
 * never offered, so its button is not shown.
 */
internal const val MetaAppId: String = BuildValues.MetaAppId
