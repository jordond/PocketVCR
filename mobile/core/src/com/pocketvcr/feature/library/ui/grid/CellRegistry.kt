package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.ui.components.SleevePrint

/** Where a cell is laid out, and what its video's sleeve will say. Its bounds are read when asked, so scrolling costs a cell nothing. */
@Stable
internal class CellPlace {
  var coordinates: LayoutCoordinates? = null
  var print: SleevePrint? = null

  /** Not clipped to the screen, so a cell that is partly scrolled away keeps its size. Null once it is off the screen. */
  fun origin(): CellOrigin? {
    val placed = coordinates?.takeIf { it.isAttached } ?: return null
    val print = print ?: return null
    return CellOrigin(Rect(placed.positionInRoot(), placed.size.toSize()), print)
  }
}

/** The cells that are on the screen now: a cell joins when it is composed and leaves when it is not. */
@Stable
internal class CellRegistry {
  private val places = mutableMapOf<DeviceVideoId, CellPlace>()

  fun join(
    id: DeviceVideoId,
    place: CellPlace,
  ) {
    places[id] = place
  }

  fun leave(
    id: DeviceVideoId,
    place: CellPlace,
  ) {
    if (places[id] === place) places.remove(id)
  }

  /** Each video's cell as it is now, null for one that is not on the screen. */
  fun originsOf(ids: List<DeviceVideoId>): List<CellOrigin?> = ids.map { places[it]?.origin() }
}

internal val LocalCellRegistry = staticCompositionLocalOf { CellRegistry() }
