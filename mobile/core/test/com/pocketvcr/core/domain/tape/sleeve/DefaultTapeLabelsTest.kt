package com.pocketvcr.core.domain.tape.sleeve

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.pictures.FakeLabelPictures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class DefaultTapeLabelsTest {
  private val repository = FakeTapeRepository()
  private val files = FakeLabelPictures()
  private val old = BlankImageBitmap()
  private val fresh = BlankImageBitmap()

  private fun TestScope.labels(scope: CoroutineScope = backgroundScope) = DefaultTapeLabels(repository, files, scope)

  private suspend fun tape(): Tape = repository.addVideo(VideoRef.File("a.mp4"), 4.minutes)

  private suspend fun outdatedTape(): Tape {
    val tape = tape()
    repository.setLabelOrigin(tape.id, LabelOrigin(PartId("older"), Duration.ZERO))
    files.onDisk = old
    files.picture = fresh
    return repository.tape(tape.id).first()!!
  }

  private suspend fun originOf(tape: Tape) = repository.tape(tape.id).first()?.labelOrigin

  @Test
  fun picture_noneStored_takesItFromTheFirstVideoAndRecordsWhere() =
    runTest {
      files.picture = fresh
      val tape = tape()

      val shown = labels().picture(tape)

      assertEquals(fresh, shown)
      assertEquals(tape.parts.first().asLabelOrigin(), originOf(tape))
    }

  @Test
  fun picture_oneIsStoredWithNoSource_returnsItAndRecordsTheFirstVideo() =
    runTest {
      files.onDisk = old
      val tape = tape()

      val shown = labels().picture(tape)

      assertEquals(old, shown)
      assertEquals(emptyList(), files.made)
      assertEquals(tape.parts.first().asLabelOrigin(), originOf(tape))
    }

  @Test
  fun picture_oneIsStoredWithASource_returnsItAndChangesNothing() =
    runTest {
      val tape = outdatedTape()

      val shown = labels().picture(tape)

      assertEquals(old, shown)
      assertEquals(emptyList(), files.made)
      assertEquals(tape.labelOrigin, originOf(tape))
    }

  @Test
  fun update_labelIsOutdated_takesTheFirstVideoAgainAndRecordsIt() =
    runTest {
      val tape = outdatedTape()

      val shown = labels().update(tape.id)

      assertEquals(fresh, shown)
      assertEquals(tape.parts.first().asLabelOrigin(), originOf(tape))
    }

  @Test
  fun update_labelIsNotOutdated_returnsTheStoredPictureAndTouchesNothing() =
    runTest {
      val tape = outdatedTape()
      val origin = tape.parts.first().asLabelOrigin()
      repository.setLabelOrigin(tape.id, origin)

      val shown = labels().update(tape.id)

      assertEquals(old, shown)
      assertEquals(emptyList(), files.made)
      assertEquals(origin, originOf(tape))
    }

  @Test
  fun update_pictureCannotBeMade_leavesTheOldPictureAndSource() =
    runTest {
      val tape = outdatedTape()
      files.picture = null

      val shown = labels().update(tape.id)

      assertNull(shown)
      assertEquals(old, files.onDisk)
      assertEquals(tape.labelOrigin, originOf(tape))
    }

  @Test
  fun update_writeCancelledMidWay_leavesTheOldPictureAndSource() =
    runTest {
      val tape = outdatedTape()
      files.hold = CompletableDeferred()
      val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
      backgroundScope.launch { labels(scope).update(tape.id) }
      runCurrent()

      scope.cancel()
      runCurrent()

      assertEquals(old, files.onDisk)
      assertEquals(tape.labelOrigin, originOf(tape))
    }

  @Test
  fun update_callerLeavesMidWrite_theWriteStillFinishes() =
    runTest {
      val tape = outdatedTape()
      val hold = CompletableDeferred<Unit>()
      files.hold = hold
      val caller = launch { labels().update(tape.id) }
      runCurrent()

      caller.cancel()
      hold.complete(Unit)
      runCurrent()

      assertEquals(fresh, files.onDisk)
      assertEquals(tape.parts.first().asLabelOrigin(), originOf(tape))
    }

  @Test
  fun update_askedTwiceAtOnce_makesOnePicture() =
    runTest {
      val tape = outdatedTape()
      val hold = CompletableDeferred<Unit>()
      files.hold = hold
      val labels = labels()
      backgroundScope.launch { labels.update(tape.id) }
      backgroundScope.launch { labels.update(tape.id) }
      runCurrent()

      hold.complete(Unit)
      runCurrent()

      assertEquals(listOf(tape.id), files.made)
    }
}
