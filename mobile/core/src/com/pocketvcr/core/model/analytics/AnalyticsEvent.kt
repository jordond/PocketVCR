package com.pocketvcr.core.model.analytics

import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Lists every usage count. Each event carries only the properties `packages/shared/src/analytics-events.ts`
 * lists for its [name], and `contract/analytics/events.json` holds one of each (`AnalyticsContractTest`).
 * The server drops an event or a property it does not know.
 */
internal sealed interface AnalyticsEvent {
  val name: String

  val props: JsonObject

  data class AppOpened(
    val cold: Boolean,
    val daysSinceFirstOpen: DaysBucket,
    val arms: Map<ExperimentKey, ExperimentVariant>,
    val tapesOnShelf: CountBucket,
  ) : AnalyticsEvent {
    override val name get() = "app_opened"
    override val props
      get() =
        props {
          put("start", if (cold) "cold" else "warm")
          put("days", daysSinceFirstOpen.wire)
          put("arms", buildJsonObject { arms.forEach { (key, arm) -> put(key.value, arm.value) } })
          put("tapes", tapesOnShelf.wire)
        }
  }

  data class ScreenView(
    val screen: ScreenKind,
  ) : AnalyticsEvent {
    override val name get() = "screen_view"
    override val props get() = props { put("screen", screen.wire) }
  }

  data class IntroFinished(
    val completed: Boolean,
    val lastCard: Int,
    // Opened again from Settings.
    val replay: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "intro_finished"
    override val props
      get() =
        props {
          put("outcome", if (completed) "completed" else "skipped")
          put("card", lastCard.coerceIn(0, MaxIntroCard))
          put("replay", replay)
        }
  }

  data class MediaAccessAnswered(
    val answer: MediaAccessAnswer,
  ) : AnalyticsEvent {
    override val name get() = "media_access_answered"
    override val props get() = props { put("answer", answer.wire) }
  }

  data class VideosPicked(
    val source: PickFrom,
    val count: CountBucket,
    val totalDuration: DurationBucket,
    val hasPortrait: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "videos_picked"
    override val props
      get() =
        props {
          put("source", source.wire)
          put("count", count.wire)
          put("duration", totalDuration.wire)
          put("portrait", hasPortrait)
        }
  }

  data class TapeCreated(
    val videos: CountBucket,
  ) : AnalyticsEvent {
    override val name get() = "tape_created"
    override val props get() = props { put("videos", videos.wire) }
  }

  data class TapePlayed(
    // The first tape this install ever played.
    val first: Boolean,
    val videos: CountBucket,
  ) : AnalyticsEvent {
    override val name get() = "tape_played"
    override val props
      get() =
        props {
          put("first", first)
          put("videos", videos.wire)
        }
  }

  /**
   * Records one sitting at the deck, on eject or on leaving the player. No event per key press.
   */
  data class DeckSession(
    val watched: DurationBucket,
    val reachedEnd: Boolean,
    val rewinds: Int,
    val fastForwards: Int,
    val pictureSearches: Int,
    val pauses: Int,
    val fullscreenUsed: Boolean,
    val remoteOpened: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "deck_session"
    override val props
      get() =
        props {
          put("watched", watched.wire)
          put("ended", reachedEnd)
          put("rewinds", rewinds.presses)
          put("fast_forwards", fastForwards.presses)
          put("searches", pictureSearches.presses)
          put("pauses", pauses.presses)
          put("fullscreen", fullscreenUsed)
          put("remote", remoteOpened)
        }
  }

  data class ExportStarted(
    val quality: CopyQuality,
    val onScreenText: Boolean,
    val watermark: Boolean,
    val leader: Boolean,
    val ownText: Boolean,
    val format: FormatKind,
    val hiss: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "export_started"
    override val props
      get() =
        props {
          put("quality", quality.wire)
          put("text", onScreenText)
          put("watermark", watermark)
          put("leader", leader)
          put("own_text", ownText)
          put("format", format.wire)
          put("hiss", hiss)
        }
  }

  data class ExportFinished(
    val outcome: ExportOutcome,
    val quality: CopyQuality,
    val onScreenText: Boolean,
    val watermark: Boolean,
    val videos: CountBucket,
    val duration: DurationBucket,
    val elapsed: DurationBucket,
    val wentToBackground: Boolean,
    val leader: Boolean,
    val ownText: Boolean,
    val format: FormatKind,
    val hiss: Boolean,
    val error: FailureKind? = null,
  ) : AnalyticsEvent {
    override val name get() = "export_finished"
    override val props
      get() =
        props {
          put("outcome", outcome.wire)
          put("quality", quality.wire)
          put("text", onScreenText)
          put("watermark", watermark)
          put("videos", videos.wire)
          put("duration", duration.wire)
          put("elapsed", elapsed.wire)
          put("background", wentToBackground)
          put("leader", leader)
          put("own_text", ownText)
          put("format", format.wire)
          put("hiss", hiss)
          error?.let { put("error", it.wire) }
        }
  }

  data object CopySaved : AnalyticsEvent {
    override val name get() = "copy_saved"
    override val props get() = NoProps
  }

  data object CopyShared : AnalyticsEvent {
    override val name get() = "copy_shared"
    override val props get() = NoProps
  }

  data object CopyStoried : AnalyticsEvent {
    override val name get() = "copy_storied"
    override val props get() = NoProps
  }

  data class GateShown(
    val gate: GateKind,
    val screen: ScreenKind,
  ) : AnalyticsEvent {
    override val name get() = "gate_shown"
    override val props
      get() =
        props {
          put("gate", gate.wire)
          put("screen", screen.wire)
        }
  }

  data class GateClosed(
    val gate: GateKind,
    val outcome: GateOutcome,
  ) : AnalyticsEvent {
    override val name get() = "gate_closed"
    override val props
      get() =
        props {
          put("gate", gate.wire)
          put("outcome", outcome.wire)
        }
  }

  data class StoreOpened(
    val door: StoreDoor,
  ) : AnalyticsEvent {
    override val name get() = "store_opened"
    override val props get() = props { put("door", door.wire) }
  }

  data class PromoShown(
    val promo: String,
    val placement: String,
  ) : AnalyticsEvent {
    override val name get() = "promo_shown"
    override val props get() = promoProps(promo, placement)
  }

  data class PromoTapped(
    val promo: String,
    val placement: String,
  ) : AnalyticsEvent {
    override val name get() = "promo_tapped"
    override val props get() = promoProps(promo, placement)
  }

  data class PromoPutAway(
    val promo: String,
    val placement: String,
  ) : AnalyticsEvent {
    override val name get() = "promo_put_away"
    override val props get() = promoProps(promo, placement)
  }

  data class StoreItemViewed(
    val item: String,
  ) : AnalyticsEvent {
    override val name get() = "store_item_viewed"
    override val props get() = props { put("item", item) }
  }

  data class PurchaseStarted(
    val item: String,
    val from: PurchaseFrom,
  ) : AnalyticsEvent {
    override val name get() = "purchase_started"
    override val props
      get() =
        props {
          put("item", item)
          put("from", from.wire)
        }
  }

  data class PurchaseFinished(
    val item: String,
    val outcome: PurchaseOutcome,
    val failure: BillingFailureKind? = null,
  ) : AnalyticsEvent {
    override val name get() = "purchase_finished"
    override val props
      get() =
        props {
          put("item", item)
          put("outcome", outcome.wire)
          failure?.let { put("failure", it.wire) }
        }
  }

  data class RestoreFinished(
    val outcome: RestoreKind,
    val failure: BillingFailureKind? = null,
  ) : AnalyticsEvent {
    override val name get() = "restore_finished"
    override val props
      get() =
        props {
          put("outcome", outcome.wire)
          failure?.let { put("failure", it.wire) }
        }
  }

  data class PlaybackFailed(
    val error: FailureKind,
  ) : AnalyticsEvent {
    override val name get() = "playback_failed"
    override val props get() = props { put("error", error.wire) }
  }

  /**
   * Records, on closing the remote or the picture controls, which controls moved. Never to what.
   */
  data class LookSaved(
    val tracking: Boolean,
    val wear: Boolean,
    val speed: Boolean,
    val shape: Boolean,
    val glass: Boolean,
    val hiss: Boolean,
    val format: Boolean,
    val resetUsed: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "look_saved"
    override val props
      get() =
        props {
          put("tracking", tracking)
          put("wear", wear)
          put("speed", speed)
          put("shape", shape)
          put("glass", glass)
          put("hiss", hiss)
          put("format", format)
          put("reset", resetUsed)
        }
  }

  /**
   * Records which parts of a label changed. Never its text.
   */
  data class LabelSaved(
    val title: Boolean,
    val sleeve: Boolean,
    val artwork: Boolean,
    val date: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "label_saved"
    override val props
      get() =
        props {
          put("title", title)
          put("sleeve", sleeve)
          put("artwork", artwork)
          put("date", date)
        }
  }

  data class TrimSaved(
    val startMoved: Boolean,
    val endMoved: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "trim_saved"
    override val props
      get() =
        props {
          put("start", startMoved)
          put("end", endMoved)
        }
  }

  data class TapeEdited(
    val action: TapeEdit,
  ) : AnalyticsEvent {
    override val name get() = "tape_edited"
    override val props get() = props { put("action", action.wire) }
  }

  /**
   * Carries whichever of the shelf's view and order changed. The other is null.
   */
  data class ShelfChanged(
    val view: String? = null,
    val order: String? = null,
  ) : AnalyticsEvent {
    override val name get() = "shelf_changed"
    override val props
      get() =
        props {
          view?.let { put("view", it) }
          order?.let { put("order", it) }
        }
  }

  data class SettingChanged(
    val key: SettingKey,
    val value: String,
  ) : AnalyticsEvent {
    override val name get() = "setting_changed"
    override val props
      get() =
        props {
          put("key", key.wire)
          put("value", value)
        }
  }

  data class DeckStyleChanged(
    val value: String,
    val owned: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "deck_style_changed"
    override val props get() = choiceProps(value, owned)
  }

  data class SoundSetChanged(
    val value: String,
    val owned: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "sound_set_changed"
    override val props get() = choiceProps(value, owned)
  }

  data class AppIconChanged(
    val value: String,
    val owned: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "app_icon_changed"
    override val props get() = choiceProps(value, owned)
  }

  data class ShelfCleared(
    val tapes: CountBucket,
  ) : AnalyticsEvent {
    override val name get() = "shelf_cleared"
    override val props get() = props { put("tapes", tapes.wire) }
  }

  data object PricesFailed : AnalyticsEvent {
    override val name get() = "prices_failed"
    override val props get() = NoProps
  }

  /**
   * Never tells whether the store showed its rating dialog: the store does not say.
   */
  data object ReviewPromptRequested : AnalyticsEvent {
    override val name get() = "review_prompt_requested"
    override val props get() = NoProps
  }

  data object RateAppTapped : AnalyticsEvent {
    override val name get() = "rate_app_tapped"
    override val props get() = NoProps
  }

  data object IntroReplayed : AnalyticsEvent {
    override val name get() = "intro_replayed"
    override val props get() = NoProps
  }

  data class LegalOpened(
    val page: LegalPage,
  ) : AnalyticsEvent {
    override val name get() = "legal_opened"
    override val props get() = props { put("page", page.wire) }
  }

  data object SupportIdCopied : AnalyticsEvent {
    override val name get() = "support_id_copied"
    override val props get() = NoProps
  }

  data object DeletionRequestStarted : AnalyticsEvent {
    override val name get() = "deletion_request_started"
    override val props get() = NoProps
  }

  data class CrashReportsChanged(
    val on: Boolean,
  ) : AnalyticsEvent {
    override val name get() = "crash_reports_changed"
    override val props get() = props { put("on", on) }
  }

  data object LicencesOpened : AnalyticsEvent {
    override val name get() = "licences_opened"
    override val props get() = NoProps
  }
}

private const val MaxIntroCard = 20
private const val MaxPresses = 999

private val NoProps = JsonObject(emptyMap())

private inline fun props(build: JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject(build)

private val Int.presses: Int get() = coerceIn(0, MaxPresses)

private fun promoProps(
  promo: String,
  placement: String,
): JsonObject =
  props {
    put("promo", promo)
    put("placement", placement)
  }

private fun choiceProps(
  value: String,
  owned: Boolean,
): JsonObject =
  props {
    put("value", value)
    put("owned", owned)
  }

private val Hump = Regex("(?<=[a-z0-9])(?=[A-Z])")
private val NotToken = Regex("[^a-z0-9]+")
private const val MaxToken = 24

/**
 * Turns an enum's name into the lowercase token a usage count carries: `RecRoom` is `rec_room`, `SP` is `sp`.
 * Give it only a name from the code, never text the user typed.
 */
internal fun token(name: String): String =
  name
    .replace(Hump, "_")
    .lowercase()
    .replace(NotToken, "_")
    .trim('_')
    .take(MaxToken)
    .trimEnd('_')

internal fun token(on: Boolean): String = if (on) "on" else "off"
