package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.trim.TrimStop

@Immutable
internal sealed interface TrimPhase {
  data object Opening : TrimPhase

  data class Preparing(
    val fraction: Float?,
    val stage: PrepareStage = PrepareStage.Copy,
  ) : TrimPhase

  data object Ready : TrimPhase

  data class Unavailable(
    val reason: Why,
  ) : TrimPhase {
    enum class Why { Gone, NotReady }
  }

  data class TooShort(
    val seconds: Int,
  ) : TrimPhase

  data class Failed(
    val error: MediaError?,
  ) : TrimPhase
}

internal val TrimStop.phase: TrimPhase
  get() =
    when (this) {
      TrimStop.NotReady -> TrimPhase.Unavailable(TrimPhase.Unavailable.Why.NotReady)
      TrimStop.Gone -> TrimPhase.Unavailable(TrimPhase.Unavailable.Why.Gone)
      is TrimStop.TooShort -> TrimPhase.TooShort(length.inWholeSeconds.toInt())
      is TrimStop.Failed -> TrimPhase.Failed(error)
    }

/**
 * [fraction] is never taken back within a [stage]. It starts again only when the download gives way to the copy, and a
 * download after the copy has made progress is ignored.
 */
internal fun TrimPhase.preparedTo(
  stage: PrepareStage?,
  fraction: Float?,
): TrimPhase {
  if (this != TrimPhase.Opening && this !is TrimPhase.Preparing) return this
  val before = this as? TrimPhase.Preparing
  val now = stage ?: before?.stage ?: PrepareStage.Copy
  return when {
    before == null || now.ordinal > before.stage.ordinal -> TrimPhase.Preparing(fraction, now)
    now.ordinal < before.stage.ordinal -> if (before.fraction == null) TrimPhase.Preparing(fraction, now) else this
    else -> TrimPhase.Preparing(listOfNotNull(before.fraction, fraction).maxOrNull(), now)
  }
}
