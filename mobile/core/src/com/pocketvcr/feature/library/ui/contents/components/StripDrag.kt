package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import com.pocketvcr.ui.contents.ContentsEntry

/**
 * Carries the block being held across the screen. The strip lifts and moves it, and the screen draws it over
 * everything and says where its drop target is. Every place is measured in the window.
 */
@Stable
internal class StripDrag {
  val reordering = ContentsReordering()

  var lifted by mutableStateOf<ContentsEntry?>(null)
    private set

  /**
   * Gives the top left corner of the held block.
   */
  var at by mutableStateOf(Offset.Zero)
    private set

  var size by mutableStateOf(Size.Zero)
    private set

  /**
   * Holds the bounds of the place that takes a video off the tape, or null when there is none.
   */
  var target by mutableStateOf<Rect?>(null)

  var viewport: LayoutCoordinates? = null

  private var grab = Offset.Zero

  val pointer: Offset
    get() = at + grab

  val over: Boolean
    get() = lifted != null && target?.contains(pointer) == true

  fun lift(
    entry: ContentsEntry,
    origin: Offset,
    grab: Offset,
    size: Size,
  ) {
    lifted = entry
    at = origin
    this.grab = grab
    this.size = size
  }

  fun move(by: Offset) {
    if (lifted != null) at += by
  }

  fun letGo() {
    lifted = null
  }
}
