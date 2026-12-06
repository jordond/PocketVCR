package com.pocketvcr.ui.hardware

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import com.pocketvcr.core.model.settings.DeckStyle

@Immutable
internal class HardwareSet(
  val television: TelevisionSkin,
  val deck: DeckSkin,
  val remote: RemoteSkin,
) {
  val joined: Boolean
    get() = television.stand == TelevisionStand.Joined
}

internal val LocalHardwareSet: ProvidableCompositionLocal<HardwareSet> = staticCompositionLocalOf { RentalSet }

/**
 * Stands the television straight on the deck under it, at the deck's width, as the portrait player does. A set that
 * joins the two ([HardwareSet.joined]) then draws them as one box.
 */
internal val LocalStacked: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

internal fun Shape.squared(top: Boolean): Shape =
  when {
    this !is CornerBasedShape -> this
    top -> copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
    else -> copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
  }

internal val LocalKeySkin: ProvidableCompositionLocal<KeySkin> = staticCompositionLocalOf { RentalKeys }

internal val DeckStyle.hardware: HardwareSet
  get() =
    when (this) {
      DeckStyle.Rental -> RentalSet
      DeckStyle.RecRoom -> RecRoomSet
      DeckStyle.Combo -> ComboSet
      DeckStyle.Camcorder -> CamcorderSet
      DeckStyle.EditBay -> EditBaySet
      DeckStyle.GoldCard -> GoldCardSet
    }
