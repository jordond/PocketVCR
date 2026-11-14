package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.TextUnit
import com.pocketvcr.ui.theme.Theme

private const val TextHeightShare = 0.08f
private const val InsetShare = 0.05f
private const val CentreHeightShare = 0.16f
private const val ShadowShare = 2f / 22f

/**
 * The VCR's on-screen display: up to three pieces of text in the corners of the picture, a second
 * line under the top left one ([belowTopLeft]) and one large word in the middle, in white with a hard black offset. It fills the picture it is placed over and sizes its text from the
 * picture's height, because the text belongs to the picture and not to the interface. The corners
 * are physical, not start and end: a VCR draws them the same way in every language.
 */
@Composable
fun OsdOverlay(
  modifier: Modifier = Modifier,
  topLeft: String? = null,
  belowTopLeft: String? = null,
  topRight: String? = null,
  bottomLeft: String? = null,
  centre: String? = null,
) {
  val measurer = rememberTextMeasurer()
  val style = Theme.typography.osd
  val description = listOfNotNull(topLeft, belowTopLeft, topRight, bottomLeft, centre).joinToString()

  Spacer(
    modifier
      .semantics { contentDescription = description }
      .drawWithCache {
        val textSize = size.height * TextHeightShare
        val inset = size.height * InsetShare
        val shadow = Offset(textSize * ShadowShare, textSize * ShadowShare)
        val sized = style.copy(fontSize = textSize.toSp(), lineHeight = TextUnit.Unspecified)

        fun measure(text: String?): TextLayoutResult? =
          text?.takeIf { size.height > 0f }?.let { measurer.measure(it, sized, maxLines = 1) }

        val top = measure(topLeft)
        val second = measure(belowTopLeft)
        val end = measure(topRight)
        val bottom = measure(bottomLeft)
        val big =
          centre?.takeIf { size.height > 0f }?.let {
            measurer.measure(it, sized.copy(fontSize = (size.height * CentreHeightShare).toSp()), maxLines = 1)
          }

        onDrawBehind {
          big?.let {
            val at = Offset((size.width - it.size.width) / 2, (size.height - it.size.height) / 2)
            drawOsdLine(it, at, Offset(it.size.height * ShadowShare, it.size.height * ShadowShare))
          }
          top?.let { drawOsdLine(it, Offset(inset, inset), shadow) }
          second?.let { drawOsdLine(it, Offset(inset, inset + it.size.height), shadow) }
          end?.let {
            drawOsdLine(it, Offset(size.width - inset - it.size.width, inset), shadow)
          }
          bottom?.let {
            drawOsdLine(it, Offset(inset, size.height - inset - it.size.height), shadow)
          }
        }
      },
  )
}

private fun DrawScope.drawOsdLine(
  line: TextLayoutResult,
  at: Offset,
  shadow: Offset,
) {
  drawText(line, color = HardwareColors.osdShadow, topLeft = at + shadow)
  drawText(line, color = HardwareColors.osd, topLeft = at)
}

/** What the television shows when the deck has no picture to give it: stop, empty and loading. */
@Composable
fun BlueScreen(modifier: Modifier = Modifier) {
  Box(modifier.background(HardwareColors.blueScreen))
}

private class PreviewOsd(
  val topLeft: String? = null,
  val belowTopLeft: String? = null,
  val topRight: String? = null,
  val bottomLeft: String? = null,
  val centre: String? = null,
)

private class OsdProvider : PreviewParameterProvider<PreviewOsd> {
  override val values =
    sequenceOf(
      PreviewOsd(topLeft = "PLAY", topRight = "SP", bottomLeft = "0:12:34"),
      PreviewOsd(topLeft = "TRACKING", belowTopLeft = "----|+---"),
      PreviewOsd(topLeft = "STOP", topRight = "SP", bottomLeft = "0:12:34", centre = "REW"),
      PreviewOsd(topRight = "EP"),
      PreviewOsd(topLeft = "NO SIGNAL"),
      PreviewOsd(),
    )
}

@Preview(widthDp = 320)
@Composable
private fun OsdOverlayPreview(
  @PreviewParameter(OsdProvider::class) osd: PreviewOsd,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
        BlueScreen(Modifier.matchParentSize())
        OsdOverlay(
          modifier = Modifier.matchParentSize(),
          topLeft = osd.topLeft,
          belowTopLeft = osd.belowTopLeft,
          topRight = osd.topRight,
          bottomLeft = osd.bottomLeft,
          centre = osd.centre,
        )
      }
    }
  }
}
