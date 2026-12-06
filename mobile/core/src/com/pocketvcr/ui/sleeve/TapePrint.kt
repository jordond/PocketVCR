package com.pocketvcr.ui.sleeve

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.moment
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import kotlinx.datetime.TimeZone

@Composable
internal fun tapePrint(
  tape: Tape,
  zone: TimeZone,
  picture: ImageBitmap?,
): SleevePrint {
  val made = remember(tape.shotAt, zone) { tape.shotAt.toTapeDate(zone) }
  return SleevePrint(
    name = tape.name ?: made.date(),
    secondLine = if (tape.name == null) made.moment() else made.date(),
    duration = tape.parts.runtime().tapeLength(),
    sleeveColor = tape.sleeve.color,
    picture = picture,
    style = tape.sleeveStyle,
    stickers = tape.stickers,
    case = tape.case,
  )
}
