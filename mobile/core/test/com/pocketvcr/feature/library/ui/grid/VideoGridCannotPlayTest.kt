package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Hdr =
  VideoFormat(
    videoCodec = "Hevc",
    codecName = "hvc1",
    codedWidth = 3840,
    codedHeight = 2160,
    rotation = 0,
    frameRate = 60f,
    bitDepth = 10,
    colorSpace = "Bt2020",
    hdr = "Pq",
    audioCodec = "Aac",
  )

internal class VideoGridCannotPlayTest : VideoGridTestBase() {
  @Test
  fun open_aVideoThatDoesNotProbe_saysSoAtOnceAndReportsIt() =
    test {
      prober.outcomes[fake.videos[1].video] = ProbeOutcome.Unplayable(MediaError.Unsupported, Hdr)
      val model = model()

      model.open(id(1))
      runCurrent()

      val shown = assertNotNull(model.state.value.cannotPlay)
      assertEquals(MediaError.Unsupported, shown.failure.error)
      assertEquals(FailureTrigger.Import, shown.failure.trigger)
      assertEquals(Hdr, shown.format)
      assertEquals("Hevc", shown.failure.context["video_codec"])
      assertEquals(listOf(shown.failure), reporter.failures)
      assertTrue(
        model.state.value.preview
          ?.shown
          ?.unplayable == true,
      )
    }

  @Test
  fun open_aVideoThatDoesNotLoad_saysSoAtOnce() =
    test {
      loadError = MediaError.Unsupported
      val model = model()

      model.open(id(1))
      runCurrent()

      assertEquals(
        MediaError.Unsupported,
        model.state.value.cannotPlay
          ?.failure
          ?.error,
      )
      assertEquals(1, reporter.failures.size)
    }

  @Test
  fun open_aLoadStoppedByTheBackground_saysNothing() =
    test {
      loadError = MediaError.Interrupted
      val model = model()

      model.open(id(1))
      runCurrent()

      assertNull(model.state.value.cannotPlay)
      assertTrue(reporter.failures.isEmpty())
    }

  @Test
  fun dismissCannotPlay_ofTheOnlyPick_closesTheSheetAndTapesNothing() =
    test {
      prober.outcomes[fake.videos[1].video] = ProbeOutcome.Unplayable(MediaError.Unsupported)
      val model = model()
      model.open(id(1))
      runCurrent()

      model.dismissCannotPlay()
      runCurrent()

      assertNull(model.state.value.cannotPlay)
      assertNull(model.state.value.preview)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun dismissCannotPlay_ofOneOfSeveral_takesItOffAndTapesTheRest() =
    test {
      prober.outcomes[fake.videos[2].video] = ProbeOutcome.Unplayable(MediaError.Unsupported)
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.confirm()
      runCurrent()

      model.dismissCannotPlay()
      runCurrent()
      val preview = assertNotNull(model.state.value.preview)
      assertEquals(listOf(fake.videos[1].video, fake.videos[3].video), preview.picks.map { it.ref })
      assertEquals(listOf(id(1), id(3)), model.state.value.picked)

      model.tapePreview()
      runCurrent()
      assertEquals(
        2,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun sendCannotPlay_sendsTheReportAndSaysSo() =
    test {
      prober.outcomes[fake.videos[1].video] = ProbeOutcome.Unplayable(MediaError.Unsupported, Hdr)
      val model = model()
      val events = eventsOf(model)
      model.open(id(1))
      runCurrent()
      val failure = assertNotNull(model.state.value.cannotPlay).failure

      model.sendCannotPlay()
      runCurrent()

      assertEquals(listOf(failure), crashReports.sent)
      assertEquals(listOf<Event>(Event.ReportSent), events)
      assertNull(model.state.value.cannotPlay)
      assertNull(model.state.value.preview)
    }

  @Test
  fun browsed_aSystemPickerVideoThatDoesNotProbe_saysSoWithWhereItCameFrom() =
    test {
      val picked = VideoRef.Uri("content://com.android.providers.media.photopicker/media/123")
      prober.outcomes[picked] = ProbeOutcome.Unplayable(MediaError.Unsupported, Hdr)
      val model = model()

      model.browsed(listOf(picked), fromShelf = true)
      runCurrent()

      val failure = assertNotNull(model.state.value.cannotPlay).failure
      assertEquals("uri:com.android.providers.media.photopicker", failure.context["source"])
      assertEquals(
        listOf(picked),
        model.state.value.preview
          ?.picks
          ?.map { it.ref },
      )
    }

  @Test
  fun couldNotRead_saysSoAndReportsIt() =
    test {
      val model = model()

      model.couldNotRead()

      assertEquals(
        MediaError.Unreadable,
        model.state.value.cannotPlay
          ?.failure
          ?.error,
      )
      assertEquals(1, reporter.failures.size)
    }
}
