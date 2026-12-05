package com.pocketvcr.core.model.analytics

import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.StoreItem

/*
 * Each `wire` value is listed in `packages/shared/src/analytics-events.ts`. The server drops a value it does
 * not list.
 */
internal enum class ScreenKind(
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

internal enum class MediaAccessAnswer(
  val wire: String,
) {
  Full("full"),
  Limited("limited"),
  Denied("denied"),
}

internal enum class PickFrom(
  val wire: String,
) {
  SystemPicker("picker"),
  Grid("grid"),
  AddToTape("add_to_tape"),
}

internal enum class CopyQuality(
  val wire: String,
) {
  P480("480"),
  P720("720"),
  P1080("1080"),
  P2160("2160"),
}

internal enum class FormatKind(
  val wire: String,
) {
  Vhs("vhs"),
  Betamax("betamax"),
  Hi8("hi8"),
  Cctv("cctv"),
  Broadcast("broadcast"),
}

internal val TapeFormat.counted: FormatKind
  get() =
    when (this) {
      TapeFormat.Vhs -> FormatKind.Vhs
      TapeFormat.Betamax -> FormatKind.Betamax
      TapeFormat.Hi8 -> FormatKind.Hi8
      TapeFormat.Cctv -> FormatKind.Cctv
      TapeFormat.Broadcast -> FormatKind.Broadcast
    }

internal val ExportQuality.counted: CopyQuality
  get() =
    when (this) {
      ExportQuality.P480 -> CopyQuality.P480
      ExportQuality.P720 -> CopyQuality.P720
      ExportQuality.P1080 -> CopyQuality.P1080
      ExportQuality.P2160 -> CopyQuality.P2160
    }

internal enum class ExportOutcome(
  val wire: String,
) {
  Done("done"),
  Failed("failed"),
  Cancelled("cancelled"),
}

/**
 * Counts a failure by kind alone. Sentry keeps the detail.
 */
internal enum class FailureKind(
  val wire: String,
) {
  Unreadable("unreadable"),
  Unsupported("unsupported"),
  NoSpace("no_space"),
  Interrupted("interrupted"),
  Busy("busy"),
  Unknown("unknown"),
}

internal val MediaError.counted: FailureKind
  get() =
    when (this) {
      MediaError.Unreadable -> FailureKind.Unreadable
      MediaError.Unsupported -> FailureKind.Unsupported
      MediaError.NoSpace -> FailureKind.NoSpace
      MediaError.Interrupted -> FailureKind.Interrupted
      MediaError.Busy -> FailureKind.Busy
      is MediaError.Unknown -> FailureKind.Unknown
    }

internal enum class GateKind(
  val wire: String,
) {
  Shelf("shelf"),
  Quality("quality"),
  Watermark("watermark"),
  Icons("icons"),
  Text("text"),
  MembersPack("members_pack"),
}

internal val Gate.counted: GateKind
  get() =
    when (this) {
      Gate.Shelf -> GateKind.Shelf
      Gate.Quality -> GateKind.Quality
      Gate.Watermark -> GateKind.Watermark
      Gate.Icons -> GateKind.Icons
      Gate.Text -> GateKind.Text
      Gate.MembersPack -> GateKind.MembersPack
    }

internal enum class GateOutcome(
  val wire: String,
) {
  Bought("bought"),
  NotNow("not_now"),
  Dismissed("dismissed"),
}

internal enum class StoreDoor(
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

internal enum class PurchaseFrom(
  val wire: String,
) {
  Gate("gate"),
  CardPage("card_page"),
  PackPage("pack_page"),
  Own("own"),
}

internal enum class PurchaseOutcome(
  val wire: String,
) {
  Bought("bought"),
  Cancelled("cancelled"),
  Failed("failed"),
  OnHold("on_hold"),
}

internal enum class BillingFailureKind(
  val wire: String,
) {
  Unavailable("unavailable"),
  NotAllowed("not_allowed"),
  Network("network"),
  Store("store"),
}

internal val BillingFailure.counted: BillingFailureKind
  get() =
    when (this) {
      BillingFailure.Unavailable -> BillingFailureKind.Unavailable
      BillingFailure.NotAllowed -> BillingFailureKind.NotAllowed
      BillingFailure.Network -> BillingFailureKind.Network
      BillingFailure.Store -> BillingFailureKind.Store
    }

internal enum class RestoreKind(
  val wire: String,
) {
  Restored("restored"),
  Nothing("nothing"),
  Failed("failed"),
}

internal enum class TapeEdit(
  val wire: String,
) {
  VideosAdded("videos_added"),
  VideosRemoved("videos_removed"),
  VideosReordered("videos_reordered"),
  TapeDeleted("tape_deleted"),
}

internal enum class SettingKey(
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

internal enum class LegalPage(
  val wire: String,
) {
  Privacy("privacy"),
  Terms("terms"),
}

/**
 * Writes the item in the grammar of a promo's target: `card`, `own_the_store`, `bundle:decks`, `pack:RecRoom`.
 */
internal val StoreItem.counted: String get() = StoreTarget.of(this).text
