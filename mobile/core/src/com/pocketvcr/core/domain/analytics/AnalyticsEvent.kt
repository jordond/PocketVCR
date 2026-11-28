package com.pocketvcr.core.domain.analytics

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Everything the app counts. The list is closed: each event is a class here, with the properties
 * `packages/shared/src/analytics-events.ts` lists for its [name] and nothing else, and
 * `contract/analytics/events.json` holds one of each as it is written (`AnalyticsContractTest`).
 * An event the server does not know, or a property outside its list, is dropped there.
 */
sealed interface AnalyticsEvent {
  val name: String

  val props: JsonObject

  // P0: does a new install get to a tape, a copy, a purchase.

  /** The app came to the front: its first showing since launch ([cold]) or a return. */
  data class AppOpened(
    val cold: Boolean,
    val daysSinceFirstOpen: DaysBucket,
    /** The experiments this install is in, key to arm. */
    val arms: Map<String, String>,
    val tapesOnShelf: CountBucket,
  ) : AnalyticsEvent {
    override val name get() = "app_opened"
    override val props
      get() =
        props {
          put("start", if (cold) "cold" else "warm")
          put("days", daysSinceFirstOpen.wire)
          put("arms", buildJsonObject { arms.forEach { (key, arm) -> put(key, arm) } })
          put("tapes", tapesOnShelf.wire)
        }
  }

  data class ScreenView(
    val screen: Screen,
  ) : AnalyticsEvent {
    override val name get() = "screen_view"
    override val props get() = props { put("screen", screen.wire) }
  }

  data class IntroFinished(
    val completed: Boolean,
    /** The index of the card that was showing. */
    val lastCard: Int,
    /** Opened again from Settings. */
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
    val source: PickSource,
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
    /** The first tape this install ever played. */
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

  /** One sitting at the deck, recorded on eject or on leaving the player: no event per key press. */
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
  ) : AnalyticsEvent {
    override val name get() = "export_started"
    override val props
      get() =
        props {
          put("quality", quality.wire)
          put("text", onScreenText)
          put("watermark", watermark)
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

  data class GateShown(
    val gate: GateKind,
    val screen: Screen,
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

  /** [item] is a store target as text: `card`, `own_the_store`, `bundle:decks`, `pack:RecRoom`. */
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

  // P1: which features are used.

  /** Recorded on closing the remote or the picture controls: which controls moved, never to what. */
  data class LookSaved(
    val tracking: Boolean,
    val wear: Boolean,
    val speed: Boolean,
    val shape: Boolean,
    val glass: Boolean,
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
          put("format", format)
          put("reset", resetUsed)
        }
  }

  /** Which parts of a label changed. Never its text. */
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

  /** The shelf's view or its order changed: whichever is not null. */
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

  /** [value] is an enum's name or a flag as a short token, see [token]. */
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

  // P2

  /** The app asked the store for its rating dialog. Whether the store showed it is never known. */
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
 * An enum's name as the short lowercase token a usage count carries: `RecRoom` is `rec_room`, `SP`
 * is `sp`. Only ever given a name from the code, never text the user typed.
 */
fun token(name: String): String =
  name
    .replace(Hump, "_")
    .lowercase()
    .replace(NotToken, "_")
    .trim('_')
    .take(MaxToken)
    .trimEnd('_')

fun token(on: Boolean): String = if (on) "on" else "off"
