package com.pocketvcr.ui.copy

import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.bundle_title_decks
import com.pocketvcr.resources.bundle_title_formats
import com.pocketvcr.resources.bundle_title_sleeves
import com.pocketvcr.resources.bundle_title_sounds
import com.pocketvcr.resources.category_decks_tagline
import com.pocketvcr.resources.category_formats_tagline
import com.pocketvcr.resources.category_sleeves_tagline
import com.pocketvcr.resources.category_sounds_tagline
import com.pocketvcr.resources.pack_action_sleeves_line
import com.pocketvcr.resources.pack_action_sleeves_name
import com.pocketvcr.resources.pack_betamax_line
import com.pocketvcr.resources.pack_betamax_name
import com.pocketvcr.resources.pack_broadcast_line
import com.pocketvcr.resources.pack_broadcast_name
import com.pocketvcr.resources.pack_camcorder_line
import com.pocketvcr.resources.pack_camcorder_name
import com.pocketvcr.resources.pack_camcorder_sounds_line
import com.pocketvcr.resources.pack_camcorder_sounds_name
import com.pocketvcr.resources.pack_cctv_line
import com.pocketvcr.resources.pack_cctv_name
import com.pocketvcr.resources.pack_combo_line
import com.pocketvcr.resources.pack_combo_name
import com.pocketvcr.resources.pack_combo_sounds_line
import com.pocketvcr.resources.pack_combo_sounds_name
import com.pocketvcr.resources.pack_edit_bay_line
import com.pocketvcr.resources.pack_edit_bay_name
import com.pocketvcr.resources.pack_edit_bay_sounds_line
import com.pocketvcr.resources.pack_edit_bay_sounds_name
import com.pocketvcr.resources.pack_hi8_line
import com.pocketvcr.resources.pack_hi8_name
import com.pocketvcr.resources.pack_horror_sleeves_line
import com.pocketvcr.resources.pack_horror_sleeves_name
import com.pocketvcr.resources.pack_members_case_line
import com.pocketvcr.resources.pack_members_case_name
import com.pocketvcr.resources.pack_members_deck_line
import com.pocketvcr.resources.pack_members_deck_name
import com.pocketvcr.resources.pack_plain_sleeves_line
import com.pocketvcr.resources.pack_plain_sleeves_name
import com.pocketvcr.resources.pack_rec_room_line
import com.pocketvcr.resources.pack_rec_room_name
import com.pocketvcr.resources.pack_rental_line
import com.pocketvcr.resources.pack_rental_name
import com.pocketvcr.resources.pack_rental_sounds_line
import com.pocketvcr.resources.pack_rental_sounds_name
import com.pocketvcr.resources.pack_top_loader_sounds_line
import com.pocketvcr.resources.pack_top_loader_sounds_name
import com.pocketvcr.resources.pack_vhs_line
import com.pocketvcr.resources.pack_vhs_name
import com.pocketvcr.resources.pack_wedding_sleeves_line
import com.pocketvcr.resources.pack_wedding_sleeves_name
import com.pocketvcr.resources.pack_workout_sleeves_line
import com.pocketvcr.resources.pack_workout_sleeves_name
import com.pocketvcr.resources.store_packs_decks
import com.pocketvcr.resources.store_packs_formats
import com.pocketvcr.resources.store_packs_sleeves
import com.pocketvcr.resources.store_packs_sounds
import org.jetbrains.compose.resources.StringResource

internal val Pack.title: StringResource
  get() =
    when (this) {
      Pack.Rental -> Res.string.pack_rental_name
      Pack.RecRoom -> Res.string.pack_rec_room_name
      Pack.Combo -> Res.string.pack_combo_name
      Pack.Camcorder -> Res.string.pack_camcorder_name
      Pack.EditBay -> Res.string.pack_edit_bay_name
      Pack.MembersDeck -> Res.string.pack_members_deck_name
      Pack.Vhs -> Res.string.pack_vhs_name
      Pack.Betamax -> Res.string.pack_betamax_name
      Pack.Hi8 -> Res.string.pack_hi8_name
      Pack.Cctv -> Res.string.pack_cctv_name
      Pack.Broadcast -> Res.string.pack_broadcast_name
      Pack.PlainSleeves -> Res.string.pack_plain_sleeves_name
      Pack.HorrorSleeves -> Res.string.pack_horror_sleeves_name
      Pack.ActionSleeves -> Res.string.pack_action_sleeves_name
      Pack.WorkoutSleeves -> Res.string.pack_workout_sleeves_name
      Pack.WeddingSleeves -> Res.string.pack_wedding_sleeves_name
      Pack.MembersCase -> Res.string.pack_members_case_name
      Pack.RentalSounds -> Res.string.pack_rental_sounds_name
      Pack.TopLoaderSounds -> Res.string.pack_top_loader_sounds_name
      Pack.ComboSounds -> Res.string.pack_combo_sounds_name
      Pack.CamcorderSounds -> Res.string.pack_camcorder_sounds_name
      Pack.EditBaySounds -> Res.string.pack_edit_bay_sounds_name
    }

internal val Pack.line: StringResource
  get() =
    when (this) {
      Pack.Rental -> Res.string.pack_rental_line
      Pack.RecRoom -> Res.string.pack_rec_room_line
      Pack.Combo -> Res.string.pack_combo_line
      Pack.Camcorder -> Res.string.pack_camcorder_line
      Pack.EditBay -> Res.string.pack_edit_bay_line
      Pack.MembersDeck -> Res.string.pack_members_deck_line
      Pack.Vhs -> Res.string.pack_vhs_line
      Pack.Betamax -> Res.string.pack_betamax_line
      Pack.Hi8 -> Res.string.pack_hi8_line
      Pack.Cctv -> Res.string.pack_cctv_line
      Pack.Broadcast -> Res.string.pack_broadcast_line
      Pack.PlainSleeves -> Res.string.pack_plain_sleeves_line
      Pack.HorrorSleeves -> Res.string.pack_horror_sleeves_line
      Pack.ActionSleeves -> Res.string.pack_action_sleeves_line
      Pack.WorkoutSleeves -> Res.string.pack_workout_sleeves_line
      Pack.WeddingSleeves -> Res.string.pack_wedding_sleeves_line
      Pack.MembersCase -> Res.string.pack_members_case_line
      Pack.RentalSounds -> Res.string.pack_rental_sounds_line
      Pack.TopLoaderSounds -> Res.string.pack_top_loader_sounds_line
      Pack.ComboSounds -> Res.string.pack_combo_sounds_line
      Pack.CamcorderSounds -> Res.string.pack_camcorder_sounds_line
      Pack.EditBaySounds -> Res.string.pack_edit_bay_sounds_line
    }

internal val PackKind.bundleTitle: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.bundle_title_decks
      PackKind.Formats -> Res.string.bundle_title_formats
      PackKind.Sleeves -> Res.string.bundle_title_sleeves
      PackKind.Sounds -> Res.string.bundle_title_sounds
    }

internal val PackKind.label: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.store_packs_decks
      PackKind.Formats -> Res.string.store_packs_formats
      PackKind.Sleeves -> Res.string.store_packs_sleeves
      PackKind.Sounds -> Res.string.store_packs_sounds
    }

internal val PackKind.tagline: StringResource
  get() =
    when (this) {
      PackKind.Decks -> Res.string.category_decks_tagline
      PackKind.Formats -> Res.string.category_formats_tagline
      PackKind.Sleeves -> Res.string.category_sleeves_tagline
      PackKind.Sounds -> Res.string.category_sounds_tagline
    }
