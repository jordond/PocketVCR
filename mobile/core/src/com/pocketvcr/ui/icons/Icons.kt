package com.pocketvcr.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private const val Grid = 24f
private const val GridViewCells = 3
private const val GridViewInset = 2f
private const val GridViewCell = 5.5f
private const val GridViewPitch = 7.25f

object Icons {
  val Rewind: ImageVector by lazy {
    icon("Rewind") {
      polygon(12f, 4f, 2f, 12f, 12f, 20f)
      polygon(22f, 4f, 12f, 12f, 22f, 20f)
    }
  }

  val Play: ImageVector by lazy {
    icon("Play") { polygon(6f, 3f, 21f, 12f, 6f, 21f) }
  }

  val FastForward: ImageVector by lazy {
    icon("FastForward") {
      polygon(2f, 4f, 12f, 12f, 2f, 20f)
      polygon(12f, 4f, 22f, 12f, 12f, 20f)
    }
  }

  val Stop: ImageVector by lazy {
    icon("Stop") { rect(5f, 5f, 19f, 19f) }
  }

  val Pause: ImageVector by lazy {
    icon("Pause") {
      rect(5f, 4f, 10f, 20f)
      rect(14f, 4f, 19f, 20f)
    }
  }

  val Eject: ImageVector by lazy {
    icon("Eject") {
      polygon(12f, 3f, 21f, 14f, 3f, 14f)
      rect(3f, 17f, 21f, 21f)
    }
  }

  val Add: ImageVector by lazy {
    icon("Add") {
      rect(10f, 3f, 14f, 21f)
      rect(3f, 10f, 21f, 14f)
    }
  }

  val Rename: ImageVector by lazy {
    icon("Rename") {
      polygon(3f, 21f, 3.9f, 16.6f, 7.4f, 20.1f)
      polygon(5.3f, 15.2f, 14.5f, 6f, 18f, 9.5f, 8.8f, 18.7f)
      polygon(15.9f, 4.6f, 17.5f, 3f, 21f, 6.5f, 19.4f, 8.1f)
    }
  }

  val Save: ImageVector by lazy {
    icon("Save") {
      polygon(10f, 3f, 14f, 3f, 14f, 11f, 18f, 11f, 12f, 17f, 6f, 11f, 10f, 11f)
      rect(4f, 19f, 20f, 21f)
    }
  }

  val Share: ImageVector by lazy {
    icon("Share") {
      polygon(12f, 3f, 18f, 9f, 14f, 9f, 14f, 17f, 10f, 17f, 10f, 9f, 6f, 9f)
      rect(4f, 19f, 20f, 21f)
    }
  }

  val File: ImageVector by lazy {
    icon("File") { polygon(5f, 2f, 14f, 2f, 19f, 7f, 19f, 22f, 5f, 22f) }
  }

  val Check: ImageVector by lazy {
    icon("Check") { polygon(3.5f, 12.5f, 6.5f, 9.5f, 10f, 13f, 17.5f, 5.5f, 20.5f, 8.5f, 10f, 19f) }
  }

  val Close: ImageVector by lazy {
    icon("Close") {
      polygon(4.2f, 6.8f, 6.8f, 4.2f, 19.8f, 17.2f, 17.2f, 19.8f)
      polygon(17.2f, 4.2f, 19.8f, 6.8f, 6.8f, 19.8f, 4.2f, 17.2f)
    }
  }

  val Cloud: ImageVector by lazy {
    icon("Cloud") {
      polygon(
        5f,
        19f,
        3f,
        17f,
        3f,
        13f,
        5f,
        11f,
        7f,
        11f,
        8f,
        8f,
        11f,
        6f,
        14f,
        6f,
        16f,
        8f,
        17f,
        10f,
        19f,
        10f,
        21f,
        12f,
        21f,
        17f,
        19f,
        19f,
      )
    }
  }

  val Back: ImageVector by lazy {
    icon("Back") { polygon(15f, 3f, 18f, 6f, 12f, 12f, 18f, 18f, 15f, 21f, 6f, 12f) }
  }

  val Settings: ImageVector by lazy {
    icon("Settings") {
      rect(9f, 2f, 15f, 7f)
      rect(9f, 17f, 15f, 22f)
      rect(2f, 9f, 7f, 15f)
      rect(17f, 9f, 22f, 15f)
      rect(6f, 6f, 18f, 10f)
      rect(6f, 14f, 18f, 18f)
      rect(6f, 6f, 10f, 18f)
      rect(14f, 6f, 18f, 18f)
    }
  }

  val More: ImageVector by lazy {
    icon("More") {
      rect(3f, 10f, 7f, 14f)
      rect(10f, 10f, 14f, 14f)
      rect(17f, 10f, 21f, 14f)
    }
  }

  val PictureControls: ImageVector by lazy {
    icon("PictureControls") {
      rect(3f, 5f, 21f, 7f)
      rect(13f, 3f, 17f, 9f)
      rect(3f, 11f, 21f, 13f)
      rect(6f, 9f, 10f, 15f)
      rect(3f, 17f, 21f, 19f)
      rect(14f, 15f, 18f, 21f)
    }
  }

  /** A handset with three keys. The keys are wound the other way, so they are holes in it. */
  val Remote: ImageVector by lazy {
    icon("Remote") {
      rect(7f, 2f, 17f, 22f)
      polygon(10f, 5f, 10f, 8f, 14f, 8f, 14f, 5f)
      polygon(10f, 11f, 10f, 13f, 14f, 13f, 14f, 11f)
      polygon(10f, 15f, 10f, 17f, 14f, 17f, 14f, 15f)
    }
  }

  /** The card's glyph: a slab with the strip cut out of it, and the signature panel left in the strip. */
  val Card: ImageVector by lazy {
    icon("Card") {
      rect(2f, 5f, 22f, 19f)
      polygon(4f, 11f, 4f, 17f, 20f, 17f, 20f, 11f)
      rect(6f, 13f, 13f, 15f)
    }
  }

  /** The store's bag: a body, and a handle with its opening wound the other way so that it is a hole. */
  val Store: ImageVector by lazy {
    icon("Store") {
      polygon(8f, 2f, 16f, 2f, 16f, 7f, 21f, 7f, 21f, 22f, 3f, 22f, 3f, 7f, 8f, 7f)
      polygon(10f, 4f, 10f, 7f, 14f, 7f, 14f, 4f)
    }
  }

  /** The disclosure chevron of a settings row, pointing at the end. */
  val Chevron: ImageVector by lazy {
    icon("Chevron") { polygon(15f, 3f, 18f, 6f, 12f, 12f, 18f, 18f, 15f, 21f, 6f, 12f, flipX = true) }
  }

  /** A deck's face with the tape slot cut out of it. */
  val Deck: ImageVector by lazy {
    icon("Deck") {
      rect(2f, 6f, 22f, 18f)
      polygon(5f, 9f, 5f, 12f, 14f, 12f, 14f, 9f)
    }
  }

  /** Four bars of a sound level. */
  val Sound: ImageVector by lazy {
    icon("Sound") {
      rect(2f, 9f, 5f, 15f)
      rect(7f, 5f, 10f, 19f)
      rect(12f, 8f, 15f, 16f)
      rect(17f, 3f, 20f, 21f)
    }
  }

  /** A cassette with its two windows cut out of it. */
  val Cassette: ImageVector by lazy {
    icon("Cassette") {
      rect(2f, 5f, 22f, 19f)
      polygon(6f, 10f, 6f, 14f, 9f, 14f, 9f, 10f)
      polygon(15f, 10f, 15f, 14f, 18f, 14f, 18f, 10f)
    }
  }

  /** A frame of video with the play triangle cut out of it. */
  val Video: ImageVector by lazy {
    icon("Video") {
      rect(3f, 4f, 21f, 20f)
      polygon(10f, 8f, 10f, 16f, 16f, 12f)
    }
  }

  /** A bar and a triangle pointing back: one frame back. */
  val StepBack: ImageVector by lazy {
    icon("StepBack") {
      rect(5f, 5f, 8f, 19f)
      polygon(20f, 5f, 20f, 19f, 9f, 12f)
    }
  }

  /** A bar and a triangle pointing on: one frame on. */
  val StepForward: ImageVector by lazy {
    icon("StepForward") {
      rect(16f, 5f, 19f, 19f)
      polygon(4f, 5f, 15f, 12f, 4f, 19f)
    }
  }

  /** Two triangles pointing back and a bar: wind to the start of a video. */
  val IndexBack: ImageVector by lazy {
    icon("IndexBack") {
      polygon(21f, 5f, 21f, 19f, 13f, 12f)
      polygon(13f, 5f, 13f, 19f, 5f, 12f)
      rect(2f, 5f, 5f, 19f)
    }
  }

  /** Two triangles pointing on and a bar: wind to the start of the next video. */
  val IndexForward: ImageVector by lazy {
    icon("IndexForward") {
      polygon(3f, 5f, 11f, 12f, 3f, 19f)
      polygon(11f, 5f, 19f, 12f, 11f, 19f)
      rect(19f, 5f, 22f, 19f)
    }
  }

  /** A frame with its inside cut out and a handle: a close look. */
  val Zoom: ImageVector by lazy {
    icon("Zoom") {
      rect(3f, 3f, 16f, 16f)
      polygon(6f, 6f, 6f, 13f, 13f, 13f, 13f, 6f)
      polygon(15f, 17f, 17f, 15f, 22f, 20f, 20f, 22f)
    }
  }

  /** Three rows, each with its bullet: what is on a tape. */
  val TapeList: ImageVector by lazy {
    icon("TapeList") {
      rect(3f, 4f, 7f, 8f)
      rect(9f, 5f, 21f, 7f)
      rect(3f, 10f, 7f, 14f)
      rect(9f, 11f, 21f, 13f)
      rect(3f, 16f, 7f, 20f)
      rect(9f, 17f, 21f, 19f)
    }
  }

  /** Six dots in two columns: the grip that a row is dragged by. */
  val DragHandle: ImageVector by lazy {
    icon("DragHandle") {
      rect(8f, 4f, 11f, 7f)
      rect(13f, 4f, 16f, 7f)
      rect(8f, 10.5f, 11f, 13.5f)
      rect(13f, 10.5f, 16f, 13.5f)
      rect(8f, 17f, 11f, 20f)
      rect(13f, 17f, 16f, 20f)
    }
  }

  val ArrowUp: ImageVector by lazy {
    icon("ArrowUp") { polygon(12f, 4f, 21f, 16f, 3f, 16f) }
  }

  val ArrowDown: ImageVector by lazy {
    icon("ArrowDown") { polygon(12f, 20f, 3f, 8f, 21f, 8f) }
  }

  val Info: ImageVector by lazy {
    icon("Info") {
      rect(10f, 3f, 14f, 7f)
      rect(10f, 9f, 14f, 21f)
    }
  }

  val Minus: ImageVector by lazy {
    icon("Minus") { rect(4f, 10f, 20f, 14f) }
  }

  val Plus: ImageVector by lazy {
    icon("Plus") {
      rect(10f, 4f, 14f, 20f)
      rect(4f, 10f, 20f, 14f)
    }
  }

  /** The shelf's Sleeves view: two sleeves face out. */
  val ViewSleeves: ImageVector by lazy {
    icon("ViewSleeves") {
      rect(2f, 2f, 11f, 22f)
      rect(13f, 2f, 22f, 22f)
    }
  }

  /** The shelf's Shelf view: three spines standing on a plank and a fourth leaning on them. */
  val ViewShelf: ImageVector by lazy {
    icon("ViewShelf") {
      rect(2f, 2f, 6f, 18f)
      rect(7f, 2f, 11f, 18f)
      rect(12f, 2f, 16f, 18f)
      polygon(17.2f, 3.4f, 20.6f, 2.4f, 24f, 16.8f, 20.6f, 17.8f)
      rect(0f, 19f, 24f, 23f)
    }
  }

  /** The shelf's Grid view: nine pictures, three across. */
  val ViewGrid: ImageVector by lazy {
    icon("ViewGrid") {
      for (row in 0 until GridViewCells) {
        for (column in 0 until GridViewCells) {
          val left = GridViewInset + column * GridViewPitch
          val top = GridViewInset + row * GridViewPitch
          rect(left, top, left + GridViewCell, top + GridViewCell)
        }
      }
    }
  }

  /** The ZOOM key ([Zoom] is the trim screen's glass): the tube, and in it a picture that does not fill it. */
  val ZoomFit: ImageVector by lazy {
    icon("ZoomFit") {
      tubeFrame()
      rect(9f, 8f, 15f, 16f)
    }
  }

  /** The ZOOM key while it is on: the picture is as wide as the tube. */
  val ZoomFill: ImageVector by lazy {
    icon("ZoomFill") {
      tubeFrame()
      rect(5f, 8f, 19f, 16f)
    }
  }

  val Fullscreen: ImageVector by lazy {
    icon("Fullscreen") {
      corners { flipX, flipY ->
        polygon(3f, 3f, 10f, 3f, 10f, 6f, 6f, 6f, 6f, 10f, 3f, 10f, flipX = flipX, flipY = flipY)
      }
    }
  }

  val ExitFullscreen: ImageVector by lazy {
    icon("ExitFullscreen") {
      corners { flipX, flipY ->
        polygon(7f, 3f, 10f, 3f, 10f, 10f, 3f, 10f, 3f, 7f, 7f, 7f, flipX = flipX, flipY = flipY)
      }
    }
  }
}

private fun icon(
  name: String,
  paths: PathBuilder.() -> Unit,
): ImageVector =
  ImageVector
    .Builder(
      name = name,
      defaultWidth = Grid.dp,
      defaultHeight = Grid.dp,
      viewportWidth = Grid,
      viewportHeight = Grid,
    ).apply { path(fill = SolidColor(Color.Black), pathBuilder = paths) }
    .build()

private fun PathBuilder.polygon(
  vararg points: Float,
  flipX: Boolean = false,
  flipY: Boolean = false,
) {
  for (index in points.indices step 2) {
    val x = if (flipX) Grid - points[index] else points[index]
    val y = if (flipY) Grid - points[index + 1] else points[index + 1]
    if (index == 0) moveTo(x, y) else lineTo(x, y)
  }
  close()
}

/** The outline of a tube. Its inside is wound the other way, which leaves it open under the non-zero fill. */
private fun PathBuilder.tubeFrame() {
  rect(2f, 5f, 22f, 19f)
  polygon(4f, 7f, 4f, 17f, 20f, 17f, 20f, 7f)
}

private fun PathBuilder.rect(
  left: Float,
  top: Float,
  right: Float,
  bottom: Float,
) = polygon(left, top, right, top, right, bottom, left, bottom)

private inline fun corners(draw: (flipX: Boolean, flipY: Boolean) -> Unit) {
  draw(false, false)
  draw(true, false)
  draw(false, true)
  draw(true, true)
}
