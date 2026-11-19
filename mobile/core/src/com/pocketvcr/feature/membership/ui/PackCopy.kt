package com.pocketvcr.feature.membership.ui

import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.bundle_owned_decks
import com.pocketvcr.resources.bundle_owned_formats
import com.pocketvcr.resources.bundle_owned_sleeves
import com.pocketvcr.resources.bundle_owned_sounds
import com.pocketvcr.resources.category_decks_tagline
import com.pocketvcr.resources.category_formats_tagline
import com.pocketvcr.resources.category_sleeves_tagline
import com.pocketvcr.resources.category_sounds_tagline
import com.pocketvcr.resources.pack_action_sleeves_about
import com.pocketvcr.resources.pack_betamax_about
import com.pocketvcr.resources.pack_broadcast_about
import com.pocketvcr.resources.pack_camcorder_about
import com.pocketvcr.resources.pack_camcorder_sounds_about
import com.pocketvcr.resources.pack_cctv_about
import com.pocketvcr.resources.pack_combo_about
import com.pocketvcr.resources.pack_combo_sounds_about
import com.pocketvcr.resources.pack_edit_bay_about
import com.pocketvcr.resources.pack_edit_bay_sounds_about
import com.pocketvcr.resources.pack_hi8_about
import com.pocketvcr.resources.pack_horror_sleeves_about
import com.pocketvcr.resources.pack_owned_decks
import com.pocketvcr.resources.pack_owned_formats
import com.pocketvcr.resources.pack_owned_sleeves
import com.pocketvcr.resources.pack_owned_sounds
import com.pocketvcr.resources.pack_plain_sleeves_about
import com.pocketvcr.resources.pack_rec_room_about
import com.pocketvcr.resources.pack_rental_about
import com.pocketvcr.resources.pack_rental_sounds_about
import com.pocketvcr.resources.pack_tag_deck
import com.pocketvcr.resources.pack_tag_format
import com.pocketvcr.resources.pack_tag_sleeve
import com.pocketvcr.resources.pack_tag_sound
import com.pocketvcr.resources.pack_top_loader_sounds_about
import com.pocketvcr.resources.pack_vhs_about
import com.pocketvcr.resources.pack_wedding_sleeves_about
import com.pocketvcr.resources.pack_workout_sleeves_about
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.resources.store_packs_formats
import com.pocketvcr.resources.store_packs_sleeves
import com.pocketvcr.resources.store_packs_sounds
import com.pocketvcr.ui.theme.Ground
import org.jetbrains.compose.resources.StringResource

internal val PackKind.tagline: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.category_decks_tagline
      PackKind.Formats -> Res.string.category_formats_tagline
      PackKind.Sleeves -> Res.string.category_sleeves_tagline
      PackKind.Sounds -> Res.string.category_sounds_tagline
    }

/** The tag over a pack's name on its page and on its takeover. */
internal val PackKind.packTag: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.pack_tag_deck
      PackKind.Formats -> Res.string.pack_tag_format
      PackKind.Sleeves -> Res.string.pack_tag_sleeve
      PackKind.Sounds -> Res.string.pack_tag_sound
    }

internal val PackKind.ownedCaption: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.pack_owned_decks
      PackKind.Formats -> Res.string.pack_owned_formats
      PackKind.Sleeves -> Res.string.pack_owned_sleeves
      PackKind.Sounds -> Res.string.pack_owned_sounds
    }

/** What a kind's bundle's takeover says once it is bought. */
internal val PackKind.bundleOwnedCaption: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.bundle_owned_decks
      PackKind.Formats -> Res.string.bundle_owned_formats
      PackKind.Sleeves -> Res.string.bundle_owned_sleeves
      PackKind.Sounds -> Res.string.bundle_owned_sounds
    }

/** The words of the buy button of a kind's bundle. */
internal val PackKind.bundleCopy: SaleCopy
  get() =
    when (this) {
      PackKind.Decks -> SaleCopy.DecksBundle
      PackKind.Formats -> SaleCopy.FormatsBundle
      PackKind.Sleeves -> SaleCopy.SleevesBundle
      PackKind.Sounds -> SaleCopy.SoundsBundle
    }

/** The ground of the takeover that follows a pack's purchase. */
internal val PackKind.takeover: Ground
  get() =
    when (this) {
      PackKind.Decks -> Ground.DeckTakeover
      PackKind.Formats -> Ground.FormatTakeover
      PackKind.Sleeves -> Ground.SleeveTakeover
      PackKind.Sounds -> Ground.SoundTakeover
    }

/** The sentence under the pack's name on its page. */
internal val Pack.about: StringResource
  get() =
    when (this) {
      Pack.Rental -> Res.string.pack_rental_about
      Pack.RecRoom -> Res.string.pack_rec_room_about
      Pack.Combo -> Res.string.pack_combo_about
      Pack.Camcorder -> Res.string.pack_camcorder_about
      Pack.EditBay -> Res.string.pack_edit_bay_about
      Pack.Vhs -> Res.string.pack_vhs_about
      Pack.Betamax -> Res.string.pack_betamax_about
      Pack.Hi8 -> Res.string.pack_hi8_about
      Pack.Cctv -> Res.string.pack_cctv_about
      Pack.Broadcast -> Res.string.pack_broadcast_about
      Pack.PlainSleeves -> Res.string.pack_plain_sleeves_about
      Pack.HorrorSleeves -> Res.string.pack_horror_sleeves_about
      Pack.ActionSleeves -> Res.string.pack_action_sleeves_about
      Pack.WorkoutSleeves -> Res.string.pack_workout_sleeves_about
      Pack.WeddingSleeves -> Res.string.pack_wedding_sleeves_about
      Pack.RentalSounds -> Res.string.pack_rental_sounds_about
      Pack.TopLoaderSounds -> Res.string.pack_top_loader_sounds_about
      Pack.ComboSounds -> Res.string.pack_combo_sounds_about
      Pack.CamcorderSounds -> Res.string.pack_camcorder_sounds_about
      Pack.EditBaySounds -> Res.string.pack_edit_bay_sounds_about
    }
