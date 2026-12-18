package com.pocketvcr.navigation

import androidx.compose.runtime.Stable
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

@Stable
internal interface AppNavigator {
  /**
   * True while another screen is on top of the player's. It stays false while the activity is made again with the
   * player on top, though the player leaves the composition then too.
   */
  val playerCovered: Boolean

  fun back()

  /**
   * Expects a screen that opens the player from a sleeve to give that sleeve to the player origin just
   * before, for the takeover to pull the tape out of.
   */
  fun toPlayer(
    tape: TapeId,
    entry: PlayerEntry = PlayerEntry.FromShelf,
  )

  fun shelveNewTape(tape: TapeId)

  /**
   * Takes [browsed] from the system picker where the library cannot be listed, to tape as the grid's own.
   */
  fun toVideoGrid(
    addTo: TapeId? = null,
    browsed: List<VideoRef> = emptyList(),
  )

  /**
   * Hands over the videos given to [toVideoGrid] once, so a grid that is made again does not tape them twice.
   */
  fun takeBrowsed(): List<VideoRef>

  fun toTapeContents(tape: TapeId)

  /**
   * Opens the picture at the start when [at] is null.
   */
  fun toTrim(
    tape: TapeId,
    part: PartId,
    at: Duration? = null,
    from: TrimOrigin = TrimOrigin.Shelf,
  )

  /**
   * Leaves only a trim screen on top, so a second call pops nothing more.
   */
  fun leaveTrim()

  fun returnToPlayer(
    tape: TapeId,
    part: PartId,
  )

  /**
   * Leaves the video grid for the screen it was opened from. The taping that is up plays its closing
   * motion over it.
   */
  fun leaveGrid()

  fun toLabelMaker(tape: TapeId)

  fun toExport(tape: TapeId)

  fun toSettings()

  fun toIntro()

  /**
   * Leaves the intro for the shelf when it is the first screen, and for the screen it was opened from
   * otherwise.
   */
  fun leaveIntro()

  fun toLicences()

  fun toAppIcon()

  fun toDeckStyle()

  fun toInternalSettings()

  fun toStore()

  fun toCard()

  fun toCategory(kind: PackKind)

  fun toPack(pack: Pack)

  fun toOwnStore()

  fun toJoined(item: StoreItem)
}

/**
 * Opens what a promo or an entry point names. A bundle opens on its kind's page, where it is sold.
 */
internal fun AppNavigator.toStoreTarget(target: StoreTarget) {
  when (target) {
    StoreTarget.Store -> toStore()
    StoreTarget.Card -> toCard()
    StoreTarget.OwnTheStore -> toOwnStore()
    is StoreTarget.Category -> toCategory(target.kind)
    is StoreTarget.Bundle -> toCategory(target.kind)
    is StoreTarget.OfPack -> toPack(target.pack)
  }
}
