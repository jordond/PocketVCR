package com.pocketvcr.core.platform.share

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Says why Instagram would not take a video as a story's background. Meta's "Sharing to Stories" page gives a
 * background video up to 20 seconds and 1080p, in H.264, and asks for under 50 MB. Every copy is H.264 and no taller
 * than 1080p.
 */
internal enum class StoryLimit {
  TooLong,
  TooLarge,
  ;

  companion object {
    val LongestStory: Duration = 20.seconds
    const val LargestStoryBytes: Long = 50_000_000L

    /**
     * Null for a copy a story takes. A size that is not known is not held against it.
     */
    fun of(
      length: Duration,
      bytes: Long?,
    ): StoryLimit? =
      when {
        length > LongestStory -> TooLong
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
 * Commit it here once the app is registered with Meta: an app id is a public identifier and ships in every build.
 * While it is blank the story is never offered.
 */
internal const val MetaAppId: String = ""
