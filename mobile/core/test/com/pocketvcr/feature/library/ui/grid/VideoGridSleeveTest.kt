package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.ui.sleeve.SleevePrint
import com.pocketvcr.ui.sleeve.color
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class VideoGridSleeveTest : VideoGridTestBase() {
  private val shot = Instant.parse("2024-08-14T18:30:00Z")

  @Test
  fun confirm_severalPicked_printsTheSleeveFromTheFirstVideoPickedWithItsPicture() =
    test {
      fake.videos =
        fake.videos.mapIndexed { index, video ->
          if (index == 7) video.copy(duration = 4.minutes, recordedAt = shot) else video
        }
      val picture = BlankImageBitmap()
      thumbnails.image = picture
      val model = model()
      model.thumbnail(id(0), CellPx)
      model.startSelecting()
      pick(model, 7, 2)

      confirmAndTape(model)
      runCurrent()

      val sleeve = model.state.value.sleeve!!
      assertEquals(fake.videos[7], sleeve.first)
      assertEquals(shot, sleeve.first?.recordedAt)
      assertEquals(4.minutes, sleeve.first?.duration)
      assertSame(picture, sleeve.picture)
      assertEquals(id(7) to CellPx, thumbnails.requested.last())
    }

  @Test
  fun confirm_videosAddedToATape_printsTheTapesOwnLabelPictureAndNoVideos() =
    test {
      val tape = tapeOfVideos(0, 3)
      val picture = BlankImageBitmap()
      labels.picture = picture
      val model = model(addTo = tape.id)
      runCurrent()
      pick(model, 5, 6)

      confirmAndTape(model)
      runCurrent()

      val sleeve = model.state.value.sleeve!!
      assertNull(sleeve.first)
      assertSame(picture, sleeve.picture)
      assertEquals(listOf(tape.id), labels.made)
      assertEquals(emptyList(), thumbnails.requested)
    }

  @Test
  fun begun_beforeThePictureIsRead_keepsTheCardAndPrintsThePictureOnItOnceRead() =
    test {
      val picture = BlankImageBitmap()
      thumbnails.image = picture
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      confirmAndTape(model)
      val print = SleevePrint("Aug 14", "6:30 PM", duration = "", sleeveColor = Sleeve.next(0).color, picture = null)

      model.begun(TapingCard(print))
      runCurrent()

      val card = model.state.value.card!!
      assertSame(picture, card.print.picture)
      assertEquals(print.copy(picture = picture), card.print)
    }

  @Test
  fun begun_afterThePictureIsRead_printsThePictureOnTheCardItWasBegunWithout() =
    test {
      val picture = BlankImageBitmap()
      thumbnails.image = picture
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      confirmAndTape(model)
      runCurrent()
      val print = SleevePrint("Aug 14", "6:30 PM", duration = "", sleeveColor = Sleeve.next(0).color, picture = null)

      model.begun(TapingCard(print))

      assertSame(
        picture,
        model.state.value.card
          ?.print
          ?.picture,
      )
    }

  @Test
  fun keepBrowsing_takesTheSleeveAwayWithTheCard() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      confirmAndTape(model)
      runCurrent()

      model.keepBrowsing()
      runCurrent()

      assertNull(model.state.value.sleeve)
      assertNull(model.state.value.card)
    }

  private companion object {
    const val CellPx = 240
  }

  @Test
  fun nextCase_beforeTheSettingsAreRead_isTheCaseTheMemberLastSaved() =
    test {
      settings.unread = AppSettings(lastCase = TapeCase.Clamshell)

      val model = model()

      assertEquals(TapeCase.Clamshell, model.state.value.nextCase)
    }

  @Test
  fun nextCase_settingsChangedAfterTheyWereRead_followsThem() =
    test {
      settings.settings.value = AppSettings(lastCase = TapeCase.Clamshell)
      val model = model()

      settings.update { it.copy(lastCase = TapeCase.Sleeve) }
      runCurrent()

      assertEquals(TapeCase.Sleeve, model.state.value.nextCase)
    }
}
