package app.bekindrewind.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private const val Grid = 24f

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

    val Check: ImageVector by lazy {
        icon("Check") { polygon(3.5f, 12.5f, 6.5f, 9.5f, 10f, 13f, 17.5f, 5.5f, 20.5f, 8.5f, 10f, 19f) }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            polygon(4.2f, 6.8f, 6.8f, 4.2f, 19.8f, 17.2f, 17.2f, 19.8f)
            polygon(17.2f, 4.2f, 19.8f, 6.8f, 6.8f, 19.8f, 4.2f, 17.2f)
        }
    }

    val More: ImageVector by lazy {
        icon("More") {
            rect(3f, 10f, 7f, 14f)
            rect(10f, 10f, 14f, 14f)
            rect(17f, 10f, 21f, 14f)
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

private fun icon(name: String, paths: PathBuilder.() -> Unit): ImageVector =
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

private fun PathBuilder.rect(left: Float, top: Float, right: Float, bottom: Float) =
    polygon(left, top, right, top, right, bottom, left, bottom)

private inline fun corners(draw: (flipX: Boolean, flipY: Boolean) -> Unit) {
    draw(false, false)
    draw(true, false)
    draw(false, true)
    draw(true, true)
}
