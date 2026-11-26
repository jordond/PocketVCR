package com.pocketvcr.core.domain.crash

import com.pocketvcr.core.domain.media.MediaError

/** A playback or export failure, as a report counts it. */
data class MediaFailure(
  val error: MediaError,
  val trigger: FailureTrigger,
  /** The decoder filmstrip used, when it says. */
  val decoder: String? = null,
  /** The platform's error code, when filmstrip gives one. */
  val code: String? = null,
  /** The rest of what filmstrip said about it, such as the input format and the cause chain. */
  val context: Map<String, String> = emptyMap(),
)

/** This failure with what filmstrip said about it, or as it is when it said nothing. */
fun MediaFailure.with(detail: FailureDetail?): MediaFailure =
  if (detail == null) this else copy(decoder = detail.decoder, code = detail.code, context = detail.context)

enum class FailureTrigger(
  val wireName: String,
) {
  Playback("playback"),
  Export("export"),
}

/**
 * Reports a failure the app handled, unless it is not a fault: the app went to the background
 * ([MediaError.Interrupted]) or another export was running ([MediaError.Busy]).
 */
fun CrashReporter.reportFailure(
  error: MediaError,
  trigger: FailureTrigger,
) {
  if (error.isFault) captureFailure(MediaFailure(error, trigger))
}

private val MediaError.isFault: Boolean
  get() = this != MediaError.Interrupted && this != MediaError.Busy

/** What a [MediaFailure] is sent as: a message, the tags it is searched by, and the detail shown with it. */
data class FailureEvent(
  val message: String,
  val tags: Map<String, String>,
  val context: Map<String, String> = emptyMap(),
)

internal const val MediaErrorTag = "media.error"
internal const val MediaDecoderTag = "media.decoder"
internal const val MediaCodeTag = "media.code"
internal const val TriggerTag = "trigger"

private const val NoDecoder = "none"

fun MediaFailure.toEvent(): FailureEvent {
  val kind = error.kind
  val detail = (error as? MediaError.Unknown)?.detail?.let { ": ${Scrub.text(it)}" } ?: ""
  return FailureEvent(
    message = "${trigger.name} failed: $kind$detail",
    tags =
      buildMap {
        put(MediaErrorTag, kind)
        put(TriggerTag, trigger.wireName)
        decoder?.let { put(MediaDecoderTag, it) }
        code?.let { put(MediaCodeTag, it) }
      },
    context = context.mapValues { (_, value) -> Scrub.text(value) },
  )
}

/**
 * The issue a failure event joins: one per kind and decoder, rather than one per message. Null for
 * any other event, which keeps the grouping Sentry gives it.
 */
fun mediaFingerprint(tags: Map<String, String>): List<String>? {
  val kind = tags[MediaErrorTag] ?: return null
  return listOf("media", kind, tags[MediaDecoderTag] ?: NoDecoder)
}

private val MediaError.kind: String
  get() =
    when (this) {
      MediaError.Unreadable -> "Unreadable"
      MediaError.Unsupported -> "Unsupported"
      MediaError.NoSpace -> "NoSpace"
      MediaError.Interrupted -> "Interrupted"
      MediaError.Busy -> "Busy"
      is MediaError.Unknown -> "Unknown"
    }
