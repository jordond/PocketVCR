package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.ShapeCut
import com.pocketvcr.core.model.tape.play.shapeCut
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import kotlin.math.floor

/**
 * Holds a member's own title and the date and time a copy is stamped with. Checks nothing on decode: a stored
 * value that failed a check would throw inside the settings read. A value with nothing to draw counts as no text.
 */
@Immutable
@Serializable
internal data class OwnText(
  val title: String? = null,
  val at: LocalDateTime? = null,
  val showsDate: Boolean = true,
) {
  /**
   * Gives the date the copy shows, or null when the switch is off or no date is set.
   */
  val date: LocalDateTime?
    get() = at?.takeIf { showsDate }

  val drawsNothing: Boolean
    get() = OwnTitle.clean(title).isEmpty() && date == null

  companion object {
    const val FirstYear = 1970
    const val LastYear = 2099
  }
}

/**
 * Fits a typed title to the camcorder font, which draws capitals, digits, space and `: . / - ' +`. A label with
 * any other character throws, so every title goes through [fitted] before it is drawn.
 */
internal object OwnTitle {
  // Copied from filmstrip's OsdFont.TEXT. OwnTitleTest builds a label from each one, so a narrower font fails there.
  const val Drawable = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:./-'+ "

  // A line of n characters is 6n - 1 dots, in a safe area 130.67 dots tall times the aspect wide.
  private const val CharactersPerAspect = 21.78f
  private const val CharactersSpare = 0.17f

  // The narrowest picture there is: a portrait video, used where a part's size is not known.
  private val Portrait = PictureRatio(9, 16)

  private val Typographic =
    mapOf(
      '’' to '\'',
      '‘' to '\'',
      'ʼ' to '\'',
      '–' to '-',
      '—' to '-',
    )

  /**
   * Uppercases [typed] and keeps only what the font draws, with runs of spaces made one. Keeps a trailing space, so
   * the field still takes the space between two words.
   */
  fun typing(typed: String?): String {
    if (typed == null) return ""
    val kept = StringBuilder()
    typed
      .map { Typographic[it] ?: it }
      .joinToString("")
      .uppercase()
      .forEach { char ->
        if (char !in Drawable) return@forEach
        if (char == ' ' && (kept.isEmpty() || kept.last() == ' ')) return@forEach
        kept.append(char)
      }
    return kept.toString()
  }

  fun clean(typed: String?): String = typing(typed).trimEnd()

  /**
   * Counts the characters a line holds across a picture of [aspect], width over height. Below a ratio of about
   * 0.37 not one fits.
   */
  fun capacity(aspect: Float): Int = floor(CharactersPerAspect * aspect + CharactersSpare).toInt().coerceAtLeast(0)

  /**
   * Cleans [title] and cuts it to what a picture of [aspect] holds. Null when nothing is left.
   */
  fun fitted(
    title: String?,
    aspect: Float,
  ): String? =
    clean(title)
      .take(capacity(aspect))
      .trimEnd()
      .ifEmpty { null }

  /**
   * Gives the narrowest picture a title is drawn on among [parts] under [crop]. A clip lays its text out in its
   * own frame after its cut: the crop's ratio where the parts are cut, and each video's own shape where they are
   * not. A part of no known size counts as a portrait video.
   */
  fun narrowest(
    parts: List<TapePart>,
    crop: PictureRatio?,
  ): Float {
    val sizes = parts.map { it.pictureSize }
    if (crop != null && shapeCut(crop, sizes, parts.any { it.zoomed }) != ShapeCut.None) return crop.aspect
    if (sizes.isEmpty()) return crop?.aspect ?: Portrait.aspect
    return sizes.minOf { size -> size?.let { it.width.toFloat() / it.height } ?: Portrait.aspect }
  }
}

/**
 * Names the parts of an own text's clock, each set on its own as a VCR's clock is. [Half] is AM or PM.
 */
internal enum class ClockField { Month, Day, Year, Hour, Minute, Half }

/**
 * Steps one [field] by [by], wrapping within it as a VCR's clock does: the minute after 59 is 0, with the hour left
 * alone. The year stops at [OwnText.FirstYear] and [OwnText.LastYear]. The day is cut to the month's length. An odd
 * step of [ClockField.Half] moves the hour 12 on and leaves the date alone; an even one changes nothing.
 */
internal fun LocalDateTime.step(
  field: ClockField,
  by: Int,
): LocalDateTime {
  fun wrap(
    value: Int,
    first: Int,
    count: Int,
  ) = (value - first + by).mod(count) + first
  val toYear = if (field == ClockField.Year) (year + by).coerceIn(OwnText.FirstYear, OwnText.LastYear) else year
  val toMonth = if (field == ClockField.Month) wrap(month.number, 1, MonthsInYear) else month.number
  val days = daysIn(toYear, Month(toMonth))
  val toDay = if (field == ClockField.Day) wrap(minOf(day, days), 1, days) else minOf(day, days)
  val toHour =
    when {
      field == ClockField.Hour -> wrap(hour, 0, HoursInDay)
      field == ClockField.Half && by.mod(2) == 1 -> (hour + HoursInHalf) % HoursInDay
      else -> hour
    }
  val toMinute = if (field == ClockField.Minute) wrap(minute, 0, MinutesInHour) else minute
  return LocalDateTime(toYear, toMonth, toDay, toHour, toMinute)
}

internal fun daysIn(
  year: Int,
  month: Month,
): Int {
  val start = LocalDate(year, month, 1)
  return start.daysUntil(start.plus(1, DateTimeUnit.MONTH))
}

private const val MonthsInYear = 12
private const val HoursInDay = 24
private const val HoursInHalf = 12
private const val MinutesInHour = 60
