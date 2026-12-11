package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.crash.ReportScrub
import com.pocketvcr.core.model.media.MediaError

internal data class FailureEvent(
  val message: String,
  val tags: Map<String, String>,
  val context: Map<String, String> = emptyMap(),
)

private const val MediaErrorTag = "media.error"

private const val MediaDecoderTag = "media.decoder"

private const val MediaCodeTag = "media.code"

private const val MediaCauseTag = "media.cause"

private const val TriggerTag = "trigger"

private const val NotKnown = "none"

private const val CausesKey = "causes"

private val ExceptionName = Regex("""\b\w+(?:Exception|Error)\b""")

internal fun MediaFailure.toEvent(): FailureEvent {
  val kind = error.kind
  val detail = (error as? MediaError.Unknown)?.detail?.let { ": ${ReportScrub.text(it)}" } ?: ""
  return FailureEvent(
    message = "${trigger.name} failed: $kind$detail",
    tags =
      buildMap {
        put(MediaErrorTag, kind)
        put(TriggerTag, trigger.wire)
        decoder?.let { put(MediaDecoderTag, it) }
        code?.let { put(MediaCodeTag, it) }
        rootCause()?.let { put(MediaCauseTag, it) }
      },
    context = context.mapValues { (_, value) -> ReportScrub.text(value) },
  )
}

/**
 * The exception at the bottom of the chain, whose name R8 leaves alone when it is the platform's.
 */
private fun MediaFailure.rootCause(): String? {
  val text = context[CausesKey] ?: (error as? MediaError.Unknown)?.detail ?: return null
  return ExceptionName.findAll(text).lastOrNull()?.value
}

/**
 * One issue per kind, decoder, code and root cause, not per message. Null for any other event, which keeps Sentry's grouping.
 */
internal fun mediaFingerprint(tags: Map<String, String>): List<String>? {
  val kind = tags[MediaErrorTag] ?: return null
  return listOf("media", kind) + listOf(MediaDecoderTag, MediaCodeTag, MediaCauseTag).map { tags[it] ?: NotKnown }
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
