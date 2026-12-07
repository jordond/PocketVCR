package com.pocketvcr.feature.membership.ui

import androidx.compose.runtime.Composable
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gate_icons_body
import com.pocketvcr.resources.gate_icons_title
import com.pocketvcr.resources.gate_members_pack_body
import com.pocketvcr.resources.gate_members_pack_title
import com.pocketvcr.resources.gate_quality_body
import com.pocketvcr.resources.gate_quality_title
import com.pocketvcr.resources.gate_shelf_body
import com.pocketvcr.resources.gate_shelf_title
import com.pocketvcr.resources.gate_text_body
import com.pocketvcr.resources.gate_text_title
import com.pocketvcr.resources.gate_watermark_body
import com.pocketvcr.resources.gate_watermark_title
import com.pocketvcr.resources.purchase_network_body
import com.pocketvcr.resources.purchase_network_title
import com.pocketvcr.resources.purchase_not_allowed_body
import com.pocketvcr.resources.purchase_not_allowed_title
import com.pocketvcr.resources.purchase_on_hold_body
import com.pocketvcr.resources.purchase_on_hold_title
import com.pocketvcr.resources.purchase_store_body
import com.pocketvcr.resources.purchase_store_title
import com.pocketvcr.resources.purchase_unavailable_body
import com.pocketvcr.resources.purchase_unavailable_title
import com.pocketvcr.ui.copy.label
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val Gate.title: StringResource
  get() =
    when (this) {
      Gate.Shelf -> Res.string.gate_shelf_title
      Gate.Quality -> Res.string.gate_quality_title
      Gate.Watermark -> Res.string.gate_watermark_title
      Gate.Icons -> Res.string.gate_icons_title
      Gate.Text -> Res.string.gate_text_title
      Gate.MembersPack -> Res.string.gate_members_pack_title
    }

@Composable
internal fun Gate.body(): String =
  when (this) {
    Gate.Shelf -> stringResource(Res.string.gate_shelf_body, GuestLimits.ShelfVideos)
    Gate.Quality -> stringResource(Res.string.gate_quality_body, GuestLimits.MaxQuality.label())
    Gate.Watermark -> stringResource(Res.string.gate_watermark_body)
    Gate.Icons -> stringResource(Res.string.gate_icons_body)
    Gate.Text -> stringResource(Res.string.gate_text_body)
    Gate.MembersPack -> stringResource(Res.string.gate_members_pack_body)
  }

internal val PurchaseNotice.title: StringResource
  get() =
    when (this) {
      PurchaseNotice.OnHold -> Res.string.purchase_on_hold_title
      PurchaseNotice.Network -> Res.string.purchase_network_title
      PurchaseNotice.Store -> Res.string.purchase_store_title
      PurchaseNotice.NotAllowed -> Res.string.purchase_not_allowed_title
      PurchaseNotice.Unavailable -> Res.string.purchase_unavailable_title
    }

internal val PurchaseNotice.body: StringResource
  get() =
    when (this) {
      PurchaseNotice.OnHold -> Res.string.purchase_on_hold_body
      PurchaseNotice.Network -> Res.string.purchase_network_body
      PurchaseNotice.Store -> Res.string.purchase_store_body
      PurchaseNotice.NotAllowed -> Res.string.purchase_not_allowed_body
      PurchaseNotice.Unavailable -> Res.string.purchase_unavailable_body
    }
