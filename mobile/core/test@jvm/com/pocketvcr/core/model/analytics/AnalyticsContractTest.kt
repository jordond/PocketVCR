package com.pocketvcr.core.model.analytics

import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import com.pocketvcr.coreModule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Holds the usage counts' contract with packages/shared:
 * contract/analytics/events.json holds one of every event, and the app must write each exactly so. The zod
 * schema's test asserts the server stores every one of them, and that the file holds every event and every
 * property the schema lists.
 */
class AnalyticsContractTest {
  private val file = File(coreModule, "../../contract/analytics/events.json").canonicalFile

  // In the fixture's order.
  private val written: List<AnalyticsEvent> =
    listOf(
      AnalyticsEvent.AppOpened(
        cold = true,
        DaysBucket.UnderAWeek,
        mapOf(ExperimentKey("shelf-button") to ExperimentVariant("flyer")),
        CountBucket.Few,
      ),
      AnalyticsEvent.ScreenView(ScreenKind.Shelf),
      AnalyticsEvent.IntroFinished(completed = true, lastCard = 3, replay = false),
      AnalyticsEvent.MediaAccessAnswered(MediaAccessAnswer.Limited),
      AnalyticsEvent.VideosPicked(
        PickFrom.SystemPicker,
        CountBucket.Several,
        DurationBucket.UnderTenMinutes,
        hasPortrait = true,
      ),
      AnalyticsEvent.TapeCreated(CountBucket.Several),
      AnalyticsEvent.TapePlayed(first = true, CountBucket.Several),
      AnalyticsEvent.DeckSession(
        watched = DurationBucket.UnderTwoMinutes,
        reachedEnd = false,
        rewinds = 2,
        fastForwards = 1,
        pictureSearches = 0,
        pauses = 3,
        fullscreenUsed = true,
        remoteOpened = false,
      ),
      AnalyticsEvent.ExportStarted(
        CopyQuality.P720,
        onScreenText = true,
        watermark = true,
        leader = true,
        ownText = true,
        FormatKind.Vhs,
        hiss = true,
      ),
      AnalyticsEvent.ExportFinished(
        outcome = ExportOutcome.Failed,
        quality = CopyQuality.P720,
        onScreenText = true,
        watermark = true,
        videos = CountBucket.Several,
        duration = DurationBucket.UnderTenMinutes,
        elapsed = DurationBucket.UnderTwoMinutes,
        wentToBackground = true,
        leader = true,
        ownText = true,
        format = FormatKind.Betamax,
        hiss = true,
        error = FailureKind.NoSpace,
      ),
      AnalyticsEvent.ExportFinished(
        outcome = ExportOutcome.Done,
        quality = CopyQuality.P1080,
        onScreenText = false,
        watermark = false,
        videos = CountBucket.One,
        duration = DurationBucket.UnderHalfMinute,
        elapsed = DurationBucket.UnderHalfMinute,
        wentToBackground = false,
        leader = false,
        ownText = false,
        format = FormatKind.Broadcast,
        hiss = false,
      ),
      AnalyticsEvent.CopySaved,
      AnalyticsEvent.CopyShared,
      AnalyticsEvent.GateShown(GateKind.Quality, ScreenKind.Export),
      AnalyticsEvent.GateClosed(GateKind.Quality, GateOutcome.NotNow),
      AnalyticsEvent.StoreOpened(StoreDoor.FootButton),
      AnalyticsEvent.PromoShown("winter-decks", "shelf_flyer"),
      AnalyticsEvent.PromoTapped("winter-decks", "shelf_flyer"),
      AnalyticsEvent.PromoPutAway("winter-decks", "shelf_flyer"),
      AnalyticsEvent.StoreItemViewed("pack:RecRoom"),
      AnalyticsEvent.PurchaseStarted("card", PurchaseFrom.Gate),
      AnalyticsEvent.PurchaseFinished("card", PurchaseOutcome.Failed, BillingFailureKind.Network),
      AnalyticsEvent.PurchaseFinished("bundle:decks", PurchaseOutcome.Bought),
      AnalyticsEvent.RestoreFinished(RestoreKind.Failed, BillingFailureKind.Store),
      AnalyticsEvent.RestoreFinished(RestoreKind.Restored),
      AnalyticsEvent.PlaybackFailed(FailureKind.Unsupported),
      AnalyticsEvent.LookSaved(
        tracking = true,
        wear = false,
        speed = true,
        shape = false,
        glass = false,
        hiss = false,
        format = true,
        resetUsed = false,
      ),
      AnalyticsEvent.LabelSaved(title = true, sleeve = false, artwork = true, date = false),
      AnalyticsEvent.TrimSaved(startMoved = true, endMoved = false),
      AnalyticsEvent.TapeEdited(TapeEdit.VideosReordered),
      AnalyticsEvent.ShelfChanged(view = "grid"),
      AnalyticsEvent.ShelfChanged(order = "date_shot"),
      AnalyticsEvent.SettingChanged(SettingKey.DefaultSpeed, "ep"),
      AnalyticsEvent.DeckStyleChanged("rec_room", owned = true),
      AnalyticsEvent.SoundSetChanged("match_deck", owned = true),
      AnalyticsEvent.AppIconChanged("rental", owned = false),
      AnalyticsEvent.ShelfCleared(CountBucket.Many),
      AnalyticsEvent.PricesFailed,
      AnalyticsEvent.ReviewPromptRequested,
      AnalyticsEvent.RateAppTapped,
      AnalyticsEvent.IntroReplayed,
      AnalyticsEvent.LegalOpened(LegalPage.Privacy),
      AnalyticsEvent.SupportIdCopied,
      AnalyticsEvent.DeletionRequestStarted,
      AnalyticsEvent.CrashReportsChanged(on = false),
      AnalyticsEvent.LicencesOpened,
      AnalyticsEvent.CopyStoried,
      AnalyticsEvent.LookSaved(
        tracking = false,
        wear = false,
        speed = false,
        shape = false,
        glass = false,
        hiss = true,
        format = false,
        resetUsed = false,
      ),
    )

  private val fixture: List<JsonObject>
    get() =
      Json
        .parseToJsonElement(file.readText())
        .jsonObject
        .getValue("events")
        .jsonArray
        .map { it.jsonObject }

  @Test
  fun everyEvent_isWrittenAsTheFixtureHoldsIt() {
    assertTrue(file.isFile, "no $file")
    val expected = fixture.map { it.getValue("name").jsonPrimitive.content to it.getValue("props").jsonObject }

    assertEquals(expected, written.map { it.name to it.props })
  }

  @Test
  fun everyEnum_writesItsValuesAsTheSchemaListsThem() {
    assertEquals(
      listOf(
        "intro",
        "shelf",
        "video_grid",
        "label_maker",
        "tape_contents",
        "trim",
        "player",
        "export",
        "store",
        "card",
        "category",
        "pack",
        "own_store",
        "joined",
        "settings",
        "deck",
        "app_icon",
        "licences",
      ),
      ScreenKind.entries.map { it.wire },
    )
    assertEquals(
      listOf("shelf", "quality", "watermark", "icons", "text", "members_pack"),
      GateKind.entries.map { it.wire },
    )
    assertEquals(listOf("480", "720", "1080", "2160"), CopyQuality.entries.map { it.wire })
    assertEquals(
      listOf("settings", "shelf_count", "foot_button", "flyer", "done_offer", "snackbar", "chooser"),
      StoreDoor.entries.map { it.wire },
    )
    assertEquals(
      listOf(
        "unreadable",
        "unsupported",
        "no_space",
        "interrupted",
        "busy",
        "unknown",
      ),
      FailureKind.entries.map {
        it.wire
      },
    )
    assertEquals(listOf("unavailable", "not_allowed", "network", "store"), BillingFailureKind.entries.map { it.wire })
    assertEquals(
      listOf(
        "auto_play",
        "auto_rewind",
        "sounds",
        "vibration",
        "default_speed",
        "default_wear",
        "tv_glass",
        "osd",
        "date_stamp",
        "zoom",
      ),
      SettingKey.entries.map { it.wire },
    )
  }
}
