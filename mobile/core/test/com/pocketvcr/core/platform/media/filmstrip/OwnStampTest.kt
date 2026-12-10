package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.edit.Clip
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.ClockStyle
import dev.jordond.filmstrip.effects.filters.camcorder.DateStyle
import dev.jordond.filmstrip.effects.filters.camcorder.OsdCorner
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.RecordedAt
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Chosen = LocalDateTime(1994, 6, 14, 15, 32)
private val ChosenRecorded = RecordedAt(1994, 6, 14, 15, 32, 0)
private val Own = OnScreenText.Own(OwnText(title = "summer '94", at = Chosen))
private val Media = LeaderMedia(bars = byteArrayOf(1), clunk = byteArrayOf(2))

class OwnStampTest {
  private val factory = CompositionFactory()

  private fun part(
    name: String,
    size: IntSize? = null,
    recordedAt: Instant? = null,
  ) = ResolvedPart(
    TapePart(PartId(name), VideoRef.File("/videos/$name.mp4"), 6.seconds, null, null, recordedAt, ready = true),
    MediaSource.ofPath("/videos/$name.mp4"),
    size?.let(::PlayedSize),
  )

  private fun Clip.stamp(): Camcorder = effects.filterIsInstance<Camcorder>().single()

  private val Camcorder.title: String?
    get() = elements.filterIsInstance<OsdElement.Label>().singleOrNull()?.text

  @Test
  fun create_own_putsOneStampOnEveryClipWithTheTitleTopLeftAndOneClock() {
    val parts = listOf(part("a", recordedAt = Instant.parse("2020-05-05T10:00:00Z")), part("b"))

    val clips = factory.create(parts, PictureRatio(16, 9), VhsLook(shape = PictureShape.Widescreen), Own).clips

    clips.forEach { clip ->
      val stamp = clip.stamp()
      assertEquals(ChosenRecorded, stamp.recordedAt)
      val label = stamp.elements.filterIsInstance<OsdElement.Label>().single()
      assertEquals(OsdCorner.TopLeft, label.corner)
      assertEquals("SUMMER '94", label.text)
      assertTrue(stamp.elements.any { it is OsdElement.Date })
    }
  }

  @Test
  fun create_ownAfterALeader_takesTheLeaderOffTheClock() {
    val parts = listOf(part("a"), part("b"))

    val clips = factory.create(parts, PictureRatio(16, 9), VhsLook(), Own, leader = Media).clips.drop(2)

    val back = (Chosen.recordedAtMinus(TapeLeader.Length.inWholeSeconds))
    clips.forEach { assertEquals(back, it.stamp().recordedAt) }
  }

  @Test
  fun create_ownOneWholeVideoAfterALeader_takesTheLeaderOffTheClock() {
    val video = part("a").part

    val clips = factory.create(MediaSource.ofPath("/videos/a.mp4"), VhsLook(), Own, part = video, leader = Media).clips

    assertEquals(Chosen.recordedAtMinus(TapeLeader.Length.inWholeSeconds), clips.last().stamp().recordedAt)
  }

  @Test
  fun create_ownWithNoLeader_startsTheClockAtTheChosenMoment() {
    val clip = factory.create(MediaSource.ofPath("/videos/a.mp4"), VhsLook(), Own).clips.single()

    assertEquals(ChosenRecorded, clip.stamp().recordedAt)
  }

  @Test
  fun create_ownPortraitVideoOnAWideOriginalTape_fitsTheTitleToThePortraitClip() {
    val long = OnScreenText.Own(OwnText(title = "a title much longer than twelve", at = Chosen))
    val parts = listOf(part("wide", IntSize(1920, 1080)), part("tall", IntSize(1080, 1920)))

    val clips = factory.create(parts, PictureRatio(16, 9), VhsLook(shape = PictureShape.Original), long).clips

    val titles = clips.map { it.stamp().title }.distinct()
    assertEquals(listOf("A TITLE MUCH LONGER THAN TWELVE", "A TITLE MUCH"), titles)
  }

  @Test
  fun create_ownCutToASquare_fitsTheTitleToTheSquare() {
    val long = OnScreenText.Own(OwnText(title = "x".repeat(40), at = Chosen))
    val parts = listOf(part("wide", IntSize(1920, 1080)), part("tall", IntSize(1080, 1920)))

    val clips = factory.create(parts, PictureRatio(1, 1), VhsLook(shape = PictureShape.Square), long).clips

    clips.forEach { assertEquals("X".repeat(21), it.stamp().title) }
  }

  @Test
  fun create_ownWithNothingToDraw_addsNoStamp() {
    val nothing = OnScreenText.Own(OwnText(title = "!!", at = Chosen, showsDate = false))

    val clip = factory.create(MediaSource.ofPath("/videos/a.mp4"), VhsLook(), nothing).clips.single()

    assertTrue(clip.effects.none { it is Camcorder })
  }

  @Test
  fun ownStamp_titleAlone_declaresNoDate() {
    val stamp = VhsLook().ownStamp(OwnText(title = "hello", at = Chosen, showsDate = false), 16f / 9)

    assertEquals(listOf<OsdElement>(OsdElement.Label("HELLO", OsdCorner.TopLeft)), stamp?.elements)
  }

  @Test
  fun ownStamp_dateAlone_hasNoLabel() {
    val stamp = VhsLook().ownStamp(OwnText(at = Chosen), 16f / 9)

    assertEquals(listOf(OsdElement.Date(), OsdElement.Clock()), stamp?.elements)
  }

  @Test
  fun ownStamp_securityTape_takesItsOwnDateAndClock() {
    val stamp = VhsLook(format = TapeFormat.Cctv).ownStamp(OwnText(at = Chosen), 16f / 9)

    assertEquals(
      listOf(OsdElement.Date(DateStyle.YearMonthDay), OsdElement.Clock(ClockStyle.TwentyFourHour)),
      stamp?.elements,
    )
  }

  @Test
  fun ownStamp_titleTheFontCannotDraw_isLeftOutWithoutAThrow() {
    assertNull(VhsLook().ownStamp(OwnText(title = "東京 😀", showsDate = false), 16f / 9))
    assertNull(VhsLook().ownStamp(OwnText(title = "hello", showsDate = false), 0.01f))
  }

  @Test
  fun ownStamp_aMomentNearTheStartOfTime_holdsAtTheFirstSecond() {
    val stamp = VhsLook().ownStamp(OwnText(at = LocalDateTime(1, 1, 1, 0, 0)), 1f, back = 2.seconds)

    assertEquals(RecordedAt(1, 1, 1, 0, 0, 0), stamp?.recordedAt)
  }
}

private fun LocalDateTime.recordedAtMinus(seconds: Long): RecordedAt {
  val total = hour * 3600L + minute * 60L + second - seconds
  return RecordedAt(
    year,
    month.ordinal + 1,
    day,
    (total / 3600).toInt(),
    (total % 3600 / 60).toInt(),
    (total % 60).toInt(),
  )
}
