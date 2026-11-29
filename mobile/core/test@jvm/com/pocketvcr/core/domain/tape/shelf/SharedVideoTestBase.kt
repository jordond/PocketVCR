package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.data.tape.RoomTapeRig
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.add.DefaultPartRemovals
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Runs the real removals over the Room shelf, whose queries run on the test's scheduler. A test can put [Rigged.shelf]
 * between the removals and the repository to make a write fail.
 */
abstract class SharedVideoTestBase {
  internal val shared: VideoRef = VideoRef.Kept("shared.mp4")
  internal val other: VideoRef = VideoRef.Kept("other.mp4")
  internal val member = Standing(hasCard = true)

  internal class Rigged(
    val rig: RoomTapeRig,
    val shelf: TapeRepository,
    val tapes: DefaultTapeRemovals,
    val parts: DefaultPartRemovals,
  )

  internal fun test(
    shelf: (TapeRepository) -> TapeRepository = { it },
    body: suspend TestScope.(Rigged) -> Unit,
  ) = runTest {
    val rig = RoomTapeRig(queries = StandardTestDispatcher(testScheduler))
    try {
      val wrapped = shelf(rig.repository)
      val tapes = DefaultTapeRemovals(wrapped, backgroundScope, rig.onOffer)
      val parts = DefaultPartRemovals(wrapped, FakePrepareParts(), backgroundScope, rig.onOffer)
      body(Rigged(rig, wrapped, tapes, parts))
    } finally {
      rig.close()
    }
  }

  internal suspend fun Rigged.tapeOf(video: VideoRef): Tape =
    rig.repository.addVideo(video, 2.minutes, reuse = TapeReuse.Never)

  internal suspend fun Rigged.addTo(
    tape: TapeId,
    video: VideoRef,
  ) = rig.repository.addParts(tape, listOf(NewPart(video, 2.minutes, null, null))).single()

  internal suspend fun Rigged.partOffer(video: VideoRef = shared): RemovedPart {
    val tape = tapeOf(other)
    val added = addTo(tape.id, video)
    return checkNotNull(parts.takeOff(tape.id, added.id, failed = false))
  }

  internal fun Rigged.assertSharedKept() {
    assertTrue(rig.copies.deleted.isEmpty(), "the copy was deleted: ${rig.copies.deleted}")
    assertTrue(rig.access.forgotten.isEmpty(), "the access was forgotten: ${rig.access.forgotten}")
  }
}
