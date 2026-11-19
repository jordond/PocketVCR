package com.pocketvcr.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.bungee_regular
import com.pocketvcr.resources.permanent_marker_regular
import com.pocketvcr.resources.rubik
import com.pocketvcr.resources.share_tech_mono_regular
import org.jetbrains.compose.resources.Font

@Immutable
data class Typography(
  val display: TextStyle,
  val screenTitle: TextStyle,
  val title: TextStyle,
  val button: TextStyle,
  val buttonSmall: TextStyle,
  val cardTitle: TextStyle,
  val tag: TextStyle,
  val stickerSmall: TextStyle,
  val bodyLarge: TextStyle,
  val body: TextStyle,
  val label: TextStyle,
  val caption: TextStyle,
  val hand: TextStyle,
  val osd: TextStyle,
  val readout: TextStyle,
  val readoutSmall: TextStyle,
  val deckTab: TextStyle,
  val deckStatusTabbed: TextStyle,
  val readoutTabbed: TextStyle,
  val readoutLarge: TextStyle,
  val timecode: TextStyle,
)

@Composable
internal fun provideTypography(): Typography {
  val display = FontFamily(Font(Res.font.bungee_regular, FontWeight.Normal))
  val body =
    FontFamily(
      Font(Res.font.rubik, FontWeight.Medium),
      Font(Res.font.rubik, FontWeight.Bold),
    )
  val hand = FontFamily(Font(Res.font.permanent_marker_regular, FontWeight.Normal))
  val mono = FontFamily(Font(Res.font.share_tech_mono_regular, FontWeight.Normal))

  return remember(display, body, hand, mono) {
    fun display(
      size: Int,
      lineHeight: Int,
    ) = TextStyle(
      fontFamily = display,
      fontWeight = FontWeight.Normal,
      fontSize = size.sp,
      lineHeight = lineHeight.sp,
    )

    fun body(
      weight: FontWeight,
      size: Int,
      lineHeight: Int,
    ) = TextStyle(
      fontFamily = body,
      fontWeight = weight,
      fontSize = size.sp,
      lineHeight = lineHeight.sp,
    )

    fun mono(
      size: Int,
      lineHeight: Int,
    ) = TextStyle(
      fontFamily = mono,
      fontWeight = FontWeight.Normal,
      fontSize = size.sp,
      lineHeight = lineHeight.sp,
    )

    Typography(
      display = display(44, 44),
      screenTitle = display(40, 40),
      title = display(28, 30),
      button = display(18, 22),
      buttonSmall = display(15, 18),
      cardTitle = display(16, 18),
      tag = display(13, 16),
      stickerSmall = display(10, 11),
      bodyLarge = body(FontWeight.Medium, 17, 24),
      body = body(FontWeight.Medium, 16, 22),
      label = body(FontWeight.Bold, 14, 18),
      caption = body(FontWeight.Bold, 12, 16),
      hand =
        TextStyle(
          fontFamily = hand,
          fontWeight = FontWeight.Normal,
          fontSize = 24.sp,
          lineHeight = 28.sp,
        ),
      osd = mono(22, 24),
      readout = mono(18, 20),
      readoutSmall = mono(13, 16),
      deckTab = body(FontWeight.Bold, 11, 15),
      deckStatusTabbed = mono(11, 13),
      readoutTabbed = mono(16, 17),
      readoutLarge = mono(32, 34),
      timecode = mono(15, 17),
    )
  }
}
