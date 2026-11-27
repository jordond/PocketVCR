package com.pocketvcr.core.domain.analytics

import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem

/*
 * The values a usage count's property can take, each with its name on the wire. They are the lists
 * of `packages/shared/src/analytics-events.ts`; `contract/analytics/events.json` holds one of each
 * event, and the server drops a value it does not list.
 */

/** The app's screens, as a `screen_view` names them. */
enum class Screen(
  val wire: String,
) {
  Intro("intro"),
  Shelf("shelf"),
  VideoGrid("video_grid"),
  LabelMaker("label_maker"),
  TapeContents("tape_contents"),
  Trim("trim"),
  Player("player"),
  Export("export"),
  Store("store"),
  Card("card"),
  Category("category"),
  Pack("pack"),
  OwnStore("own_store"),
  Joined("joined"),
  Settings("settings"),
  Deck("deck"),
  AppIcon("app_icon"),
  Licences("licences"),
}

enum class MediaAccessAnswer(
  val wire: String,
) {
  Full("full"),
  Limited("limited"),
  Denied("denied"),
}

/** Where videos were picked from. */
enum class PickSource(
  val wire: String,
) {
  SystemPicker("picker"),
  Grid("grid"),
  AddToTape("add_to_tape"),
}

enum class CopyQuality(
  val wire: String,
) {
  P480("480"),
  P720("720"),
  P1080("1080"),
}

val ExportQuality.counted: CopyQuality
  get() =
    when (this) {
      ExportQuality.P480 -> CopyQuality.P480
      ExportQuality.P720 -> CopyQuality.P720
      ExportQuality.P1080 -> CopyQuality.P1080
    }

enum class ExportOutcome(
  val wire: String,
) {
  Done("done"),
  Failed("failed"),
  Cancelled("cancelled"),
}

/** What went wrong with a tape or a copy, by kind alone. Sentry keeps the detail. */
enum class FailureKind(
  val wire: String,
) {
  Unreadable("unreadable"),
  Unsupported("unsupported"),
  NoSpace("no_space"),
  Interrupted("interrupted"),
  Busy("busy"),
  Unknown("unknown"),
}

val MediaError.counted: FailureKind
  get() =
    when (this) {
      MediaError.Unreadable -> FailureKind.Unreadable
      MediaError.Unsupported -> FailureKind.Unsupported
      MediaError.NoSpace -> FailureKind.NoSpace
      MediaError.Interrupted -> FailureKind.Interrupted
      MediaError.Busy -> FailureKind.Busy
      is MediaError.Unknown -> FailureKind.Unknown
    }

enum class GateKind(
  val wire: String,
) {
  Shelf("shelf"),
  Quality("quality"),
  Watermark("watermark"),
  Icons("icons"),
}

val Gate.counted: GateKind
  get() =
    when (this) {
      Gate.Shelf -> GateKind.Shelf
      Gate.Quality -> GateKind.Quality
      Gate.Watermark -> GateKind.Watermark
      Gate.Icons -> GateKind.Icons
    }

enum class GateOutcome(
  val wire: String,
) {
  Bought("bought"),
  NotNow("not_now"),
  Dismissed("dismissed"),
}

/** The doors into the store. */
enum class StoreDoor(
  val wire: String,
) {
  Settings("settings"),
  ShelfCount("shelf_count"),
  FootButton("foot_button"),
  Flyer("flyer"),
  DoneOffer("done_offer"),
  Snackbar("snackbar"),
  Chooser("chooser"),
}

enum class PurchaseFrom(
  val wire: String,
) {
  Gate("gate"),
  CardPage("card_page"),
  PackPage("pack_page"),
  Own("own"),
}

enum class PurchaseOutcome(
  val wire: String,
) {
  Bought("bought"),
  Cancelled("cancelled"),
  Failed("failed"),
  OnHold("on_hold"),
}

enum class BillingFailureKind(
  val wire: String,
) {
  Unavailable("unavailable"),
  NotAllowed("not_allowed"),
  Network("network"),
  Store("store"),
}

val BillingFailure.counted: BillingFailureKind
  get() =
    when (this) {
      BillingFailure.Unavailable -> BillingFailureKind.Unavailable
      BillingFailure.NotAllowed -> BillingFailureKind.NotAllowed
      BillingFailure.Network -> BillingFailureKind.Network
      BillingFailure.Store -> BillingFailureKind.Store
    }

enum class RestoreKind(
  val wire: String,
) {
  Restored("restored"),
  Nothing("nothing"),
  Failed("failed"),
}

enum class TapeEdit(
  val wire: String,
) {
  VideosAdded("videos_added"),
  VideosRemoved("videos_removed"),
  VideosReordered("videos_reordered"),
  TapeDeleted("tape_deleted"),
}

enum class SettingKey(
  val wire: String,
) {
  AutoPlay("auto_play"),
  AutoRewind("auto_rewind"),
  Sounds("sounds"),
  Vibration("vibration"),
  DefaultSpeed("default_speed"),
  DefaultWear("default_wear"),
  TvGlass("tv_glass"),
  Osd("osd"),
  DateStamp("date_stamp"),
  Zoom("zoom"),
}

enum class LegalPage(
  val wire: String,
) {
  Privacy("privacy"),
  Terms("terms"),
}

/**
 * What the store sells as a usage count names it, in the grammar of a promo's target
 * (`StoreTarget`): `card`, `own_the_store`, `bundle:decks`, `pack:RecRoom`.
 */
val StoreItem.counted: String
  get() =
    when (this) {
      StoreItem.Card -> "card"
      StoreItem.OwnTheStore -> "own_the_store"
      is StoreItem.Bundle -> "bundle:${kind.counted}"
      is StoreItem.OfPack -> "pack:${pack.name}"
    }

private val PackKind.counted: String get() = name.lowercase()
